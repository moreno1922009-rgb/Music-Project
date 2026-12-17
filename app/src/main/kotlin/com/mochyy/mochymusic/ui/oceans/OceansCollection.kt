package com.mochyy.mochymusic.ui.oceans

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import com.mochyy.mochymusic.ui.screens.audiolab.rememberLabSpectrum
import com.mochyy.mochymusic.ui.screens.audiolab.rememberLabTime
import com.mochyy.mochymusic.ui.screens.audiolab.rememberOnScreen
import com.mochyy.mochymusic.ui.screens.audiolab.rememberPicturesHeld
import com.mochyy.mochymusic.ui.screens.audiolab.trackOnScreen
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.mochyy.mochymusic.utils.rememberPreference
import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mochyy.mochymusic.R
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.ui.component.navigateToTab
import com.mochyy.mochymusic.ui.screens.Screens
import com.mochyy.mochymusic.ui.screens.settings.importsync.ImportSyncRoute

private val OceansLibraryCoversKey = booleanPreferencesKey("oceans_library_covers")

@Composable
internal fun OceansLibrary(nav: NavController) {
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val saved by remember(db) { db.likedSongsByCreateDateAsc() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val lists by remember(db) { db.playlistsByCreateDateAsc() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val downloads by remember(db) { db.downloadedSongsByCreateDateAsc() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val currentId = player?.uiState?.trackInfo?.collectAsStateWithLifecycle()?.value?.mediaId
    val playing = player?.uiState?.transportState?.collectAsStateWithLifecycle()?.value?.isPlaying == true
    val playlistId by (player?.activePlaylistId ?: remember { kotlinx.coroutines.flow.MutableStateFlow<String?>(null) })
        .collectAsStateWithLifecycle()
    val (showCovers, setShowCovers) = rememberPreference(OceansLibraryCoversKey, true)
    var selectedPlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableStateOf("Favoritos") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var newPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf("") }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    var browse by remember { mutableStateOf(false) }
    val libraryFilter = filter.trim()
    val showLists = tab == "Playlists"
    val source = when (tab) {
        "Descargas" -> downloads
        "Favoritos" -> saved
        else -> emptyList()
    }
    val tracks = remember(source, libraryFilter, alphabetical) {
        val matches = if (libraryFilter.isEmpty()) source else source.filter { song ->
            song.title.contains(libraryFilter, ignoreCase = true) ||
                song.artists.any { it.name.contains(libraryFilter, ignoreCase = true) }
        }
        if (alphabetical) matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        else matches.asReversed()
    }
    val ordered = remember(lists, showLists, libraryFilter, alphabetical) {
        val matches = if (!showLists) emptyList() else lists.filter { it.title.contains(libraryFilter, ignoreCase = true) }
        if (alphabetical) matches.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        else matches.asReversed()
    }
    val millis = oceansNavigationMillis()
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = rememberCoroutineScope()
    fun select(label: String) {
        if (tab != label) {
            filter = ""
            tab = label
            scope.launch { state.scrollToItem(0) }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = showLists && showCovers && maxWidth >= 650.dp && ordered.isNotEmpty()
        val leftWidth = if (split) maxWidth * .48f else maxWidth
        val columns = ((leftWidth.value - 28) / 164).toInt().coerceIn(2, 6)
        val rows = remember(ordered, columns) { ordered.chunked(columns) }
        val previewId = selectedPlaylist?.takeIf { id -> ordered.any { it.id == id } } ?: ordered.firstOrNull()?.id
        fun open(id: String) {
            if (split) selectedPlaylist = id else nav.navigate("oceans_playlist/$id")
        }
        Row(Modifier.fillMaxSize()) {
            OceanPage("Biblioteca", state = state, modifier = Modifier.width(leftWidth), heading = {
                OceanHeading("Biblioteca") {
                    FilledTonalIconButton(onClick = { select("Playlists"); creating = true }) {
                        Icon(painterResource(R.drawable.add), "Nueva playlist")
                    }
                    Box {
                        DockButton(R.drawable.more_horiz, "Explorar o importar música", { browse = true })
                        DropdownMenu(browse, { browse = false }, containerColor = OceanPanel) {
                            listOf(
                                Triple("Canciones", R.drawable.music_note, "library/songs"),
                                Triple("Álbumes", R.drawable.album, "library/albums"),
                                Triple("Artistas", R.drawable.artist, "library/artists"),
                                Triple("Importar", R.drawable.sync, ImportSyncRoute),
                            ).forEach { (label, icon, route) ->
                                DropdownMenuItem(text = { Text(label) },
                                    leadingIcon = { Icon(painterResource(icon), null) },
                                    onClick = { browse = false; nav.navigate(route) })
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryTab("Favoritos", saved.size, R.drawable.favorite, tab, millis, ::select)
                    LibraryTab("Playlists", lists.size, R.drawable.queue_music, tab, millis, ::select)
                    LibraryTab("Descargas", downloads.size, R.drawable.download, tab, millis, ::select)
                }
            }) {
                item(key = "library_search") {
                    TextField(
                        value = filter, onValueChange = { filter = it.take(120) },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                        leadingIcon = { Icon(painterResource(R.drawable.search_outline), null) },
                        placeholder = { Text("Buscar en ${tab.lowercase()}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true, colors = oceanFieldColors(),
                        trailingIcon = {
                            if (filter.isNotEmpty()) DockButton(R.drawable.close, "Limpiar búsqueda", { filter = "" })
                        },
                    )
                }
                item(key = "library_actions") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { alphabetical = !alphabetical }, contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.widthIn(max = 150.dp)) {
                            Icon(painterResource(if (alphabetical) R.drawable.arrow_upward else R.drawable.history), null, Modifier.size(18.dp))
                            Text(if (alphabetical) "Alfabético" else "Recientes", Modifier.padding(start = 6.dp),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.weight(1f))
                        if (showLists) {
                            FilterChip(selected = showCovers, onClick = { setShowCovers(true) }, label = { Text("Portadas") })
                            Spacer(Modifier.width(5.dp))
                            FilterChip(selected = !showCovers, onClick = { setShowCovers(false) }, label = { Text("Lista") })
                        }
                        if (!showLists && tracks.isNotEmpty() && player != null) {
                            DockButton(R.drawable.shuffle, "Reproducir en aleatorio", {
                                player.playQueue(ListQueue(tab, tracks.shuffled().map { it.toMediaItem() }, 0))
                            })
                            FilledIconButton(onClick = { player.playQueue(ListQueue(tab, tracks.map { it.toMediaItem() }, 0)) }) {
                                Icon(painterResource(R.drawable.play), "Reproducir selección", Modifier.size(19.dp))
                            }
                        }
                    }
                }
                if (showLists) {
                    if (lists.isEmpty()) item {
                        LibraryEmpty(R.drawable.queue_music, "Tu primera playlist", "Elige una portada y reúne tus canciones.",
                            "Nueva playlist") { creating = true }
                    } else if (ordered.isEmpty()) item { OceanRow("Ninguna playlist coincide") }
                    if (!showCovers) itemsIndexed(ordered, key = { _, list -> "list-" + list.id }) { _, list ->
                        OceanRow(list.title, "${list.songCount} canciones", list.thumbnailUrl, showArtwork = true,
                            onClick = { open(list.id) })
                    }
                    if (showCovers) itemsIndexed(rows, key = { _, row -> "lists-" + row.first().id }) { _, row ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEachIndexed { column, list ->
                                val active = playlistId == list.id
                                val shape = RoundedCornerShape(16.dp)
                                Column(Modifier.weight(1f).coverEntry(column).clip(shape).clickable { open(list.id) }) {
                                    Box(Modifier.clip(shape)) {
                                        if (list.id == newPlaylistId && millis > 0) NewlyCreatedCover(list.title, list.thumbnailUrl)
                                        else OceanPlaylistCover(list.title, list.thumbnailUrl, showTitle = false)
                                        if (active || split && list.id == previewId) {
                                            if (active && playing && millis > 0) {
                                                ActivePlaylistOutline(Modifier.matchParentSize())
                                            } else Box(Modifier.matchParentSize().border(if (active) 3.dp else 2.dp, OceanCyan, shape))
                                        }
                                    }
                                    Text(list.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(top = 8.dp))
                                    Text(if (list.songCount == 1) "1 canción" else "${list.songCount} canciones",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                } else {
                    if (tracks.isEmpty()) item {
                        when {
                            libraryFilter.isNotEmpty() -> OceanRow("Ninguna canción coincide")
                            tab == "Descargas" -> LibraryEmpty(R.drawable.download, "Música sin conexión",
                                "Descarga canciones para escucharlas aquí.", "Buscar música") { nav.navigateToTab(Screens.Search.route) }
                            else -> LibraryEmpty(R.drawable.favorite_border, "Guarda lo que te gusta",
                                "Toca el corazón en el reproductor para añadir canciones.", "Buscar música") { nav.navigateToTab(Screens.Search.route) }
                        }
                    }
                    itemsIndexed(tracks, key = { _, song -> "track-" + song.id }) { index, song ->
                        OceanSong(song, player, nav, currentId == song.id) {
                            player?.playQueue(ListQueue(tab, tracks.map { it.toMediaItem() }, index))
                        }
                    }
                }
            }
            if (split && previewId != null) {
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                key(previewId) {
                    OceansPlaylist(nav, previewId, modifier = Modifier.weight(1f), embedded = true)
                }
            }
        }
    }
    if (creating) OceansPlaylistEditor(
        onDismiss = { creating = false },
        onCreated = { id ->
            filter = ""
            newPlaylistId = id
            creating = false
        },
    )
}

@Composable
private fun ActivePlaylistOutline(modifier: Modifier) {
    val onScreen = rememberOnScreen()
    val time = rememberLabTime(rememberPicturesHeld(onScreen))
    val spectrum = rememberLabSpectrum(8)
    val accent = OceanCyan
    Canvas(modifier.trackOnScreen(onScreen)) {
        time.value
        spectrum.update()
        val power = spectrum.values.take(4).average().toFloat()
        val stroke = (2f + power * 2f).dp.toPx()
        val half = stroke / 2
        drawRoundRect(
            accent.copy(alpha = .6f + power * .4f),
            topLeft = Offset(half, half),
            size = Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f)),
            cornerRadius = CornerRadius(15.dp.toPx()),
            style = Stroke(stroke),
        )
    }
}

@Composable
private fun RowScope.LibraryTab(
    title: String, count: Int, icon: Int, selection: String, millis: Int, select: (String) -> Unit,
) {
    val active = selection == title
    val fill by animateColorAsState(if (active) OceanCyan else OceanPanel, tween(millis), label = "library-tab")
    val ink by animateColorAsState(if (active) OceanNavy else MaterialTheme.colorScheme.onSurface,
        tween(millis), label = "library-ink")
    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(fill)
        .selectable(active, role = Role.Tab, onClick = { select(title) }).padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(icon), null, tint = ink, modifier = Modifier.size(22.dp))
        Text(title, Modifier.padding(top = 6.dp), color = ink, style = MaterialTheme.typography.labelLarge,
            overflow = TextOverflow.Ellipsis, maxLines = 1, fontWeight = FontWeight.SemiBold)
        Text(count.toString(), color = ink, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun LibraryEmpty(icon: Int, title: String, hint: String, action: String, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(painterResource(icon), null, Modifier.size(36.dp), tint = OceanCyan)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        FilledTonalButton(onClick = open) { Text(action) }
    }
}

@Composable
private fun NewlyCreatedCover(title: String, artwork: String?) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(visible, enter = fadeIn() + expandVertically()) {
        OceanPlaylistCover(title, artwork, showTitle = false)
    }
}

@Composable
internal fun OceansPlaylistEditor(onDismiss: () -> Unit, onCreated: (String) -> Unit, original: PlaylistEntity? = null) {
    val database = LocalDatabase.current
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val id = rememberSaveable { original?.id ?: PlaylistEntity.generatePlaylistId() }
    var title by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(original?.description.orEmpty()) }
    var picture by rememberSaveable { mutableStateOf(original?.thumbnailUrl) }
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
        OceanPage(if (original == null) "Nueva playlist" else "Editar playlist", back = dismiss) {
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
                                    val cover = if (photo == original?.thumbnailUrl) photo else photo?.let { PlaylistCoverStore.savePicked(context, id, Uri.parse(it)) }
                                    if (photo != null && cover == null) {
                                        error = "No se pudo abrir la foto. Prueba otra o usa la portada Oceans."
                                    } else {
                                        database.withTransaction {
                                            if (original == null) {
                                                insert(PlaylistEntity(id = id, name = name, description = detail,
                                                    thumbnailUrl = cover, isLocal = true, bookmarkedAt = LocalDateTime.now()))
                                            } else {
                                                val current = checkNotNull(playlistEntityBlocking(id))
                                                check(current.isEditable && current.browseId == null)
                                                update(current.copy(name = name, description = detail, thumbnailUrl = cover,
                                                    lastUpdateTime = LocalDateTime.now()))
                                            }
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
                    ) { Text(if (saving) "Guardando…" else if (original == null) "Crear playlist" else "Guardar cambios") }
                }
            }
        }
    }
}

@Composable
private fun OceanSong(song: Song, player: PlayerConnection?, nav: NavController, active: Boolean, onClick: () -> Unit) {
    val menu = LocalMenuState.current
    val toggleLike = oceanLikeAction(song.song.id, song.song.liked)
    OceanRow(song.song.title, song.artists.joinToString { it.name }, song.song.thumbnailUrl, true, onClick) {
        if (active) Icon(painterResource(R.drawable.equalizer), "En reproducción", Modifier.size(20.dp), tint = OceanCyan)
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
internal fun OceanPlaylistCover(title: String, artwork: String?, showTitle: Boolean = true) {
    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.BottomStart) {
        if (!artwork.isNullOrBlank()) OceanCover(artwork, Modifier.matchParentSize())
        else OceanArtwork(Modifier.matchParentSize(), title.hashCode())
        if (showTitle) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, OceanDeepInk))))
            Text(title, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium, color = Color.White,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
