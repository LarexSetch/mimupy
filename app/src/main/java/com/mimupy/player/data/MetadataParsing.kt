package com.mimupy.player.data

import java.util.Locale

fun parseTrackNumber(raw: String?): Int {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return 0
    return value.substringBefore('/').trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
}

fun parseYear(raw: String?): Int? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    return Regex("\\d{4}").find(value)?.value?.toIntOrNull()?.takeIf { it in 1000..2999 }
}

/** Used for pre-Android 10 MediaStore rows, where only the absolute DATA path exists. */
fun relativePathFromAbsolutePath(path: String?): String {
    val normalized = path?.replace('\\', '/').orEmpty()
    if (normalized.isEmpty()) return ""
    val marker = normalized.indexOf("/storage/emulated/0/")
    val relative = when {
        marker >= 0 -> normalized.substring(marker + "/storage/emulated/0/".length)
        normalized.startsWith("/sdcard/") -> normalized.removePrefix("/sdcard/")
        normalized.startsWith("/storage/") -> {
            val afterStorage = normalized.removePrefix("/storage/")
            val slash = afterStorage.indexOf('/')
            if (slash >= 0) afterStorage.substring(slash + 1) else ""
        }
        else -> return ""
    }
    val parent = relative.substringBeforeLast('/', missingDelimiterValue = "")
    return normalizeFolderPrefix(parent)
}

/** Same name and non-zero size is treated as the same file when merging sources. */
fun fileFingerprint(fileName: String, sizeBytes: Long): String? {
    if (sizeBytes <= 0L) return null
    return fileName.trim().lowercase(Locale.ROOT) + "|" + sizeBytes
}
