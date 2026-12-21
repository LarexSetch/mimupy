package com.mimupy.player.data

import java.io.ByteArrayOutputStream
import java.util.Locale

/**
 * Decodes percent-escaped URI components without pulling Android classes in, so folder
 * handling can be unit tested on the JVM. '+' is treated literally, as in document IDs.
 */
fun percentDecode(value: String): String {
    if ('%' !in value) return value
    val out = ByteArrayOutputStream(value.length)
    var index = 0
    while (index < value.length) {
        val char = value[index]
        if (char == '%' && index + 2 < value.length) {
            val hex = value.substring(index + 1, index + 3).toIntOrNull(16)
            if (hex != null) {
                out.write(hex)
                index += 3
                continue
            }
        }
        out.write(char.toString().toByteArray(Charsets.UTF_8))
        index++
    }
    return out.toString(Charsets.UTF_8.name())
}

private fun segmentAfter(uriString: String, marker: String): String? {
    val markerIndex = uriString.indexOf("$marker/")
    if (markerIndex < 0) return null
    val start = markerIndex + marker.length + 1
    val rest = uriString.substring(start)
    val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
    val raw = if (end >= 0) rest.substring(0, end) else rest
    if (raw.isEmpty()) return null
    return percentDecode(raw)
}

/** Keeps only the /tree/<id> part so the same folder always has one canonical URI. */
fun canonicalTreeUri(uriString: String): String {
    val marker = "/tree/"
    val start = uriString.indexOf(marker)
    if (start < 0) return uriString
    val segmentStart = start + marker.length
    val segmentEnd = uriString.indexOfFirstFrom(segmentStart) { it == '/' || it == '?' || it == '#' }
    return if (segmentEnd < 0) uriString else uriString.substring(0, segmentEnd)
}

private inline fun String.indexOfFirstFrom(start: Int, predicate: (Char) -> Boolean): Int {
    for (index in start until length) {
        if (predicate(this[index])) return index
    }
    return -1
}

fun decodeTreeSegment(treeUri: String): String? = segmentAfter(treeUri, "/tree")

fun decodeDocumentSegment(uriString: String): String? =
    segmentAfter(uriString, "/document") ?: segmentAfter(uriString, "/tree")

/** Strips "/storage/<volume>/" or "/sdcard/" from a raw document path. */
private fun stripStorageVolume(rawPath: String): String {
    val normalized = rawPath.replace('\\', '/').trim('/')
    val parts = normalized.split('/').filter { it.isNotEmpty() }
    return when {
        parts.firstOrNull() == "storage" && parts.size >= 2 -> {
            // /storage/emulated/0/... and /storage/self/primary/... carry a user segment;
            // /storage/1234-ABCD/... does not.
            val userScoped = parts.size >= 4 && parts[1] in setOf("emulated", "self") &&
                (parts[2] == "primary" || parts[2].all { it.isDigit() })
            parts.drop(if (userScoped) 3 else 2).joinToString("/")
        }
        parts.firstOrNull() == "sdcard" -> parts.drop(1).joinToString("/")
        else -> normalized
    }
}

data class TreeLocation(
    val volume: String?,
    /** Path relative to the storage root, without leading or trailing slash. */
    val relativePath: String,
    val canMapToMediaStore: Boolean,
)

/**
 * Turns a SAF tree URI into a storage-relative folder. Only providers whose document IDs
 * actually describe a filesystem path (external storage, raw storage, Downloads) are mapped;
 * opaque providers get an empty path and are matched by tree URI identity only.
 */
fun parseTreeLocation(treeUri: String): TreeLocation? {
    val segment = decodeTreeSegment(treeUri) ?: return null
    val colon = segment.indexOf(':')
    val volume = if (colon >= 0) segment.substring(0, colon) else null
    val raw = (if (colon >= 0) segment.substring(colon + 1) else segment)
        .replace('\\', '/')
        .trim('/')
    val externalStorage = treeUri.contains("com.android.externalstorage.documents")
    return when {
        externalStorage -> TreeLocation(volume, raw, canMapToMediaStore = true)
        volume == "raw" -> TreeLocation(volume, stripStorageVolume(raw), canMapToMediaStore = true)
        else -> TreeLocation(volume, "", canMapToMediaStore = false)
    }
}

/** Lowercase folder prefix ending with '/', or "" for the storage root. */
fun normalizeFolderPrefix(path: String): String {
    val normalized = path.replace('\\', '/').trim().trim('/').lowercase(Locale.ROOT)
    return if (normalized.isEmpty()) "" else "$normalized/"
}

/**
 * Folder prefix used to hide MediaStore tracks. Returns null when the picked provider does
 * not expose a filesystem path, "" when the whole storage root was picked.
 */
fun treeExclusionPrefix(treeUri: String): String? {
    val location = parseTreeLocation(treeUri) ?: return null
    if (!location.canMapToMediaStore) return null
    return normalizeFolderPrefix(location.relativePath)
}

/** Folder (with trailing '/') that contains a single SAF document, when determinable. */
fun documentParentPrefix(uriString: String): String {
    val segment = decodeDocumentSegment(uriString) ?: return ""
    val colon = segment.indexOf(':')
    val volume = if (colon >= 0) segment.substring(0, colon) else null
    val raw = if (colon >= 0) segment.substring(colon + 1) else segment
    val knownProvider = uriString.contains("com.android.externalstorage.documents") ||
        uriString.contains("com.android.providers.media.documents")
    val mapped = when {
        knownProvider -> raw.replace('\\', '/').trim('/')
        volume == "raw" -> stripStorageVolume(raw)
        else -> return ""
    }
    val slash = mapped.lastIndexOf('/')
    return if (slash < 0) "" else normalizeFolderPrefix(mapped.substring(0, slash))
}

fun documentIdForTree(treeUri: String): String? = decodeTreeSegment(treeUri)

/** Human readable folder name for a tree URI, e.g. "Music/Rock". */
fun treeDisplayName(treeUri: String, fallbackName: String? = null): String {
    val location = parseTreeLocation(treeUri)
    if (location != null) {
        if (location.relativePath.isNotEmpty()) return location.relativePath
        if (location.canMapToMediaStore) {
            return when (location.volume) {
                "primary", "raw", null -> "Внутренний накопитель"
                else -> "Съёмный накопитель (${location.volume})"
            }
        }
    }
    val fallback = fallbackName?.trim().orEmpty()
    if (fallback.isNotEmpty()) return fallback
    val segment = decodeTreeSegment(treeUri).orEmpty()
    val afterColon = segment.substringAfter(':', missingDelimiterValue = "")
    return afterColon.ifBlank { segment }.ifBlank { "Папка" }
}

fun fileNameFromUri(uriString: String): String {
    val document = decodeDocumentSegment(uriString)
    if (document != null) {
        val withoutTree = document.substringAfterLast('/')
        return withoutTree.substringAfterLast(':').ifBlank { withoutTree }
    }
    val clean = uriString.substringBefore('?').trimEnd('/')
    return percentDecode(clean.substringAfterLast('/')).ifBlank { "Аудио" }
}

/**
 * Storage-relative "folder/file.ext" key (lowercase) for a picked document URI, when the
 * provider exposes a filesystem path. Lets exclusions match MediaStore rows on Android 8–9,
 * where MediaStore.getMediaUri() is not available.
 */
fun relativeFilePathKey(uriString: String): String? {
    val segment = decodeDocumentSegment(uriString) ?: return null
    val colon = segment.indexOf(':')
    val volume = if (colon >= 0) segment.substring(0, colon) else null
    val raw = if (colon >= 0) segment.substring(colon + 1) else segment
    val knownProvider = uriString.contains("com.android.externalstorage.documents") ||
        uriString.contains("com.android.providers.media.documents")
    val mapped = when {
        knownProvider -> raw.replace('\\', '/').trim('/')
        volume == "raw" -> stripStorageVolume(raw)
        else -> return null
    }
    if (mapped.isBlank()) return null
    if (segment.startsWith("audio:") && mapped.toLongOrNull() != null) return null
    return mapped.lowercase(Locale.ROOT)
}

fun mediaStoreIdFromDocumentUri(uriString: String): Long? {
    val segment = decodeDocumentSegment(uriString) ?: return null
    if (!segment.startsWith("audio:")) return null
    return segment.removePrefix("audio:").substringBefore('/').toLongOrNull()
}
