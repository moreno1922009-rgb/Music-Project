package com.mochyy.mochymusic.account

import kotlinx.serialization.Serializable

@Serializable
internal data class OceansLibrarySnapshot(
    val schemaVersion: Int = 1,
    val songs: List<Track> = emptyList(),
    val favorites: List<String> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val history: List<Listen>? = null,
) {
    @Serializable
    data class Track(
        val id: String,
        val title: String,
        val duration: Int,
        val cover: String?,
        val album: String?,
        val saved: Boolean,
        val video: Boolean,
        val artists: List<Artist>,
    )

    @Serializable data class Listen(val track: Track, val at: Long, val played: Long) {
        val key get() = track.id to at
    }

    @Serializable data class Artist(val id: String, val name: String)

    @Serializable
    data class Playlist(
        val id: String,
        val name: String,
        val description: String?,
        val cover: String?,
        val tracks: List<String>,
    )

    fun normalized(): OceansLibrarySnapshot {
        val tracks = songs.filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }.sortedBy { it.id }
        val ids = tracks.mapTo(HashSet()) { it.id }
        return copy(
            songs = tracks,
            favorites = favorites.filter { it in ids }.distinct().sorted(),
            playlists = playlists.filter { it.id.isNotBlank() && it.name.isNotBlank() && it.id !in reservedPlaylistIds }
                .distinctBy { it.id }.sortedBy { it.id }
                .map { it.copy(tracks = it.tracks.filter(ids::contains)) },
        )
    }

    companion object {
        val reservedPlaylistIds = setOf("LP_LIKED", "LP_DOWNLOADED")
    }
}

internal fun mergeOceansLibrary(
    previous: OceansLibrarySnapshot?,
    local: OceansLibrarySnapshot,
    remote: OceansLibrarySnapshot,
): OceansLibrarySnapshot {
    val oldFavorites = previous?.favorites.orEmpty().toSet()
    val localFavorites = local.favorites.toSet()
    val remoteFavorites = remote.favorites.toSet()
    val favorites = (localFavorites + remoteFavorites).filter { id ->
        val here = id in localFavorites
        val there = id in remoteFavorites
        if (previous == null) here || there else choose(id in oldFavorites, here, there)
    }.toSet()

    val oldLists = previous?.playlists.orEmpty().associateBy { it.id }
    val localLists = local.playlists.associateBy { it.id }
    val remoteLists = remote.playlists.associateBy { it.id }
    val playlists = (localLists.keys + remoteLists.keys).mapNotNull { id ->
        val old = oldLists[id]
        val here = localLists[id]
        val there = remoteLists[id]
        when {
            here == null || there == null -> (here ?: there)?.takeUnless { it == old }
            old == null -> here.copy(
                description = here.description ?: there.description,
                cover = here.cover ?: there.cover,
                tracks = mergeTrackOrder(emptyList(), here.tracks, there.tracks),
            )
            else -> here.copy(
                name = choose(old.name, here.name, there.name),
                description = choose(old.description, here.description, there.description),
                cover = choose(old.cover, here.cover, there.cover),
                tracks = mergeTrackOrder(old.tracks, here.tracks, there.tracks),
            )
        }
    }

    val oldSongs = previous?.songs.orEmpty().associateBy { it.id }
    val localSongs = local.songs.associateBy { it.id }
    val remoteSongs = remote.songs.associateBy { it.id }
    val playlistTracks = playlists.flatMapTo(HashSet()) { it.tracks }
    val songs = (localSongs.keys + remoteSongs.keys).mapNotNull { id ->
        val old = oldSongs[id]
        val here = localSongs[id]
        val there = remoteSongs[id]
        val exemplar = here ?: there ?: return@mapNotNull null
        val localSaved = here?.saved == true
        val remoteSaved = there?.saved == true
        val saved = if (previous == null) localSaved || remoteSaved
            else choose(old?.saved == true, localSaved, remoteSaved)
        if (!saved && id !in favorites && id !in playlistTracks) return@mapNotNull null
        exemplar.copy(saved = saved, cover = exemplar.cover ?: there?.cover)
    }
    // Null represents an older client or a device without history consent.
    val history = mergeHistory(previous?.history, local.history, remote.history)
    return OceansLibrarySnapshot(songs = songs, favorites = favorites.toList(),
        playlists = playlists, history = history).normalized()
}

// Compatible changes from both devices are kept. For two competing edits of the same
// value, the device finishing this sync keeps its edit.
private fun <T> choose(previous: T, local: T, remote: T): T =
    if (local == previous) remote else local

private fun mergeTrackOrder(previous: List<String>, local: List<String>, remote: List<String>): List<String> {
    if (local == previous) return remote
    if (remote == previous || local == remote) return local

    val oldCounts = previous.groupingBy { it }.eachCount()
    val localCounts = local.groupingBy { it }.eachCount()
    val remoteCounts = remote.groupingBy { it }.eachCount()
    val remaining = (localCounts.keys + remoteCounts.keys).associateWithTo(HashMap()) { id ->
        val before = oldCounts[id] ?: 0
        val here = localCounts[id] ?: 0
        val there = remoteCounts[id] ?: 0
        when {
            here == before -> there
            there == before -> here
            here < before || there < before -> minOf(here, there)
            else -> maxOf(here, there)
        }
    }
    return buildList {
        for (id in local + remote) {
            val count = remaining.getValue(id)
            if (count == 0) continue
            add(id)
            remaining[id] = count - 1
        }
    }
}

internal fun mergeHistory(
    previous: List<OceansLibrarySnapshot.Listen>?,
    local: List<OceansLibrarySnapshot.Listen>?,
    remote: List<OceansLibrarySnapshot.Listen>?,
): List<OceansLibrarySnapshot.Listen>? {
    if (local == null) return remote
    val old = previous.orEmpty().mapTo(hashSetOf()) { it.key }
    val here = local.mapTo(hashSetOf()) { it.key }
    val there = remote.orEmpty().mapTo(hashSetOf()) { it.key }
    return (local + remote.orEmpty()).filter {
        it.at > 0 && it.played >= 0 && it.track.id.isNotBlank() &&
            (it.key !in old || it.key in here && (remote == null || it.key in there))
    }.distinctBy { it.key }.sortedWith(compareByDescending<OceansLibrarySnapshot.Listen> { it.at }
        .thenBy { it.track.id }).take(500)
}
