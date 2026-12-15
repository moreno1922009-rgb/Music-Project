package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.db.entities.PlaylistEvent
import com.mochyy.mochymusic.db.entities.PlaylistSong
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.component.TopToaster
import com.mochyy.mochymusic.ui.menu.SongMenu
import java.time.LocalDateTime
import kotlinx.coroutines.launch

internal const val OceansPlaylistRoute = "oceans_playlist/{playlistId}"

@Composable
internal fun OceansPlaylist(nav: NavController, id: String, modifier: Modifier = Modifier, embedded: Boolean = false) {
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val menu = LocalMenuState.current
    val scope = rememberCoroutineScope()
    val playlist by remember(db, id) { db.playlist(id) }.collectAsState(initial = null)
    val loaded by remember(db, id) { db.playlistSongs(id) }.collectAsState(initial = null)
    val list = playlist
    val tracks = loaded.orEmpty()
    val editable = list?.playlist?.let { it.isEditable && it.browseId == null } == true
    var rename by rememberSaveable(id) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(id) { mutableStateOf(false) }
    var ordering by rememberSaveable(id) { mutableStateOf(false) }
    var writing by remember(id) { mutableStateOf(false) }
    var error by remember(id) { mutableStateOf<String?>(null) }

    fun change(trackId: Int? = null, offset: Int = 0) {
        if (writing) return
        writing = true
        error = null
        scope.launch {
            try {
                db.withTransaction {
                    val current = checkNotNull(playlistEntityBlocking(id))
                    check(current.isEditable && current.browseId == null)
                    if (trackId == null) {
                        delete(current)
                    } else {
                        val rows = playlistSongMaps(id, 0)
                        val from = rows.indexOfFirst { it.id == trackId }
                        if (from < 0 || from + offset !in rows.indices) return@withTransaction
                        move(id, rows[from].position, rows[from + offset].position)
                        update(current.copy(lastUpdateTime = LocalDateTime.now()))
                    }
                }
                if (trackId == null && !embedded) nav.navigateUp()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "No se pudo modificar la lista. Vuelve a intentarlo."
            } finally {
                writing = false
            }
        }
    }
    var removeId by rememberSaveable(id) { mutableStateOf<Int?>(null) }
    val removing = tracks.firstOrNull { it.map.id == removeId }

    fun play(items: List<PlaylistSong>, index: Int, shuffled: Boolean = false) {
        val connection = player ?: return
        val current = list ?: return
        if (items.isEmpty()) return
        connection.playQueue(ListQueue(
            title = current.title,
            items = items.map { it.song.toMediaItem() },
            startIndex = index,
            playlistId = if (shuffled) null else current.id,
            disableShuffle = !shuffled && current.playlist.mixItEnabled,
        ))
        db.query { insert(PlaylistEvent(playlistId = current.id, timestamp = LocalDateTime.now())) }
    }

    val back: (() -> Unit)? = if (embedded) null else { { nav.navigateUp() } }
    OceanPage(list?.title ?: "Lista", back = back, modifier = modifier) {
        when {
            loaded == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            list == null -> item { OceanRow("Lista no disponible", "Regresa a Biblioteca para elegir otra lista.") }
            else -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center) {
                        val millis = oceansNavigationMillis()
                        val cover = remember { Animatable(if (millis > 0) .9f else 1f) }
                        LaunchedEffect(millis) { cover.animateTo(1f, tween(millis)) }
                        Box(Modifier.widthIn(max = if (embedded) 280.dp else 360.dp).graphicsLayer {
                            scaleX = cover.value
                            scaleY = cover.value
                        }) { OceanPlaylistCover(list.title, list.thumbnailUrl) }
                    }
                    Text("${tracks.size} canciones", style = MaterialTheme.typography.labelLarge)
                    list.playlist.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    }
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = player != null && tracks.isNotEmpty(), onClick = { play(tracks, 0) }) { Text("Reproducir") }
                        TextButton(enabled = player != null && tracks.isNotEmpty(), onClick = { play(tracks.shuffled(), 0, true) }) {
                            Text("Aleatorio")
                        }
                    }
                    if (editable) {
                        Row {
                            TextButton(onClick = { rename = true }, enabled = !writing) { Text("Editar") }
                            TextButton(onClick = { ordering = !ordering }, enabled = !writing && tracks.size > 1) {
                                Text(if (ordering) "Listo" else "Ordenar")
                            }
                            TextButton(onClick = { confirmDelete = true }, enabled = !writing) { Text("Eliminar") }
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { nav.navigate("local_playlist/$id") }) { Text("Gestionar lista y transiciones") }
                }
                if (tracks.isEmpty()) item { OceanRow("Lista vacía", "Agrega canciones desde Buscar o Biblioteca.") }
                itemsIndexed(tracks, key = { _, track -> track.map.id }) { index, track ->
                    val song = track.song
                    val toggleLike = oceanLikeAction(song.song.id, song.song.liked)
                    OceanRow(song.song.title, song.artists.joinToString { it.name }, song.song.thumbnailUrl, true,
                        onClick = { play(tracks, index) }) {
                        if (ordering && editable && tracks.size > 1) {
                            DockButton(R.drawable.arrow_upward, "Subir pista", { change(track.map.id, -1) }, !writing && index > 0)
                            DockButton(R.drawable.arrow_downward, "Bajar pista", { change(track.map.id, 1) }, !writing && index < tracks.lastIndex)
                        } else if (player != null) OceanTrackActions(
                            onNext = { player.playNext(song.toMediaItem()) },
                            onQueue = { player.addToQueue(song.toMediaItem()) },
                            liked = song.song.liked,
                            onLike = toggleLike,
                            onRemove = if (editable) ({ removeId = track.map.id }) else null,
                            onMore = { menu.show { SongMenu(song, navController = nav, playlistSong = track, onDismiss = menu::dismiss) } },
                        )
                    }
                }
            }
        }
    }
    if (rename && editable && list != null) OceansPlaylistEditor(
        onDismiss = { rename = false }, onCreated = { rename = false }, original = list.playlist,
    )
    if (confirmDelete && editable && list != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Eliminar playlist") },
        text = { Text("Se eliminará «${list.title}». Las canciones seguirán en la biblioteca.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; change() }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
    )
    if (editable && removing != null) AlertDialog(
        onDismissRequest = { removeId = null },
        title = { Text("Quitar de la lista") },
        text = { Text("«${removing.song.song.title}» se quitará de esta lista.") },
        confirmButton = {
            TextButton(onClick = {
                removeId = null
                scope.launch {
                    var removed = removing.map
                    var deleted = false
                    db.withTransaction {
                        if (playlistEntityBlocking(id)?.let { it.isEditable && it.browseId == null } != true) return@withTransaction
                        removed = playlistSongMaps(id, 0).firstOrNull { it.id == removed.id } ?: return@withTransaction
                        move(id, removed.position, Int.MAX_VALUE)
                        delete(removed.copy(position = Int.MAX_VALUE))
                        deleted = true
                    }
                    if (deleted) TopToaster.show(
                        text = "«${removing.song.song.title}» se quitó de la lista",
                        thumbnail = removing.song.song.thumbnailUrl,
                        iconRes = R.drawable.playlist_add,
                        actionLabel = "Deshacer",
                        onAction = {
                            db.transaction {
                                if (playlistEntityBlocking(id)?.let { it.isEditable && it.browseId == null } != true) return@transaction
                                val entries = playlistSongMaps(id, 0)
                                if (entries.any { it.id == removed.id }) return@transaction
                                val end = (entries.lastOrNull()?.position ?: -1) + 1
                                insert(removed.copy(position = Int.MAX_VALUE))
                                move(id, Int.MAX_VALUE, removed.position.coerceAtMost(end))
                            }
                        },
                    )
                }
            }) { Text("Quitar") }
        },
        dismissButton = { TextButton(onClick = { removeId = null }) { Text("Cancelar") } },
    )
}

@Composable
internal fun OceanTrackActions(
    onNext: () -> Unit,
    onQueue: () -> Unit,
    onMore: () -> Unit,
    liked: Boolean? = null,
    onLike: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        DockButton(R.drawable.more_vert, "Opciones de canción", { open = true })
        DropdownMenu(open, { open = false }, containerColor = OceanPanel) {
            DropdownMenuItem(text = { Text("Reproducir después") }, onClick = { open = false; onNext() })
            DropdownMenuItem(text = { Text("Añadir a la cola") }, onClick = { open = false; onQueue() })
            if (liked != null && onLike != null) DropdownMenuItem(
                text = { Text(if (liked) "Quitar de favoritos" else "Marcar como favorito") },
                onClick = { open = false; onLike() },
            )
            if (onRemove != null) DropdownMenuItem(
                text = { Text("Quitar de esta lista") }, onClick = { open = false; onRemove() },
            )
            DropdownMenuItem(text = { Text("Más acciones") }, onClick = { open = false; onMore() })
        }
    }
}
