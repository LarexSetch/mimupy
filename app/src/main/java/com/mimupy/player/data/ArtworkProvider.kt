package com.mimupy.player.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.mimupy.player.MimupyApp
import kotlinx.coroutines.runBlocking
import java.io.FileNotFoundException

/**
 * Exposes cached cover art as content:// URIs so Media3 and SystemUI can show it in the media
 * notification and on the lock screen. Only tracks that are currently part of the playback
 * queue are served, so exporting the provider does not expose arbitrary files.
 */
class ArtworkProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val key = uri.getQueryParameter(PARAM_KEY) ?: throw FileNotFoundException("Missing artwork key")
        val trackUri = uri.getQueryParameter(PARAM_URI) ?: throw FileNotFoundException("Missing track URI")
        val albumId = uri.getQueryParameter(PARAM_ALBUM_ID)?.toLongOrNull()
        val app = requireNotNull(context?.applicationContext as? MimupyApp)
        val queue = app.container.player.state.value.queue
        val belongsToQueue = queue.any { track ->
            track.uri == trackUri && ArtworkRepository.sha1("${track.id}|${track.uri}") == key
        }
        if (!belongsToQueue) throw FileNotFoundException("Track is not in the playback queue")
        val bitmap = runBlocking { app.container.artwork.loadByKey(key, trackUri, albumId) }
            ?: throw FileNotFoundException("No embedded artwork")
        val bytes = ArtworkRepository.compressForTransfer(bitmap)

        val pipe = ParcelFileDescriptor.createPipe()
        val writeSide = pipe[1]
        Thread({
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(writeSide).use { output ->
                    output.write(bytes)
                }
            } catch (_: Exception) {
                runCatching { writeSide.close() }
            }
        }, "mimupy-artwork").start()
        return pipe[0]
    }

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        private const val PARAM_KEY = "key"
        private const val PARAM_URI = "uri"
        private const val PARAM_ALBUM_ID = "albumId"

        fun artworkUri(authority: String, key: String, trackUri: String, albumId: Long?): Uri =
            Uri.Builder()
                .scheme("content")
                .authority(authority)
                .appendPath("cover")
                .appendQueryParameter(PARAM_KEY, key)
                .appendQueryParameter(PARAM_URI, trackUri)
                .apply { if (albumId != null) appendQueryParameter(PARAM_ALBUM_ID, albumId.toString()) }
                .build()
    }
}
