package com.mimupy.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryLogicTest {
    private fun track(
        id: String,
        title: String,
        artist: String? = "Artist",
        album: String? = "Album",
        trackNumber: Int = 0,
        durationMs: Long = 180_000,
        year: Int? = 2020,
    ) = buildTrack(
        id = id,
        uri = "content://media/external/audio/media/$id",
        rawTitle = title,
        rawArtist = artist,
        rawAlbum = album,
        durationMs = durationMs,
        trackNumber = trackNumber,
        year = year,
        relativePath = "Music/",
        fileName = "$title.mp3",
        source = TrackSource.DEVICE,
    )

    @Test
    fun cleanTagTreatsBlankAndUnknownAsMissing() {
        assertNull(cleanTag(null))
        assertNull(cleanTag("   "))
        assertNull(cleanTag("<unknown>"))
        assertEquals("Artist", cleanTag("  Artist  "))
    }

    @Test
    fun buildTrackFallsBackForMissingMetadata() {
        val result = buildTrack(
            id = "doc:1",
            uri = "content://example/song",
            rawTitle = null,
            rawArtist = "<unknown>",
            rawAlbum = "",
            durationMs = -5,
            trackNumber = -2,
            year = 0,
            relativePath = "Music\\Rock",
            fileName = "my_great_song.mp3",
            source = TrackSource.IMPORTED_FILE,
        )
        assertEquals("my great song", result.title)
        assertEquals(TrackDefaults.UNKNOWN_ARTIST, result.artist)
        assertEquals(TrackDefaults.UNKNOWN_ALBUM, result.album)
        assertEquals(0L, result.durationMs)
        assertEquals(0, result.trackNumber)
        assertNull(result.year)
        assertEquals("music/rock/", result.relativePath)
        assertTrue(result.albumKey.startsWith(TrackDefaults.UNKNOWN_KEY))
    }

    @Test
    fun knownAlbumKeyIncludesArtistToAvoidMergingNamesakes() {
        val first = track(id = "1", title = "A", artist = "Artist A", album = "Greatest Hits")
        val second = track(id = "2", title = "B", artist = "Artist B", album = "Greatest Hits")
        assertFalse(first.albumKey == second.albumKey)
    }

    @Test
    fun deriveGroupsSortsArtistsAlbumsAndTracks() {
        val tracks = listOf(
            track("1", "Intro", artist = "Beta", album = "Zebra", trackNumber = 2),
            track("2", "Opening", artist = "Beta", album = "Zebra", trackNumber = 1),
            track("3", "Alpha song", artist = "Alpha", album = "Apple", trackNumber = 1),
            track("4", "Loose one", artist = "Alpha", album = null, year = null),
            track("5", "Loose two", artist = "Gamma", album = null, year = null),
            track("6", "Mystery", artist = null, album = null, year = null),
        )

        val groups = deriveGroups(tracks)

        assertEquals(listOf("Alpha", "Beta", "Gamma", TrackDefaults.UNKNOWN_ARTIST), groups.artists.map { it.name })
        val beta = groups.artists.first { it.name == "Beta" }
        assertEquals(listOf("Opening", "Intro"), beta.tracks.map { it.title })
        assertEquals(1, beta.albumCount)
        val alpha = groups.artists.first { it.name == "Alpha" }
        assertEquals(2, alpha.albumCount)

        assertEquals(listOf("Apple", "Zebra", TrackDefaults.UNKNOWN_ALBUM), groups.albums.map { it.title })
        val loose = groups.albums.last()
        assertEquals(3, loose.tracks.size)
        assertEquals(TrackDefaults.VARIOUS_ARTISTS, loose.artist)
        assertNull(loose.year)
        val zebra = groups.albums.first { it.title == "Zebra" }
        assertEquals(listOf("Opening", "Intro"), zebra.tracks.map { it.title })
        assertEquals(2020, zebra.year)
    }

    @Test
    fun singleArtistUnknownAlbumUsesArtistsName() {
        val groups = deriveGroups(listOf(track("1", "One", artist = "Solo", album = null)))
        val loose = groups.albums.single()
        assertEquals(TrackDefaults.UNKNOWN_ALBUM, loose.title)
        assertEquals("Solo", loose.artist)
    }

    @Test
    fun allTracksAreSortedByTitle() {
        val sorted = sortForAllTracks(
            listOf(track("1", "beta"), track("2", "Alpha"), track("3", "gamma"))
        )
        assertEquals(listOf("Alpha", "beta", "gamma"), sorted.map { it.title })
    }

    @Test
    fun durationFormatting() {
        assertEquals("0:00", DurationFormat.clock(0))
        assertEquals("0:00", DurationFormat.clock(-10))
        assertEquals("3:05", DurationFormat.clock(185_000))
        assertEquals("0:03", DurationFormat.clock(2_600))
        assertEquals("1:02:05", DurationFormat.clock(3_725_000))
        assertEquals("меньше минуты", DurationFormat.total(30_000))
        assertEquals("5 мин", DurationFormat.total(5 * 60_000))
        assertEquals("1 ч", DurationFormat.total(60 * 60_000))
        assertEquals("1 ч 12 мин", DurationFormat.total(72 * 60_000))
    }

    @Test
    fun russianPlurals() {
        assertEquals("1 трек", tracksLabel(1))
        assertEquals("2 трека", tracksLabel(2))
        assertEquals("5 треков", tracksLabel(5))
        assertEquals("11 треков", tracksLabel(11))
        assertEquals("21 трек", tracksLabel(21))
        assertEquals("1 альбом", albumsLabel(1))
        assertEquals("3 альбома", albumsLabel(3))
        assertEquals("12 альбомов", albumsLabel(12))
        assertEquals("1 исполнитель", artistsLabel(1))
        assertEquals("4 исполнителя", artistsLabel(4))
        assertEquals("14 исполнителей", artistsLabel(14))
    }

    @Test
    fun metadataParsingHelpers() {
        assertEquals(3, parseTrackNumber("3/12"))
        assertEquals(7, parseTrackNumber(" 07 "))
        assertEquals(0, parseTrackNumber("A1"))
        assertEquals(0, parseTrackNumber(null))
        assertEquals(2021, parseYear("2021-05-01"))
        assertEquals(1999, parseYear("1999"))
        assertNull(parseYear("unknown"))
        assertNull(parseYear("0999"))
    }

    @Test
    fun derivesRelativeFolderFromLegacyDataPath() {
        assertEquals(
            "music/rock/",
            relativePathFromAbsolutePath("/storage/emulated/0/Music/Rock/song.mp3"),
        )
        assertEquals(
            "download/",
            relativePathFromAbsolutePath("/sdcard/Download/file.mp3"),
        )
        assertEquals(
            "music/",
            relativePathFromAbsolutePath("/storage/1234-ABCD/Music/song.mp3"),
        )
        assertEquals("", relativePathFromAbsolutePath("/storage/emulated/0/song.mp3"))
        assertEquals("", relativePathFromAbsolutePath(null))
    }

    @Test
    fun fileFingerprintRequiresKnownSize() {
        assertNull(fileFingerprint("Song.MP3", 0))
        assertEquals("song.mp3|1234", fileFingerprint("Song.MP3", 1234))
    }
}
