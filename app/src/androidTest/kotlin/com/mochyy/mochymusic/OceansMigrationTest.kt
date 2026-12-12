package com.mochyy.mochymusic

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.mochyy.mochymusic.db.entities.PlaylistEntity
import com.mochyy.mochymusic.db.entities.PlaylistSongMap
import com.mochyy.mochymusic.db.entities.SongEntity
import com.mochyy.mochymusic.importer.transfer.TransferImporter
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

// CI runs each phase separately on a disposable emulator, with a fresh process for restore.
class OceansMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val access by lazy { EntryPointAccessors.fromApplication(context, TransferAccess::class.java) }
    private val archive get() = Uri.fromFile(File(context.cacheDir, "oceans-test.zip"))
    private val ids = listOf("oceans-test-z", "oceans-test-a")

    @Before fun isolated() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("disposable") == "yes")
        // Local ZIP and Room migration tests must never depend on a live account.
        check(BuildConfig.OCEANS_SUPABASE_URL.isEmpty() &&
            BuildConfig.OCEANS_SUPABASE_PUBLISHABLE_KEY.isEmpty()) {
            "Migration test requires an isolated guest build, not a live backend"
        }
    }

    @Test fun exportLibrary() = runBlocking {
        access.library().withTransaction {
            insert(PlaylistEntity(id = "fixture", name = "Marea"))
            ids.forEachIndexed { i, key ->
                insert(SongEntity(id = key, title = key, liked = i == 0, inLibrary = LocalDateTime.now()))
                insert(PlaylistSongMap(playlistId = "fixture", songId = key, position = i))
            }
        }
        val manifest = access.exporter().export(archive) {}.getOrThrow()
        check(manifest.songs >= 2 && manifest.playlists >= 1)
    }

    @Test fun importLibrary() = runBlocking {
        check(access.library().playlistSongs("fixture").first().isEmpty())
        val importer = TransferImporter(context)
        val info = importer.peek(archive).getOrThrow()
        check(info.songs >= 2 && info.playlists >= 1)
        importer.stage(archive) {}.getOrThrow()
        Unit
    }

    @Test fun verifyLibrary() = runBlocking {
        val songs = access.library().playlistSongs("fixture").first().map { it.song.song }
        check(songs.map { it.id } == ids)
        check(songs.map { it.liked } == listOf(true, false))
        check(songs.all { it.inLibrary != null })
    }
}
