package com.mochyy.mochymusic.account

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OceansLibrarySnapshotTest {
    private val trackA = track("a")
    private val trackB = track("b")
    private val trackC = track("c")
    private val cover = "https://example.test/playlist-cover.jpg"

    @Test
    fun firstSyncKeepsBothLibrariesAndPlaylistOrder() {
        val local = library(listOf(trackA, trackB), listOf("a"), playlist("a", "a", "b"))
        val remote = library(listOf(trackA, trackC), listOf("c"), playlist("a", "c").copy(cover = cover))
        val merged = mergeOceansLibrary(null, local, remote)

        assertEquals(listOf("a", "b", "c"), merged.songs.map { it.id })
        assertEquals(listOf("a", "c"), merged.favorites)
        assertEquals(listOf("a", "a", "b", "c"), merged.playlists.single().tracks)
        assertEquals(cover, merged.playlists.single().cover)
        assertEquals(merged, mergeOceansLibrary(merged, merged, merged))
    }

    @Test
    fun queuedLocalRemovalsSurviveUnchangedRemoteSnapshot() {
        val before = library(listOf(trackA, trackB), listOf("a"), playlist("a", "b"))
        val offline = library(listOf(trackB), emptyList(), playlist("b"))
        assertEquals(offline, mergeOceansLibrary(before, offline, before))
    }

    @Test
    fun remoteRemovalStaysRemovedAfterAnotherSync() {
        val before = library(listOf(trackA), listOf("a"), playlist("a"))
        val remote = OceansLibrarySnapshot()
        val merged = mergeOceansLibrary(before, before, remote)
        assertEquals(remote, merged)
        assertEquals(remote, mergeOceansLibrary(merged, merged, remote))
    }

    @Test
    fun remotePlaylistRemovalsCombineWithLocalReorderAndRemoteAdditions() {
        val before = library(listOf(trackA, trackB), emptyList(), playlist("a", "b", "b"))
        val local = before.copy(playlists = listOf(playlist("b", "b", "a")))
        val remote = library(listOf(trackA, trackB, trackC), emptyList(), playlist("a", "b", "c"))
        val merged = mergeOceansLibrary(before, local, remote)
        assertEquals(listOf("b", "a", "c"), merged.playlists.single().tracks)
    }

    @Test
    fun retryWithNewRevisionKeepsNewRemoteAndOfflineLocalEdit() {
        val before = library(listOf(trackA), listOf("a"), playlist("a"))
        val local = before.copy(playlists = listOf(playlist("a").copy(description = "Hecho sin red")))
        val newerRemote = library(listOf(trackA, trackB), listOf("a", "b"),
            playlist("a", "b").copy(cover = cover))
        val merged = mergeOceansLibrary(before, local, newerRemote)
        assertEquals(listOf("a", "b"), merged.favorites)
        assertEquals(listOf("a", "b"), merged.playlists.single().tracks)
        assertEquals("Hecho sin red", merged.playlists.single().description)
        assertEquals(cover, merged.playlists.single().cover)
    }

    @Test
    fun favoritingAndSavingAreIndependent() {
        val before = library(listOf(trackA), listOf("a"), playlist("a"))
        val local = before.copy(favorites = emptyList())
        val merged = mergeOceansLibrary(before, local, before)
        assertTrue(merged.favorites.isEmpty())
        assertTrue(merged.songs.single().saved)
    }

    @Test
    fun persistedBaselineKeepsPlaylistOrderAndCover() {
        val before = library(listOf(trackA, trackB), listOf("b"),
            playlist("b", "a", "b").copy(description = "Mi lista", cover = cover))
        val serializer = OceansLibrarySnapshot.serializer()
        val restored = Json.decodeFromString(serializer, Json.encodeToString(serializer, before))
        assertEquals(before, restored)
    }

    @Test fun historyMergesBySongAndTimeWithConsent() {
        val a = OceansLibrarySnapshot.Listen(trackA, 100, 30)
        val b = OceansLibrarySnapshot.Listen(trackB, 101, 40)
        assertEquals(listOf(b, a), mergeHistory(null, listOf(a), listOf(a, b)))
        assertEquals(listOf(b), mergeHistory(listOf(a), listOf(b), listOf(a)))
        assertEquals(listOf(a), mergeHistory(listOf(a), listOf(a), null))
        assertEquals(listOf(b), mergeHistory(null, null, listOf(b)))
        assertNull(mergeHistory(null, null, null))
        assertEquals(500, mergeHistory(null, (1L..501).map { a.copy(at = it) }, null)?.size)
    }

    private fun track(id: String) = OceansLibrarySnapshot.Track(
        id, id.uppercase(), 120, null, null, saved = true, video = false, artists = emptyList(),
    )

    private fun playlist(vararg tracks: String) = OceansLibrarySnapshot.Playlist(
        "playlist", "Oceans", description = null, cover = null, tracks = tracks.toList(),
    )

    private fun library(
        songs: List<OceansLibrarySnapshot.Track>,
        favorites: List<String>,
        playlist: OceansLibrarySnapshot.Playlist,
    ) = OceansLibrarySnapshot(songs = songs, favorites = favorites, playlists = listOf(playlist))
}
