package com.mochyy.mochymusic.ui.oceans

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.mochyy.mochymusic.account.OceansSupabase
import com.mochyy.mochymusic.utils.dataStore
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mochyy.mochymusic.playlistcover.PlaylistCoverStore
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.time.LocalDateTime
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.menu.SongMenu
import com.mochyy.mochymusic.db.entities.PlaylistEntity
import com.mochyy.mochymusic.db.entities.Song
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.ui.menu.YouTubeSongMenu
import com.mochyy.mochymusic.viewmodels.HomeViewModel
import com.music.innertube.models.SongItem
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.ui.component.navigateToTab
import com.mochyy.mochymusic.ui.screens.Screens
import com.mochyy.mochymusic.ui.screens.settings.importsync.ImportSyncRoute

@Composable
internal fun OceansLibrary(nav: NavController) {
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val saved by remember(db) { db.likedSongsByCreateDateAsc() }.collectAsState(initial = emptyList())
    val lists by remember(db) { db.playlistsByCreateDateAsc() }.collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableStateOf("Favoritos") }
    val downloads by remember(db) { db.downloadedSongsByCreateDateAsc() }.collectAsState(initial = emptyList())
    var creating by rememberSaveable { mutableStateOf(false) }
    var newPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf("") }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    val libraryFilter = filter.trim()
    val columns = if (isOceansTablet() && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 1050) 3 else 2
    OceanPage("Biblioteca", heading = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Biblioteca", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { tab = "Playlists"; creating = true }) { Text("+ Nueva") }
        }
    }) {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Favoritos", "Playlists", "Descargas").forEach { label ->
                    FilterChip(selected = tab == label, onClick = { tab = label }, label = { Text(label) })
                }
                TextButton(onClick = { nav.navigate(ImportSyncRoute) }) { Text("Importar") }
            }
        }
        item {
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it.take(120) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Buscar en $tab") },
                singleLine = true,
                trailingIcon = {
                    if (filter.isNotEmpty()) TextButton(onClick = { filter = "" }) { Text("Limpiar") }
                },
            )
        }
        if (tab == "Playlists") {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    OceanSection("Mis playlists")
                    Text("${lists.size} listas", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (lists.isNotEmpty()) item {
                FilterChip(alphabetical, { alphabetical = !alphabetical },
                    label = { Text(if (alphabetical) "Orden alfabético" else "Más recientes primero") })
            }
            val matches = lists.filter { it.title.contains(libraryFilter, ignoreCase = true) }
            val ordered = if (alphabetical) matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
                else matches.asReversed()
            if (lists.isEmpty()) item { OceanRow("Todavía no hay playlists", "Crea una lista o importa tu música.") }
            else if (ordered.isEmpty()) item { OceanRow("Ninguna playlist coincide") }
            itemsIndexed(ordered.chunked(columns)) { _, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { list ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable {
                            nav.navigate("oceans_playlist/${list.id}")
                        }) {
                            if (list.id == newPlaylistId) NewlyCreatedCover(list.title, list.thumbnailUrl)
                            else OceanPlaylistCover(list.title, list.thumbnailUrl)
                            Text(list.title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                            Text("${list.songCount} canciones", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            val tracks = (if (tab == "Descargas") downloads else saved).asReversed().filter { song ->
                song.song.title.contains(libraryFilter, ignoreCase = true) ||
                    song.artists.any { it.name.contains(libraryFilter, ignoreCase = true) }
            }
            if (tracks.isEmpty()) item {
                when {
                    libraryFilter.isNotEmpty() -> OceanRow("Ninguna canción coincide")
                    tab == "Descargas" -> OceanRow("Aún no hay descargas", "Descarga canciones para escucharlas sin conexión.")
                    else -> OceanRow("Aún no hay favoritos", "Marca una canción con el corazón del reproductor.")
                }
            } else if (player != null) item {
                TextButton(onClick = {
                    player.playQueue(ListQueue(tab, tracks.shuffled().map { it.toMediaItem() }, 0))
                }) { Text("Reproducir en aleatorio") }
            }
            itemsIndexed(tracks, key = { _, song -> song.song.id }) { index, song ->
                OceanSong(song, player, nav) { player?.playQueue(ListQueue(tab, tracks.map { it.toMediaItem() }, index)) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { nav.navigate("library/songs") }) { Text("Canciones") }
                TextButton(onClick = { nav.navigate("library/albums") }) { Text("Álbumes") }
                TextButton(onClick = { nav.navigate("library/artists") }) { Text("Artistas") }
            }
        }
    }
    if (creating) OceansCreatePlaylist(
        onDismiss = { creating = false },
        onCreated = { id ->
            filter = ""
            newPlaylistId = id
            creating = false
        },
    )
}

@Composable
private fun NewlyCreatedCover(title: String, artwork: String?) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(visible, enter = fadeIn() + expandVertically()) {
        OceanPlaylistCover(title, artwork)
    }
}

@Composable
private fun OceansCreatePlaylist(onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val database = LocalDatabase.current
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val id = rememberSaveable { PlaylistEntity.generatePlaylistId() }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var picture by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { result ->
        if (result != null) {
            picture = result.toString()
            error = null
        }
    }
    val dismiss = { if (!saving) onDismiss() }
    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        OceanPage("Nueva playlist", back = dismiss) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.widthIn(max = 300.dp).fillMaxWidth()) {
                        OceanPlaylistCover(title.trim().ifBlank { "Nueva playlist" }, picture)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(enabled = !saving, onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("Elegir foto") }
                        if (picture != null) TextButton(enabled = !saving, onClick = {
                            picture = null
                            error = null
                        }) { Text("Usar portada Oceans") }
                    }
                    OutlinedTextField(title, { title = it.take(80) }, Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                        enabled = !saving, label = { Text("Nombre") }, singleLine = true)
                    OutlinedTextField(description, { description = it.take(240) }, Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                        enabled = !saving, label = { Text("Descripción (opcional)") }, minLines = 2, maxLines = 3)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Button(
                        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                        enabled = title.isNotBlank() && !saving,
                        onClick = {
                            saving = true
                            error = null
                            val name = title.trim()
                            val detail = description.trim().takeIf { it.isNotEmpty() }
                            val photo = picture
                            scope.launch {
                                try {
                                    val cover = photo?.let { PlaylistCoverStore.savePicked(context, id, Uri.parse(it)) }
                                    if (photo != null && cover == null) {
                                        error = "No se pudo abrir la foto. Prueba otra o usa la portada Oceans."
                                    } else {
                                        database.withTransaction {
                                            insert(PlaylistEntity(id = id, name = name, description = detail,
                                                thumbnailUrl = cover, isLocal = true, bookmarkedAt = LocalDateTime.now()))
                                        }
                                        onCreated(id)
                                    }
                                } catch (exception: CancellationException) {
                                    throw exception
                                } catch (_: Exception) {
                                    error = "No se pudo guardar la playlist. Inténtalo de nuevo."
                                } finally {
                                    saving = false
                                }
                            }
                        },
                    ) { Text(if (saving) "Guardando…" else "Crear playlist") }
                }
            }
        }
    }
}

@Composable
private fun OceanSong(song: Song, player: PlayerConnection?, nav: NavController, onClick: () -> Unit) {
    val menu = LocalMenuState.current
    val toggleLike = oceanLikeAction(song.song.id, song.song.liked)
    OceanRow(song.song.title, song.artists.joinToString { it.name }, song.song.thumbnailUrl, true, onClick) {
        if (player != null) OceanTrackActions(
            onNext = { player.playNext(song.toMediaItem()) },
            onQueue = { player.addToQueue(song.toMediaItem()) },
            liked = song.song.liked,
            onLike = toggleLike,
            onMore = { menu.show { SongMenu(song, navController = nav, onDismiss = menu::dismiss) } },
        )
    }
}

@Composable
internal fun OceanPlaylistCover(title: String, artwork: String?) {
    val colors = listOf(Color(0xFF285690), Color(0xFF226978), Color(0xFF574384), Color(0xFF236350))
    val accent = colors[(title.hashCode() and Int.MAX_VALUE) % colors.size]
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))
        .background(Brush.linearGradient(listOf(accent, OceanNavy))), contentAlignment = Alignment.BottomStart) {
        if (!artwork.isNullOrBlank()) {
            OceanCover(artwork, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, OceanNavy))))
        } else {
            OceanWave(Modifier.fillMaxWidth().align(Alignment.Center).height(70.dp), amplitude = .23f)
        }
        Text(title, Modifier.padding(14.dp), style = MaterialTheme.typography.titleMedium, color = Color.White,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
