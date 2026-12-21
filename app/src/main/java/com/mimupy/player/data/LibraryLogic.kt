package com.mimupy.player.data

import java.text.Collator
import java.util.Locale

fun cleanTag(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty() || value.equals("<unknown>", ignoreCase = true)) return null
    return value
}

fun artistKeyOf(artist: String): String {
    if (artist == TrackDefaults.UNKNOWN_ARTIST) return TrackDefaults.UNKNOWN_KEY + "|artist"
    return artist.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
}

fun albumKeyOf(album: String, artistKey: String): String {
    if (album == TrackDefaults.UNKNOWN_ALBUM) return TrackDefaults.UNKNOWN_KEY + "|album"
    return album.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ") + "|" + artistKey
}

fun fallbackTitle(fileName: String): String {
    val trimmed = fileName.trim()
    if (trimmed.isEmpty()) return "Аудио"
    val dot = trimmed.lastIndexOf('.')
    val withoutExtension = if (dot > 0) trimmed.substring(0, dot) else trimmed
    return withoutExtension.replace('_', ' ').trim().ifEmpty { "Аудио" }
}

fun buildTrack(
    id: String,
    uri: String,
    rawTitle: String?,
    rawArtist: String?,
    rawAlbum: String?,
    durationMs: Long,
    trackNumber: Int,
    year: Int?,
    relativePath: String,
    fileName: String,
    source: TrackSource,
    sourceTreeUri: String? = null,
    sizeBytes: Long = 0L,
    mediaAlbumId: Long? = null,
): Track {
    val title = cleanTag(rawTitle) ?: fallbackTitle(fileName)
    val artist = cleanTag(rawArtist) ?: TrackDefaults.UNKNOWN_ARTIST
    val album = cleanTag(rawAlbum) ?: TrackDefaults.UNKNOWN_ALBUM
    val artistKey = artistKeyOf(artist)
    return Track(
        id = id,
        uri = uri,
        title = title,
        artist = artist,
        album = album,
        artistKey = artistKey,
        albumKey = albumKeyOf(album, artistKey),
        durationMs = durationMs.coerceAtLeast(0L),
        trackNumber = trackNumber.coerceAtLeast(0),
        year = year?.takeIf { it > 0 },
        relativePath = normalizeFolderPrefix(relativePath),
        fileName = fileName,
        source = source,
        sourceTreeUri = sourceTreeUri,
        sizeBytes = sizeBytes.coerceAtLeast(0L),
        mediaAlbumId = mediaAlbumId?.takeIf { it > 0 },
    )
}

data class ArtistGroup(
    val key: String,
    val name: String,
    val tracks: List<Track>,
    val albumCount: Int,
)

data class AlbumGroup(
    val key: String,
    val title: String,
    val artist: String,
    val tracks: List<Track>,
    val year: Int?,
)

data class LibraryGroups(
    val artists: List<ArtistGroup>,
    val albums: List<AlbumGroup>,
)

/**
 * Builds artist and album views from a flat list of visible tracks.
 */
fun deriveGroups(tracks: List<Track>): LibraryGroups {
    val collator = Collator.getInstance(Locale("ru", "RU")).apply {
        strength = Collator.PRIMARY
    }

    val artistGroups = tracks
        .groupBy { it.artistKey }
        .map { (key, artistTracks) ->
            val sorted = artistTracks.sortedWith(
                compareBy<Track> { it.album.lowercase(Locale.ROOT) }
                    .thenBy { if (it.trackNumber == 0) Int.MAX_VALUE else it.trackNumber }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            ArtistGroup(
                key = key,
                name = sorted.first().artist,
                tracks = sorted,
                albumCount = sorted.map { it.albumKey }.distinct().size,
            )
        }
        .sortedWith { a, b ->
            val aUnknown = a.key.startsWith(TrackDefaults.UNKNOWN_KEY)
            val bUnknown = b.key.startsWith(TrackDefaults.UNKNOWN_KEY)
            when {
                aUnknown && bUnknown -> 0
                aUnknown -> 1
                bUnknown -> -1
                else -> collator.compare(a.name, b.name)
            }
        }

    val albumGroups = tracks
        .groupBy { it.albumKey }
        .map { (key, albumTracks) ->
            val sorted = albumTracks.sortedWith(
                compareBy<Track> { if (it.trackNumber == 0) Int.MAX_VALUE else it.trackNumber }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            val artists = sorted.map { it.artist }.distinct()
            AlbumGroup(
                key = key,
                title = sorted.first().album,
                artist = if (artists.size == 1) artists.first() else TrackDefaults.VARIOUS_ARTISTS,
                tracks = sorted,
                year = sorted.mapNotNull { it.year }.minOrNull(),
            )
        }
        .sortedWith { a, b ->
            val aUnknown = a.key.startsWith(TrackDefaults.UNKNOWN_KEY)
            val bUnknown = b.key.startsWith(TrackDefaults.UNKNOWN_KEY)
            when {
                aUnknown && bUnknown -> 0
                aUnknown -> 1
                bUnknown -> -1
                else -> {
                    val byTitle = collator.compare(a.title, b.title)
                    if (byTitle != 0) byTitle else collator.compare(a.artist, b.artist)
                }
            }
        }

    return LibraryGroups(artists = artistGroups, albums = albumGroups)
}

/** Tracks ordered for the "Все" tab. */
fun sortForAllTracks(tracks: List<Track>): List<Track> =
    tracks.sortedWith(
        compareBy<Track> { it.title.lowercase(Locale.ROOT) }
            .thenBy { it.artist.lowercase(Locale.ROOT) }
    )

object DurationFormat {
    fun clock(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) + 500L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
        } else {
            "%d:%02d".format(Locale.ROOT, minutes, seconds)
        }
    }

    fun total(ms: Long): String {
        val totalMinutes = ms.coerceAtLeast(0L) / 60_000L
        if (totalMinutes < 1L) return "меньше минуты"
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "$hours ч $minutes мин"
            hours > 0 -> "$hours ч"
            else -> "$minutes мин"
        }
    }
}

fun pluralRu(count: Int, one: String, few: String, many: String): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

fun tracksLabel(count: Int): String = "$count ${pluralRu(count, "трек", "трека", "треков")}"

fun artistsLabel(count: Int): String =
    "$count ${pluralRu(count, "исполнитель", "исполнителя", "исполнителей")}"

fun albumsLabel(count: Int): String = "$count ${pluralRu(count, "альбом", "альбома", "альбомов")}"
