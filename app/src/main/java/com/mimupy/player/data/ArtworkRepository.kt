package com.mimupy.player.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Extracts embedded cover art with MediaMetadataRetriever, downsamples it and keeps it in a
 * memory + disk cache. The same cache feeds the UI, the notification (via ArtworkProvider).
 */
class ArtworkRepository(private val context: Context) {
    private val memory = object : LruCache<String, Bitmap>(memoryCacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val diskDir = File(context.cacheDir, "artwork").apply { mkdirs() }
    private val mutex = Mutex()

    fun keyFor(track: Track): String = hashKey("${track.id}|${track.uri}")

    fun peek(track: Track): Bitmap? = memory.get(keyFor(track))

    suspend fun load(track: Track): Bitmap? {
        if (track.uri.isBlank()) return null
        return loadByKey(keyFor(track), track.uri, track.mediaAlbumId)
    }

    /**
     * Loads a cover by cache key. Shared with ArtworkProvider, which serves artwork to the
     * media notification without going through the UI.
     */
    suspend fun loadByKey(key: String, uriString: String, albumId: Long?): Bitmap? = withContext(Dispatchers.IO) {
        memory.get(key)?.let { return@withContext it }
        mutex.withLock {
            memory.get(key)?.let { return@withLock it }
            decodeAndCacheLocked(key, Uri.parse(uriString), albumId)
        }
    }

    private fun decodeAndCacheLocked(key: String, uri: Uri, albumId: Long?): Bitmap? {
        val imageFile = File(diskDir, "$key.img")
        val emptyMarker = File(diskDir, "$key.none")

        if (imageFile.isFile) {
            decodeSampledFile(imageFile, MAX_ARTWORK_SIZE)?.let { bitmap ->
                memory.put(key, bitmap)
                return bitmap
            }
        }
        if (imageFile.isFile || emptyMarker.isFile) return null

        val bytes = extractEmbeddedPicture(uri, albumId)
        val bitmap = bytes?.let { decodeSampledBytes(it, MAX_ARTWORK_SIZE) }
        if (bitmap == null) {
            runCatching { emptyMarker.createNewFile() }
            return null
        }
        memory.put(key, bitmap)
        runCatching {
            val temp = File(diskDir, "$key.tmp")
            FileOutputStream(temp).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)
            }
            if (!temp.renameTo(imageFile)) temp.delete()
        }
        pruneDiskCacheIfNeeded()
        return bitmap
    }

    private fun extractEmbeddedPicture(uri: Uri, albumId: Long?): ByteArray? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) return embedded
        } catch (_: Exception) {
            // Fall through to the MediaStore album art table below.
        } finally {
            runCatching { retriever.release() }
        }

        if (albumId != null && albumId > 0L) {
            val albumUri = ContentUris.withAppendedId(
                Uri.parse("content://media/external/audio/albumart"),
                albumId,
            )
            try {
                context.contentResolver.openInputStream(albumUri)?.use { stream ->
                    val data = stream.readBytes()
                    if (data.isNotEmpty()) return data
                }
            } catch (_: Exception) {
                // No legacy album art either.
            }
        }
        return null
    }

    private fun pruneDiskCacheIfNeeded() {
        val files = diskDir.listFiles() ?: return
        if (files.size <= MAX_CACHED_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_CACHED_FILES)
            .forEach { runCatching { it.delete() } }
    }

    private fun decodeSampledFile(file: File, maxSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxSize)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
    }

    companion object {
        private const val MAX_ARTWORK_SIZE = 1024
        private const val MAX_CACHED_FILES = 400

        fun decodeSampledBytes(bytes: ByteArray, maxSize: Int): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxSize)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
        }

        private fun sampleSizeFor(width: Int, height: Int, maxSize: Int): Int {
            var sample = 1
            while (width / (sample * 2) >= maxSize || height / (sample * 2) >= maxSize) {
                sample *= 2
            }
            return sample
        }

        fun sha1(value: String): String {
            val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        private fun hashKey(value: String): String = sha1(value)

        private fun memoryCacheSizeKb(): Int {
            val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
            return (maxKb / 8).coerceIn(4 * 1024, 48 * 1024)
        }

        fun compressForTransfer(bitmap: Bitmap): ByteArray =
            ByteArrayOutputStream().use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
                output.toByteArray()
            }
    }
}
