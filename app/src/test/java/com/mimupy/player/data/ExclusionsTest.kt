package com.mimupy.player.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExclusionsTest {
    private fun track(
        uri: String = "content://media/external/audio/media/1",
        relativePath: String = "",
        sourceTreeUri: String? = null,
        source: TrackSource = TrackSource.DEVICE,
    ) = buildTrack(
        id = "id:$uri",
        uri = uri,
        rawTitle = "Song",
        rawArtist = "Artist",
        rawAlbum = "Album",
        durationMs = 180_000,
        trackNumber = 1,
        year = 2020,
        relativePath = relativePath,
        fileName = if (relativePath == "Music/Rock/") "Song.MP3" else "song.mp3",
        source = source,
        sourceTreeUri = sourceTreeUri,
    )

    @Test
    fun excludedFileMatchesByUri() {
        val index = buildExclusionIndex(SourceRules(excludedFiles = setOf("content://media/external/audio/media/7")))
        assertTrue(index.excludes(track(uri = "content://media/external/audio/media/7")))
        assertFalse(index.excludes(track(uri = "content://media/external/audio/media/8")))
    }

    @Test
    fun excludedDocumentFileMatchesResolvedMediaStoreUri() {
        val resolved = setOf("content://media/external/audio/media/42")
        val index = buildExclusionIndex(
            SourceRules(excludedFiles = setOf("content://com.android.providers.media.documents/document/audio%3A42")),
            resolvedMediaUris = resolved,
        )
        assertTrue(index.excludes(track(uri = "content://media/external/audio/media/42")))
    }

    @Test
    fun excludedFolderHidesTracksInThatFolderAndNestedFoldersOnly() {
        val tree = "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FRock"
        val index = buildExclusionIndex(SourceRules(excludedFolders = setOf(tree)))

        assertTrue(index.excludes(track(relativePath = "Music/Rock/")))
        assertTrue(index.excludes(track(relativePath = "Music/Rock/Live/2020/")))
        assertFalse(index.excludes(track(relativePath = "Music/Rockabilly/")))
        assertFalse(index.excludes(track(relativePath = "Music/Pop/")))
        assertFalse(index.excludes(track(relativePath = "Rock/")))
    }

    @Test
    fun excludedStorageRootHidesEveryMappedTrack() {
        val tree = "content://com.android.externalstorage.documents/tree/primary%3A"
        val index = buildExclusionIndex(SourceRules(excludedFolders = setOf(tree)))
        assertTrue(index.excludes(track(relativePath = "Music/Pop/")))
        assertTrue(index.excludes(track(relativePath = "")))
    }

    @Test
    fun opaqueProviderFolderOnlyExcludesImportedTracksFromThatTree() {
        val tree = "content://com.google.android.apps.docs.storage/tree/opaque-folder-id"
        val index = buildExclusionIndex(SourceRules(excludedFolders = setOf(tree)))

        val importedFromTree = track(
            uri = "content://com.google.android.apps.docs.storage/document/opaque-folder-id%2Fchild",
            sourceTreeUri = tree,
            source = TrackSource.IMPORTED_FOLDER,
        )
        val importedFromOtherTree = importedFromTree.copy(
            uri = "content://com.google.android.apps.docs.storage/document/other%2Fchild",
            sourceTreeUri = "content://com.google.android.apps.docs.storage/tree/other",
        )
        val device = track(relativePath = "opaque-folder-id/")

        assertTrue(index.excludes(importedFromTree))
        assertFalse(index.excludes(importedFromOtherTree))
        assertFalse(index.excludes(device))
    }

    @Test
    fun importedSubfolderIsHiddenWhenParentFolderIsExcluded() {
        val parent = "content://com.android.externalstorage.documents/tree/primary%3AMusic"
        val child = "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FRock"
        val index = buildExclusionIndex(SourceRules(excludedFolders = setOf(parent)))
        val imported = track(
            uri = "content://com.android.externalstorage.documents/tree/primary%3AMusic%2FRock/document/primary%3AMusic%2FRock%2Fsong.mp3",
            relativePath = "Music/Rock/",
            sourceTreeUri = child,
            source = TrackSource.IMPORTED_FOLDER,
        )
        assertTrue(index.excludes(imported))
    }

    @Test
    fun pickedDocumentHidesMediaStoreFileByRelativePathOnOlderAndroid() {
        val picked = "content://com.android.externalstorage.documents/document/primary%3AMusic%2FRock%2FSong.MP3"
        val index = buildExclusionIndex(SourceRules(excludedFiles = setOf(picked)))
        assertTrue(index.excludes(track(relativePath = "Music/Rock/", uri = "content://media/external/audio/media/99")))
        assertFalse(index.excludes(track(relativePath = "Music/Pop/", uri = "content://media/external/audio/media/100")))
    }

    @Test
    fun excludedImportedFileIsMatchedByDocumentUri() {
        val uri = "content://com.android.externalstorage.documents/document/primary%3AMusic%2Fsong.mp3"
        val index = buildExclusionIndex(SourceRules(excludedFiles = setOf(uri)))
        assertTrue(
            index.excludes(
                track(uri = uri, source = TrackSource.IMPORTED_FILE, relativePath = "Music/")
            )
        )
    }
}
