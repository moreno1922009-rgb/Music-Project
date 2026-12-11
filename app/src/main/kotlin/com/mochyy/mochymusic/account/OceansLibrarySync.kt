package com.mochyy.mochymusic.account

import android.content.Context
import android.util.AtomicFile
import com.mochyy.mochymusic.db.MusicDatabase
import com.mochyy.mochymusic.db.entities.ArtistEntity
import com.mochyy.mochymusic.db.entities.PlaylistEntity
import com.mochyy.mochymusic.db.entities.PlaylistSongMap
import com.mochyy.mochymusic.db.entities.SongArtistMap
import com.mochyy.mochymusic.db.entities.SongEntity
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

internal object OceansLibrarySync {
    enum class Result { Saved, DifferentAccount, Conflict }

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun sync(context: Context, database: MusicDatabase, session: OceansSupabase.Session): Result =
        mutex.withLock {
            val owner = AtomicFile(File(context.noBackupFilesDir, "oceans-library-owner"))
            val baseline = AtomicFile(File(context.noBackupFilesDir, "oceans-library-baseline"))
            val userId = withContext(Dispatchers.IO) {
                if (owner.baseFile.exists()) owner.readFully().decodeToString() else null
            }
            if (userId != null && userId != session.userId) return@withLock Result.DifferentAccount
            val previous = withContext(Dispatchers.IO) {
                if (userId != null && baseline.baseFile.exists()) {
                    decode(baseline.readFully().decodeToString())
                } else null
            }

            repeat(3) {
                val response = OceansSupabase.readLibrary(session.access)
                val remote = json.decodeFromJsonElement(
                    OceansLibrarySnapshot.serializer(), response.getValue("library"),
                ).also { check(it.schemaVersion == 1) }.normalized()
                val revision = response.getValue("revision").jsonPrimitive.long
                if (userId == null) withContext(Dispatchers.IO) { owner.writeText(session.userId) }

                lateinit var local: OceansLibrarySnapshot
                database.withTransaction { local = librarySnapshot() }
                val merged = mergeOceansLibrary(previous, local, remote)
                if (merged == remote || OceansSupabase.saveLibrary(
                        session.access, revision, json.encodeToJsonElement(merged).jsonObject,
                    )
                ) {
                    database.withTransaction {
                        val latest = librarySnapshot()
                        val result = if (latest == local) merged else mergeOceansLibrary(local, latest, merged)
                        applySnapshot(result, latest)
                    }
                    withContext(Dispatchers.IO) {
                        baseline.writeText(json.encodeToString(OceansLibrarySnapshot.serializer(), merged))
                    }
                    return@withLock Result.Saved
                }
            }
            Result.Conflict
        }

    private fun decode(snapshot: String) =
        json.decodeFromString(OceansLibrarySnapshot.serializer(), snapshot)
            .also { check(it.schemaVersion == 1) }.normalized()

    private fun AtomicFile.writeText(value: String) {
        val output = startWrite()
        try {
            output.write(value.encodeToByteArray())
            finishWrite(output)
        } catch (error: Exception) {
            failWrite(output)
            throw error
        }
    }

    private fun MusicDatabase.librarySnapshot(): OceansLibrarySnapshot {
        val rows = oceansLibrarySongs()
        val ids = rows.mapTo(HashSet()) { it.song.id }
        return OceansLibrarySnapshot(
            songs = rows.map { row ->
                val song = row.song
                OceansLibrarySnapshot.Track(song.id, song.title, song.duration, song.thumbnailUrl?.https(),
                    song.albumName, song.inLibrary != null && !song.addedByLike, song.isVideo,
                    row.artists.map { OceansLibrarySnapshot.Artist(it.id, it.name) })
            },
            favorites = rows.filter { it.song.liked }.map { it.song.id },
            playlists = oceansLibraryPlaylists().map { playlist ->
                OceansLibrarySnapshot.Playlist(playlist.id, playlist.name, playlist.description,
                    playlist.thumbnailUrl?.https(), oceansPlaylistEntries(playlist.id).map { it.songId }.filter { it in ids })
            },
        ).normalized()
    }

    private fun MusicDatabase.applySnapshot(next: OceansLibrarySnapshot, local: OceansLibrarySnapshot) {
        val now = LocalDateTime.now()
        val favorites = next.favorites.toHashSet()
        val nextSongs = next.songs.associateBy { it.id }
        for (song in next.songs) {
            val existing = getSongByIdBlocking(song.id)?.song
            val favorite = song.id in favorites
            if (existing?.isLocal == true) continue
            if (existing == null) {
                insert(SongEntity(id = song.id, title = song.title, duration = song.duration,
                    thumbnailUrl = song.cover?.https(), albumName = song.album, liked = favorite,
                    likedDate = now.takeIf { favorite }, inLibrary = now.takeIf { song.saved || favorite },
                    isVideo = song.video, addedByLike = favorite && !song.saved))
                song.artists.filter { it.id.isNotBlank() && it.name.isNotBlank() }.distinctBy { it.id }
                    .forEachIndexed { position, artist ->
                        insert(ArtistEntity(id = artist.id, name = artist.name))
                        insert(SongArtistMap(songId = song.id, artistId = artist.id, position = position))
                    }
            } else {
                val updated = existing.copy(
                    thumbnailUrl = existing.thumbnailUrl ?: song.cover?.https(),
                    liked = favorite,
                    likedDate = (existing.likedDate ?: now).takeIf { favorite },
                    inLibrary = (existing.inLibrary ?: now).takeIf { song.saved || favorite },
                    addedByLike = favorite && !song.saved,
                )
                if (updated != existing) update(updated)
            }
        }
        for (song in local.songs) {
            if (song.id in nextSongs) continue
            val existing = getSongByIdBlocking(song.id)?.song ?: continue
            if (!existing.isLocal && (existing.liked || existing.inLibrary != null)) {
                update(existing.copy(liked = false, likedDate = null, inLibrary = null, addedByLike = false))
            }
        }

        val localLists = local.playlists.associateBy { it.id }
        val sharedTrackIds = nextSongs.keys + local.songs.map { it.id }
        for (playlist in next.playlists) {
            val existing = playlistEntity(playlist.id)
            val cover = existing?.thumbnailUrl?.takeIf { it.https() == null } ?: playlist.cover?.https()
            if (existing == null) {
                insert(PlaylistEntity(id = playlist.id, name = playlist.name, thumbnailUrl = cover,
                    description = playlist.description, isLocal = true, bookmarkedAt = now))
            } else {
                val updated = existing.copy(name = playlist.name, description = playlist.description, thumbnailUrl = cover)
                if (updated != existing) update(updated)
            }
            if (localLists[playlist.id]?.tracks != playlist.tracks) {
                replaceTrackOrder(playlist, sharedTrackIds)
            }
        }

        val nextLists = next.playlists.mapTo(HashSet()) { it.id }
        for (playlist in local.playlists.filterNot { it.id in nextLists }) {
            val existing = playlistEntity(playlist.id) ?: continue
            // A remote deletion never discards a device-only track or a locally stored cover.
            val containsLocalFiles = oceansPlaylistEntries(playlist.id).any { it.songId !in sharedTrackIds }
            val hasLocalCover = existing.thumbnailUrl?.let { it.https() == null } ?: false
            if (!containsLocalFiles && !hasLocalCover) {
                if (existing.isLocal) delete(existing) else update(existing.copy(bookmarkedAt = null))
            }
        }
    }

    private fun MusicDatabase.replaceTrackOrder(
        playlist: OceansLibrarySnapshot.Playlist,
        sharedTrackIds: Set<String>,
    ) {
        val current = oceansPlaylistEntries(playlist.id)
        val bySong = current.filter { it.songId in sharedTrackIds }.groupBy { it.songId }
            .mapValues { ArrayDeque(it.value) }
        val shared = ArrayDeque(playlist.tracks.map { id ->
            bySong[id]?.removeFirstOrNull() ?: PlaylistSongMap(playlistId = playlist.id, songId = id, position = 0)
        })
        val reordered = buildList {
            for (entry in current) {
                if (entry.songId !in sharedTrackIds) add(entry)
                else shared.removeFirstOrNull()?.let(::add)
            }
            addAll(shared)
        }
        clearPlaylist(playlist.id)
        reordered.forEachIndexed { index, entry -> insert(entry.copy(position = index)) }
    }

    private fun String.https(): String? = takeIf { it.startsWith("https://") }
}
