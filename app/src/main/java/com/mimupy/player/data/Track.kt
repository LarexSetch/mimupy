package com.mimupy.player.data

/**
 * A single playable audio file, regardless of where it came from.
 *
 * URIs are kept as strings so the library logic stays pure and easy to test.
 */
data class Track(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val artistKey: String,
    val albumKey: String,
    val durationMs: Long,
    val trackNumber: Int,
    val year: Int?,
    /** Folder relative to the shared storage root, always ending with '/' when not empty. */
    val relativePath: String,
    val fileName: String,
    val source: TrackSource,
    val sourceTreeUri: String? = null,
    val sizeBytes: Long = 0L,
    val mediaAlbumId: Long? = null,
)

enum class TrackSource {
    DEVICE,
    IMPORTED_FILE,
    IMPORTED_FOLDER,
}

object TrackDefaults {
    const val UNKNOWN_ARTIST = "Неизвестный исполнитель"
    const val UNKNOWN_ALBUM = "Без альбома"
    const val VARIOUS_ARTISTS = "Разные исполнители"
    const val UNKNOWN_KEY = "\u0000unknown"
}
