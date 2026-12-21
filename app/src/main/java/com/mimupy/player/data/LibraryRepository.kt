package com.mimupy.player.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class RuleItem(
    val uri: String,
    val label: String,
    val kind: RuleKind,
)

enum class RuleKind { IMPORTED_FILE, IMPORTED_FOLDER, EXCLUDED_FILE, EXCLUDED_FOLDER }

data class RulesUiState(
    val importedFiles: List<RuleItem> = emptyList(),
    val importedFolders: List<RuleItem> = emptyList(),
    val excludedFiles: List<RuleItem> = emptyList(),
    val excludedFolders: List<RuleItem> = emptyList(),
) {
    val importedCount: Int get() = importedFiles.size + importedFolders.size
    val excludedCount: Int get() = excludedFiles.size + excludedFolders.size
}

/**
 * Builds the list of playable tracks from two sources:
 *  1. MediaStore (all music files the user granted access to),
 *  2. documents / folders explicitly imported through the system picker.
 * Exclusion rules are applied last, so hidden tracks never reach the UI or playback queue.
 */
private const val MAX_FOLDER_DEPTH = 16

class LibraryRepository(private val context: Context) {
    private val labelCache = ConcurrentHashMap<String, String>()

    fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun takePersistablePermission(uriString: String) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                Uri.parse(uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    fun releasePersistablePermissionIfUnused(uriString: String, stillUsed: Boolean) {
        if (stillUsed) return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
    }

    suspend fun load(rules: SourceRules, hasAudioPermission: Boolean): List<Track> = withContext(Dispatchers.IO) {
        val resolvedExcluded = resolveExcludedMediaUris(rules.excludedFiles)
        val exclusions = buildExclusionIndex(rules, resolvedExcluded)

        val deviceTracks = if (hasAudioPermission) scanMediaStore(exclusions) else emptyList()

        // Imported files are collected first so that an explicit import wins over a MediaStore
        // duplicate: it carries richer tags read by MediaMetadataRetriever and stays available
        // even if the global audio permission is revoked later.
        val importedTracks = mutableListOf<Track>()
        val seenUris = mutableSetOf<String>()
        val seenFingerprints = mutableSetOf<String>()

        rules.importedFiles.sorted().forEach { uriString ->
            val track = scanSingleDocument(uriString) ?: return@forEach
            if (exclusions.excludes(track)) return@forEach
            if (!seenUris.add(track.uri)) return@forEach
            val print = fileFingerprint(track.fileName, track.sizeBytes)
            if (print != null && !seenFingerprints.add(print)) return@forEach
            importedTracks += track
        }

        rules.importedFolders.sorted().forEach { treeUri ->
            scanImportedTree(treeUri, exclusions, seenUris, seenFingerprints, importedTracks)
        }

        val remainingDeviceTracks = deviceTracks.filter { device ->
            if (device.uri in seenUris) return@filter false
            val print = fileFingerprint(device.fileName, device.sizeBytes)
            print == null || print !in seenFingerprints
        }

        remainingDeviceTracks + importedTracks
    }

    // ---------------------------------------------------------------------------------------
    // MediaStore
    // ---------------------------------------------------------------------------------------

    private fun scanMediaStore(exclusions: ExclusionIndex): List<Track> {
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.SIZE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection += MediaStore.Audio.Media.RELATIVE_PATH
        } else {
            // RELATIVE_PATH does not exist before Android 10; derive it from the legacy path.
            projection += MediaStore.Audio.Media.DATA
        }

        val selection = buildString {
            append("${MediaStore.Audio.Media.IS_MUSIC} != 0")
            append(" AND ${MediaStore.Audio.Media.DURATION} >= 1000")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                append(" AND ${MediaStore.Audio.Media.IS_PENDING} = 0")
            }
        }
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val result = mutableListOf<Track>()
        val cursor: Cursor = try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection.toTypedArray(),
                selection,
                null,
                sortOrder,
            ) ?: return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }

        cursor.use { c ->
            val idIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val nameIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeIndex = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dataIndex = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            } else {
                -1
            }
            val relativeIndex = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                -1
            }

            while (c.moveToNext()) {
                val id = c.getLong(idIndex)
                val fileName = c.getString(nameIndex)?.takeIf { it.isNotBlank() } ?: "audio_$id.mp3"
                val uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id,
                ).toString()
                val relativePath = when {
                    relativeIndex >= 0 && !c.isNull(relativeIndex) -> c.getString(relativeIndex).orEmpty()
                    dataIndex >= 0 && !c.isNull(dataIndex) -> relativePathFromAbsolutePath(c.getString(dataIndex))
                    else -> ""
                }
                val track = buildTrack(
                    id = "ms:$id",
                    uri = uri,
                    rawTitle = c.getString(titleIndex),
                    rawArtist = c.getString(artistIndex),
                    rawAlbum = c.getString(albumIndex),
                    durationMs = if (c.isNull(durationIndex)) 0L else c.getLong(durationIndex),
                    trackNumber = if (c.isNull(trackIndex)) 0 else c.getInt(trackIndex),
                    year = if (c.isNull(yearIndex)) null else c.getInt(yearIndex).takeIf { it > 0 },
                    relativePath = relativePath,
                    fileName = fileName,
                    source = TrackSource.DEVICE,
                    sizeBytes = if (c.isNull(sizeIndex)) 0L else c.getLong(sizeIndex),
                    mediaAlbumId = if (c.isNull(albumIdIndex)) null else c.getLong(albumIdIndex),
                )
                if (!exclusions.excludes(track)) result += track
            }
        }
        return result
    }

    private fun resolveExcludedMediaUris(excludedFiles: Set<String>): Set<String> {
        if (excludedFiles.isEmpty()) return emptySet()
        val resolved = mutableSetOf<String>()
        excludedFiles.forEach { raw ->
            mediaStoreIdFromDocumentUri(raw)?.let { id ->
                resolved += ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val uri = Uri.parse(raw)
                    MediaStore.getMediaUri(context, uri)?.let { resolved += it.toString() }
                }
            }
        }
        return resolved
    }

    // ---------------------------------------------------------------------------------------
    // SAF documents and folders
    // ---------------------------------------------------------------------------------------

    private data class DocumentInfo(
        val displayName: String?,
        val size: Long?,
        val mimeType: String?,
    )

    private data class MediaTags(
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationMs: Long,
        val trackNumber: Int,
        val year: Int?,
    )

    private fun queryDocument(uri: Uri): DocumentInfo? {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                DocumentInfo(
                    displayName = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) cursor.getString(nameIndex) else null,
                    size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null,
                    mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull(),
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readTags(uri: Uri): MediaTags? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            MediaTags(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L,
                trackNumber = parseTrackNumber(
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ),
                year = parseYear(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)),
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scanSingleDocument(uriString: String): Track? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val info = queryDocument(uri) ?: return null
        val fileName = info.displayName?.takeIf { it.isNotBlank() } ?: fileNameFromUri(uriString)
        if (!isAudioFile(fileName, info.mimeType)) return null
        val tags = readTags(uri)
        return buildTrack(
            id = "doc:$uriString",
            uri = uriString,
            rawTitle = tags?.title,
            rawArtist = tags?.artist,
            rawAlbum = tags?.album,
            durationMs = tags?.durationMs ?: 0L,
            trackNumber = tags?.trackNumber ?: 0,
            year = tags?.year,
            relativePath = documentParentPrefix(uriString),
            fileName = fileName,
            source = TrackSource.IMPORTED_FILE,
            sizeBytes = info.size ?: 0L,
        )
    }

    private fun scanImportedTree(
        treeUri: String,
        exclusions: ExclusionIndex,
        seenUris: MutableSet<String>,
        seenFingerprints: MutableSet<String>,
        out: MutableList<Track>,
    ) {
        val canonicalUri = canonicalTreeUri(treeUri)
        val uri = runCatching { Uri.parse(canonicalUri) }.getOrNull() ?: return
        val root = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull() ?: return
        if (!runCatching { root.isDirectory && root.canRead() }.getOrDefault(false)) return

        val location = parseTreeLocation(canonicalUri)
        val mapPaths = location?.canMapToMediaStore == true
        val rootPrefix = if (mapPaths) normalizeFolderPrefix(location?.relativePath.orEmpty()) else ""

        fun visit(directory: DocumentFile, folderPrefix: String, depth: Int) {
            if (depth > MAX_FOLDER_DEPTH) return
            if (exclusions.folderPrefixes.any { folderPrefix.startsWith(it) }) return
            val children = runCatching { directory.listFiles() }.getOrNull() ?: return
            for (child in children) {
                val name = runCatching { child.name }.getOrNull() ?: continue
                val isDirectory = runCatching { child.isDirectory }.getOrDefault(false)
                if (isDirectory) {
                    val nested = if (mapPaths) folderPrefix + name else ""
                    visit(child, if (mapPaths) normalizeFolderPrefix(nested) else "", depth + 1)
                    continue
                }
                if (!runCatching { child.isFile && child.canRead() }.getOrDefault(false)) continue
                val mime = runCatching { child.type }.getOrNull()
                if (!isAudioFile(name, mime)) continue
                val childUri = child.uri.toString()
                if (childUri in exclusions.excludedFiles || childUri in exclusions.resolvedMediaUris) continue
                if (childUri in seenUris) continue
                val size = runCatching { child.length() }.getOrDefault(0L)
                val print = fileFingerprint(name, size)
                if (print != null && print in seenFingerprints) continue

                val tags = readTags(child.uri)
                val track = buildTrack(
                    id = "doc:$childUri",
                    uri = childUri,
                    rawTitle = tags?.title,
                    rawArtist = tags?.artist,
                    rawAlbum = tags?.album,
                    durationMs = tags?.durationMs ?: 0L,
                    trackNumber = tags?.trackNumber ?: 0,
                    year = tags?.year,
                    relativePath = folderPrefix,
                    fileName = name,
                    source = TrackSource.IMPORTED_FOLDER,
                    sourceTreeUri = canonicalUri,
                    sizeBytes = size,
                )
                if (exclusions.excludes(track)) continue
                if (!seenUris.add(track.uri)) continue
                if (print != null && !seenFingerprints.add(print)) continue
                out += track
            }
        }

        visit(root, rootPrefix, 0)
    }

    // ---------------------------------------------------------------------------------------
    // Rules descriptions for the Sources screen
    // ---------------------------------------------------------------------------------------

    suspend fun describeRules(rules: SourceRules): RulesUiState = withContext(Dispatchers.IO) {
        RulesUiState(
            importedFiles = rules.importedFiles.map { RuleItem(it, fileLabel(it), RuleKind.IMPORTED_FILE) }
                .sortedBy { it.label.lowercase(Locale.ROOT) },
            importedFolders = rules.importedFolders.map { RuleItem(it, folderLabel(it), RuleKind.IMPORTED_FOLDER) }
                .sortedBy { it.label.lowercase(Locale.ROOT) },
            excludedFiles = rules.excludedFiles.map { RuleItem(it, fileLabel(it), RuleKind.EXCLUDED_FILE) }
                .sortedBy { it.label.lowercase(Locale.ROOT) },
            excludedFolders = rules.excludedFolders.map { RuleItem(it, folderLabel(it), RuleKind.EXCLUDED_FOLDER) }
                .sortedBy { it.label.lowercase(Locale.ROOT) },
        )
    }

    private fun fileLabel(uriString: String): String {
        labelCache["file:$uriString"]?.let { return it }
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
        val queried = uri?.let { queryDocument(it)?.displayName?.takeIf { name -> name.isNotBlank() } }
        val label = queried ?: run {
            val segment = decodeDocumentSegment(uriString).orEmpty()
            if (segment.startsWith("audio:") && segment.removePrefix("audio:").toLongOrNull() != null) {
                "Аудиофайл"
            } else {
                fileNameFromUri(uriString)
            }
        }
        labelCache["file:$uriString"] = label
        return label
    }

    private fun folderLabel(uriString: String): String {
        labelCache["tree:$uriString"]?.let { return it }
        val location = parseTreeLocation(uriString)
        val fallbackName = if (location?.canMapToMediaStore != true) {
            runCatching {
                val uri = Uri.parse(uriString)
                DocumentFile.fromTreeUri(context, uri)?.name
                    ?: context.contentResolver.query(
                        DocumentsContract.buildDocumentUriUsingTree(
                            uri,
                            DocumentsContract.getTreeDocumentId(uri),
                        ),
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull()
        } else {
            null
        }
        val label = treeDisplayName(uriString, fallbackName)
        labelCache["tree:$uriString"] = label
        return label
    }

}
