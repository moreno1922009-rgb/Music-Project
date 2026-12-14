package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.ListQueue
import kotlinx.coroutines.flow.catch

@Composable
internal fun OceansRecent(nav: NavController) {
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    var retry by remember { mutableIntStateOf(0) }
    var failed by remember(retry) { mutableStateOf(false) }
    val songs by remember(db, retry) {
        db.recentlyPlayedSongs(60).catch { failed = true }
    }.collectAsStateWithLifecycle(initialValue = null)
    val rows = songs.orEmpty()
    OceanPage("Recientes", back = { nav.navigateUp() }) {
        item { OceanRow("Historial completo", "Consulta y gestiona todas tus escuchas",
            onClick = { nav.navigate("history") }, icon = R.drawable.history) }
        when {
            failed -> item { TextButton(onClick = { retry++ }) { Text("No se pudo leer el historial. Reintentar") } }
            songs == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            rows.isEmpty() -> item { OceanRow("Aún no hay escuchas", "Aquí verás tus últimas canciones.") }
            player == null -> item { OceanRow("Conectando al reproductor…") }
            else -> itemsIndexed(rows) { index, song ->
                OceanRow(song.song.title, song.artists.joinToString { it.name }, song.song.thumbnailUrl, true,
                    onClick = { player.playQueue(ListQueue(title = "Recientes", items = rows.map { it.toMediaItem() }, startIndex = index)) }) {
                    DockButton(R.drawable.queue_music, "Añadir a la cola", { player.addToQueue(song.toMediaItem()) })
                }
            }
        }
    }
}

@Composable
internal fun OceansQueue(player: PlayerConnection, advanced: () -> Unit) {
    val queue by player.queueSnapshot.collectAsStateWithLifecycle()
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(queue.currentIndex) {
        if (queue.currentIndex in queue.items.indices) state.scrollToItem(queue.currentIndex + 1)
    }
    LazyColumn(Modifier.fillMaxSize(), state = state) {
        stickyHeader {
            Surface(color = OceanNavy) {
                OceanRow("Cola · ${queue.items.size}") {
                    TextButton(onClick = advanced) { Text("Editar cola") }
                }
            }
        }
        if (queue.items.isEmpty()) item { OceanRow("Cola vacía", "Elige una pista desde tu biblioteca.") }
        itemsIndexed(queue.items) { index, track ->
            val current = index == queue.currentIndex
            OceanRow(track.title, if (current) "En reproducción" else track.artist,
                track.artworkUri, true, onClick = { player.playQueueItem(track.uid) }) {
                if (current) {
                    DockButton(R.drawable.equalizer, "Reproducir o pausar", player::togglePlayPause, tint = OceanCyan)
                } else {
                    var open by remember(track.uid) { mutableStateOf(false) }
                    Box {
                        DockButton(R.drawable.more_vert, "Opciones de cola", { open = true })
                        DropdownMenu(open, { open = false }) {
                            DropdownMenuItem(text = { Text("Reproducir después") }, onClick = {
                                open = false
                                player.playQueueItemNext(track.uid)
                            })
                            DropdownMenuItem(text = { Text("Quitar de la cola") }, onClick = {
                                open = false
                                player.removeQueueItems(listOf(track.uid))
                            })
                        }
                    }
                }
            }
        }
    }
}
