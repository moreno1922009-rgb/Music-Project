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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Explicit first merge. Existing rows, local audio paths and device-only playlist entries stay local. */
internal object OceansLibrarySync {
    enum class Result { Saved, DifferentAccount, Conflict }

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val reservedPlaylists = setOf(PlaylistEntity.LIKED_PLAYLIST_ID, PlaylistEntity.DOWNLOADED_PLAYLIST_ID)

    suspend fun sync(context: Context, database: MusicDatabase, session: OceansSupabase.Session): Result =
        mutex.withLock {
            val owner = AtomicFile(File(context.noBackupFilesDir, "oceans-library-owner"))
            var bound = withContext(Dispatchers.IO) {
                if (owner.baseFile.exists()) owner.readFully().decodeToString() else null
            }
            if (bound != null && bound != session.userId) return@withLock Result.DifferentAccount

            repeat(3) {
                val response = OceansSupabase.readLibrary(session.access)
                val remote = json.decodeFromJsonElement(Library.serializer(), response.getValue("library"))
                check(remote.schemaVersion == 1)
                val revision = response.getValue("revision").jsonPrimitive.long

                if (bound == null) withContext(Dispatchers.IO) {
                    val output = owner.startWrite()
                    try {
                        output.write(session.userId.encodeToByteArray())
                        owner.finishWrite(output)
                        bound = session.userId
                    } catch (error: Exception) {
                        owner.failWrite(output)
                        throw error
                    }
                }

                lateinit var snapshot: Library
                database.withTransaction {
                    merge(remote)
                    snapshot = librarySnapshot()
                }
                if (snapshot == remote || OceansSupabase.saveLibrary(
                        session.access, revision, json.encodeToJsonElement(snapshot).jsonObject,
                    )
                ) return@withLock Result.Saved
            }
            Result.Conflict
        }

    private fun MusicDatabase.librarySnapshot(): Library {
        val rows = oceansLibrarySongs()
        val ids = rows.mapTo(HashSet()) { it.song.id }
        return Library(
            songs = rows.map { row ->
                val song = row.song
                Track(song.id, song.title, song.duration, song.thumbnailUrl?.https(), song.albumName,
                    song.inLibrary != null, song.isVideo, row.artists.map { Artist(it.id, it.name) })
            },
            favorites = rows.filter { it.song.liked }.map { it.song.id },
            playlists = oceansLibraryPlaylists().filterNot { it.id in reservedPlaylists }.map { playlist ->
                ListSnapshot(playlist.id, playlist.name, playlist.description, playlist.thumbnailUrl?.https(),
                    oceansPlaylistEntries(playlist.id).map { it.songId }.filter { it in ids })
            },
        )
    }

    private fun MusicDatabase.merge(remote: Library) {
        val now = LocalDateTime.now()
        val favorites = remote.favorites.toHashSet()
        val receivedIds = HashSet<String>()
        for (song in remote.songs) {
            if (song.id.isBlank() || song.title.isBlank() || !receivedIds.add(song.id)) continue
            val existing = getSongByIdBlocking(song.id)?.song
            val favorite = song.id in favorites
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
            } else if (!existing.isLocal && ((favorite && !existing.liked) ||
                    ((song.saved || favorite) && existing.inLibrary == null))) {
                update(existing.copy(
                    liked = existing.liked || favorite,
                    likedDate = existing.likedDate ?: now.takeIf { favorite },
                    inLibrary = existing.inLibrary ?: now,
                    addedByLike = existing.addedByLike || (existing.inLibrary == null && favorite && !song.saved),
                ))
            }
        }
        for (playlist in remote.playlists.distinctBy { it.id }) {
            if (playlist.id.isBlank() || playlist.id in reservedPlaylists || playlist.name.isBlank()) continue
            val existing = playlistEntity(playlist.id)
            if (existing == null) insert(PlaylistEntity(id = playlist.id, name = playlist.name,
                thumbnailUrl = playlist.cover?.https(), description = playlist.description,
                isLocal = true, bookmarkedAt = now))
            val local = oceansPlaylistEntries(playlist.id)
            val remaining = local.groupingBy { it.songId }.eachCount().toMutableMap()
            var position = (local.maxOfOrNull { it.position } ?: -1) + 1
            for (id in playlist.tracks) {
                if (id !in receivedIds) continue
                val count = remaining[id] ?: 0
                if (count > 0) remaining[id] = count - 1
                else insert(PlaylistSongMap(playlistId = playlist.id, songId = id, position = position++))
            }
        }
    }

    private fun String.https(): String? = takeIf { it.startsWith("https://") }

    @Serializable
    private data class Library(
        val schemaVersion: Int = 1,
        val songs: List<Track> = emptyList(),
        val favorites: List<String> = emptyList(),
        val playlists: List<ListSnapshot> = emptyList(),
    )

    @Serializable
    private data class Track(
        val id: String, val title: String, val duration: Int,
        val cover: String?, val album: String?, val saved: Boolean,
        val video: Boolean, val artists: List<Artist>,
    )

    @Serializable private data class Artist(val id: String, val name: String)

    @Serializable
    private data class ListSnapshot(
        val id: String, val name: String, val description: String?,
        val cover: String?, val tracks: List<String>,
    )
}
