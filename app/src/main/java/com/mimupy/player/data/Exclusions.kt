package com.mimupy.player.data

/**
 * Pre-computed view of exclusion rules for fast filtering of a library.
 */
data class ExclusionIndex(
    val excludedFiles: Set<String> = emptySet(),
    /** MediaStore URIs resolved from document URIs picked in the system file picker. */
    val resolvedMediaUris: Set<String> = emptySet(),
    /** Lowercase "folder/file.ext" keys for picked documents from filesystem providers. */
    val excludedFilePaths: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    /** Lowercase folder prefixes; "" hides everything on shared storage. */
    val folderPrefixes: Set<String> = emptySet(),
) {
    fun excludes(track: Track): Boolean {
        if (track.uri in excludedFiles || track.uri in resolvedMediaUris) return true
        if (excludedFilePaths.isNotEmpty()) {
            val pathKey = normalizeFolderPrefix(track.relativePath) + track.fileName.trim().lowercase()
            if (pathKey in excludedFilePaths) return true
        }
        if (track.sourceTreeUri != null && track.sourceTreeUri in excludedFolders) return true
        if (folderPrefixes.isNotEmpty()) {
            val prefix = normalizeFolderPrefix(track.relativePath)
            if (folderPrefixes.any { prefix.startsWith(it) }) return true
        }
        return false
    }
}

fun buildExclusionIndex(
    rules: SourceRules,
    resolvedMediaUris: Set<String> = emptySet(),
): ExclusionIndex {
    val prefixes = buildSet {
        rules.excludedFolders.forEach { treeUri ->
            val location = parseTreeLocation(treeUri)
            if (location != null && location.canMapToMediaStore) {
                add(normalizeFolderPrefix(location.relativePath))
            }
        }
    }
    return ExclusionIndex(
        excludedFiles = rules.excludedFiles,
        resolvedMediaUris = resolvedMediaUris,
        excludedFilePaths = rules.excludedFiles.mapNotNull(::relativeFilePathKey).toSet(),
        excludedFolders = rules.excludedFolders,
        folderPrefixes = prefixes,
    )
}

/** File extensions the importer accepts even when a provider reports a generic MIME type. */
val SUPPORTED_AUDIO_EXTENSIONS = setOf(
    "mp3", "m4a", "m4b", "aac", "flac", "wav", "wave", "ogg", "oga", "opus", "mp2", "amr"
)

fun isAudioFile(name: String, mimeType: String?): Boolean {
    val mime = mimeType?.lowercase()?.trim().orEmpty()
    if (mime.startsWith("audio/")) return true
    val extension = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
    return extension in SUPPORTED_AUDIO_EXTENSIONS
}
