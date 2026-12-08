package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.mochyy.mochymusic.account.OceansSupabase
import com.mochyy.mochymusic.utils.dataStore
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.LocalSyncUtils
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

private val OceansWelcomeSeenKey = booleanPreferencesKey("oceans_welcome_seen")

@Composable
internal fun OceansHome(nav: NavController, model: HomeViewModel = hiltViewModel()) {
    val preferences = LocalContext.current.applicationContext.dataStore
    LaunchedEffect(nav, preferences) {
        if (OceansSupabase.configured && preferences.data.first()[OceansWelcomeSeenKey] != true &&
            nav.currentDestination?.route == Screens.Home.route) {
            preferences.edit { it[OceansWelcomeSeenKey] = true }
            if (nav.currentDestination?.route == Screens.Home.route) {
                nav.navigate(OceansWelcomeRoute) { launchSingleTop = true }
            }
        }
    }
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val recent by remember(db) { db.recentlyPlayedSongs(12) }.collectAsState(initial = null)
    val saved by remember(db) { db.likedSongsByCreateDateAsc() }.collectAsState(initial = emptyList())
    val discovery by model.dailyDiscover.collectAsState()
    val feed by model.homePage.collectAsState()
    val loading by model.isLoading.collectAsState()
    val refreshing by model.isRefreshing.collectAsState()
    val menu = LocalMenuState.current
    val recommendations = remember(discovery, feed, recent) {
        val heard = recent.orEmpty().mapTo(mutableSetOf()) { it.song.id }
        (discovery.orEmpty().map { it.recommendation }.asSequence() +
            feed?.sections.orEmpty().asSequence().flatMap { it.items.asSequence() })
            .filterIsInstance<SongItem>().distinctBy { it.id }.filterNot { it.id in heard }.take(8).toList()
    }
    OceanPage("Inicio", if (recent.isNullOrEmpty()) "Tu música empieza aquí" else null) {
        item {
            OceanWave(Modifier.fillMaxWidth().height(78.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { nav.navigateToTab(Screens.Search.route) }) { Text("Buscar música") }
                OutlinedButton(onClick = { nav.navigateToTab(Screens.Library.route) }) { Text("Biblioteca") }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OceanSection("Para ti")
                TextButton(onClick = model::refresh, enabled = !loading && !refreshing) { Text("Actualizar") }
            }
        }
        if (recommendations.isEmpty()) item {
            if (loading || refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
            else OceanRow("Sin recomendaciones por ahora", "Actualiza el feed o busca música para empezar.")
        }
        itemsIndexed(recommendations, key = { _, song -> "discover-" + song.id }) { _, song ->
            OceanRow(song.title, song.artists.joinToString { it.name }, song.thumbnail, true,
                onClick = if (player != null) ({ player.playQueue(YouTubeQueue.radio(song.toMediaMetadata())) }) else null) {
                if (player != null) OceanTrackActions(
                    onNext = { player.playNext(song.toMediaItem()) },
                    onQueue = { player.addToQueue(song.toMediaItem()) },
                    onMore = { menu.show { YouTubeSongMenu(song, nav, menu::dismiss) } },
                )
            }
        }
        if (recent == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (recent?.isEmpty() == true) item {
            OceanRow("Aún no hay historial", "Busca una canción o escucha Pulso azul sin conexión.")
            OceansDemo(Modifier.padding(top = 8.dp))
        }
        val history = recent.orEmpty()
        if (history.isNotEmpty()) item { OceanSection("Escuchadas recientemente") }
        itemsIndexed(history, key = { _, song -> "history-" + song.song.id }) { index, song ->
            OceanSong(song, player, nav) { player?.playQueue(ListQueue("Historial", history.map { it.toMediaItem() }, index)) }
        }
        val favorites = saved.asReversed().take(8)
        if (favorites.isNotEmpty()) item { OceanSection("Tus favoritos") }
        itemsIndexed(favorites, key = { _, song -> "saved-" + song.song.id }) { index, song ->
            OceanSong(song, player, nav) { player?.playQueue(ListQueue("Favoritos", favorites.map { it.toMediaItem() }, index)) }
        }
    }
}

@Composable
internal fun OceansLibrary(nav: NavController) {
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val saved by remember(db) { db.likedSongsByCreateDateAsc() }.collectAsState(initial = emptyList())
    val lists by remember(db) { db.playlistsByCreateDateAsc() }.collectAsState(initial = emptyList())
    var playlists by rememberSaveable { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    OceanPage("Biblioteca") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !playlists, onClick = { playlists = false }, label = { Text("Favoritos") })
                FilterChip(selected = playlists, onClick = { playlists = true }, label = { Text("Listas") })
                TextButton(onClick = { nav.navigate(ImportSyncRoute) }) { Text("Importar") }
            }
        }
        if (playlists) {
            item { OutlinedButton(onClick = { name = ""; creating = true }) { Text("Nueva lista") } }
            if (lists.isEmpty()) item { OceanRow("Todavía no hay listas", "Crea una lista o importa tu música.") }
            itemsIndexed(lists.asReversed(), key = { _, list -> list.id }) { _, list ->
                OceanRow(list.title, "${list.songCount} pistas", list.thumbnailUrl, true,
                    onClick = { nav.navigate("oceans_playlist/${list.id}") })
            }
        } else {
            if (saved.isEmpty()) item { OceanRow("Aún no hay favoritos", "Marca una canción con el corazón del reproductor.") }
            val tracks = saved.asReversed()
            itemsIndexed(tracks, key = { _, song -> song.song.id }) { index, song ->
                OceanSong(song, player, nav) { player?.playQueue(ListQueue("Favoritos", tracks.map { it.toMediaItem() }, index)) }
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
    if (creating) AlertDialog(
        onDismissRequest = { creating = false },
        title = { Text("Nueva lista") },
        text = { OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nombre") }, singleLine = true) },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                val title = name.trim()
                db.query { insert(PlaylistEntity(name = title, isLocal = true)) }
                creating = false
            }) { Text("Crear") }
        },
        dismissButton = { TextButton(onClick = { creating = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun OceanSong(song: Song, player: PlayerConnection?, nav: NavController, onClick: () -> Unit) {
    val sync = LocalSyncUtils.current
    val menu = LocalMenuState.current
    OceanRow(song.song.title, song.artists.joinToString { it.name }, song.song.thumbnailUrl, true, onClick) {
        if (player != null) OceanTrackActions(
            onNext = { player.playNext(song.toMediaItem()) },
            onQueue = { player.addToQueue(song.toMediaItem()) },
            liked = song.song.liked,
            onLike = { sync.likeSong(song.song) },
            onMore = { menu.show { SongMenu(song, navController = nav, onDismiss = menu::dismiss) } },
        )
    }
}
