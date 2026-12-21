package com.mimupy.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PathUtilsTest {
    @Test
    fun percentDecodeHandlesUtf8AndLiterals() {
        assertEquals("Музыка", percentDecode("%D0%9C%D1%83%D0%B7%D1%8B%D0%BA%D0%B0"))
        assertEquals("Music/Rock", percentDecode("Music%2FRock"))
        assertEquals("100% + more", percentDecode("100% + more"))
        assertEquals("a%2", percentDecode("a%2"))
    }

    @Test
    fun parsesExternalStorageTreeUris() {
        val uri = "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FRock"
        val location = parseTreeLocation(uri)
        assertEquals(TreeLocation("primary", "Music/Rock", canMapToMediaStore = true), location)
        assertEquals("music/rock/", treeExclusionPrefix(uri))
        assertEquals("Music/Rock", treeDisplayName(uri))
        assertEquals("primary:Music/Rock", decodeTreeSegment(uri))
    }

    @Test
    fun parsesRawStorageTreeUris() {
        val uri = "content://com.android.providers.downloads.documents/tree/raw%3A%2Fstorage%2Femulated%2F0%2FDownload"
        val location = parseTreeLocation(uri)
        assertEquals("Download", location?.relativePath)
        assertTrue(location?.canMapToMediaStore == true)
        assertEquals("download/", treeExclusionPrefix(uri))
        assertEquals("Download", treeDisplayName(uri))
    }

    @Test
    fun opaqueProviderIsNotMappedToFilesystemPath() {
        val uri = "content://com.google.android.apps.docs.storage/tree/abc123"
        val location = parseTreeLocation(uri)
        assertEquals("", location?.relativePath)
        assertFalse(location?.canMapToMediaStore == true)
        assertNull(treeExclusionPrefix(uri))
        assertEquals("Мой диск", treeDisplayName(uri, fallbackName = "Мой диск"))
    }

    @Test
    fun namesStorageRoots() {
        assertEquals(
            "Внутренний накопитель",
            treeDisplayName("content://com.android.externalstorage.documents/tree/primary%3A"),
        )
        assertEquals(
            "Съёмный накопитель (1234-ABCD)",
            treeDisplayName("content://com.android.externalstorage.documents/tree/1234-ABCD%3A"),
        )
        assertEquals(
            "",
            treeExclusionPrefix("content://com.android.externalstorage.documents/tree/primary%3A"),
        )
    }

    @Test
    fun canonicalTreeUriDropsTrailingDocumentPart() {
        val full = "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FRock/document/primary%3AMusic%2FRock"
        assertEquals(
            "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FRock",
            canonicalTreeUri(full),
        )
        val plain = "content://com.android.externalstorage.documents/tree/primary%3AMusic"
        assertEquals(plain, canonicalTreeUri(plain))
    }

    @Test
    fun derivesParentFolderFromDocumentUri() {
        val external = "content://com.android.externalstorage.documents/document/primary%3AMusic%2FRock%2Fsong.mp3"
        assertEquals("music/rock/", documentParentPrefix(external))
        val media = "content://com.android.providers.media.documents/document/audio%3A123"
        assertEquals("", documentParentPrefix(media))
        assertEquals(123L, mediaStoreIdFromDocumentUri(media))
        assertNull(mediaStoreIdFromDocumentUri(external))
        val raw = "content://com.android.providers.downloads.documents/document/raw%3A%2Fstorage%2Femulated%2F0%2FDownload%2Ftrack.mp3"
        assertEquals("download/", documentParentPrefix(raw))
    }

    @Test
    fun extractsFileNamesFromUris() {
        assertEquals(
            "song.mp3",
            fileNameFromUri("content://com.android.externalstorage.documents/document/primary%3AMusic%2Fsong.mp3"),
        )
        assertEquals(
            "opaque-id",
            fileNameFromUri("content://example.provider/document/opaque-id"),
        )
        assertEquals("track.flac", fileNameFromUri("file:///storage/emulated/0/Music/track.flac"))
    }

    @Test
    fun recognizesSupportedAudioFiles() {
        assertTrue(isAudioFile("song.mp3", "audio/mpeg"))
        assertTrue(isAudioFile("song.MP3", "application/octet-stream"))
        assertTrue(isAudioFile("song.opus", null))
        assertTrue(isAudioFile("track.bin", "audio/flac"))
        assertFalse(isAudioFile("cover.jpg", "image/jpeg"))
        assertFalse(isAudioFile("video.mp4", "video/mp4"))
        assertFalse(isAudioFile("notes.txt", "text/plain"))
    }
}
