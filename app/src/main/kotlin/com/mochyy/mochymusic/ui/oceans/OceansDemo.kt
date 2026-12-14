package com.mochyy.mochymusic.ui.oceans

import android.net.Uri
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.db.entities.LyricsEntity
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.models.MediaMetadata
import com.mochyy.mochymusic.playback.queues.ListQueue
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OceansDemo(modifier: Modifier = Modifier, label: String? = null) {
    val context = LocalContext.current
    val player = LocalPlayerConnection.current
    val database = LocalDatabase.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Button(
        modifier = modifier,
        enabled = player != null && !running,
        onClick = {
            if (player != null && !running) {
                running = true
                failed = false
                scope.launch {
                    try {
                        val track = withContext(Dispatchers.IO) {
                            val audio = File(context.filesDir, "oceans-pulso.wav")
                            if (!audio.isFile) {
                                val pending = File.createTempFile("oceans-pulso", ".wav", context.filesDir)
                                try {
                                    context.assets.open("oceans/pulso.wav").use { input ->
                                        pending.outputStream().use { output -> input.copyTo(output) }
                                    }
                                    if (!pending.renameTo(audio)) throw IOException("Could not store Pulso azul")
                                } finally {
                                    pending.delete()
                                }
                            }
                            MediaMetadata(
                                id = "LOCAL_oceans_pulso",
                                title = "Pulso azul",
                                artists = listOf(MediaMetadata.Artist(id = null, name = "Oceans")),
                                duration = 36,
                                localUri = Uri.fromFile(audio).toString(),
                            )
                        }
                        val lrc = withContext(Dispatchers.IO) {
                            context.assets.open("oceans/pulso.lrc").bufferedReader().use { it.readText() }
                        }
                        val existing = withContext(Dispatchers.IO) { database.song(track.id).first() }
                        database.withTransaction {
                            if (existing == null) insert(track.toSongEntity().copy(isLocal = true))
                            upsert(LyricsEntity(track.id, lrc, provider = "Oceans"))
                        }
                        player.playQueue(ListQueue(title = track.title, items = listOf(track.toMediaItem())))
                    } catch (_: IOException) {
                        failed = true
                    } finally {
                        running = false
                    }
                }
            }
        },
    ) {
        Text(if (failed) stringResource(R.string.oceans_demo_error) else label ?: stringResource(R.string.oceans_demo))
    }
}
