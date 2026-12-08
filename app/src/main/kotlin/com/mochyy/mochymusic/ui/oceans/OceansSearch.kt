package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.ui.component.LocalMenuState
import com.mochyy.mochymusic.ui.menu.YouTubeSongMenu
import com.mochyy.mochymusic.ui.screens.search.searchRoute
import com.mochyy.mochymusic.viewmodels.OnlineSearchViewModel
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ALBUM
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ARTIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_COMMUNITY_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_VIDEO
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem

private val SearchFilters = listOf(
    "Todo" to null, "Canciones" to FILTER_SONG, "Artistas" to FILTER_ARTIST,
    "Álbumes" to FILTER_ALBUM, "Listas" to FILTER_COMMUNITY_PLAYLIST, "Videos" to FILTER_VIDEO,
)

@Composable
internal fun OceansSearch(nav: NavController) {
    var input by rememberSaveable { mutableStateOf("") }
    OceanPage("Buscar", "Canciones, artistas y álbumes") {
        item { OceanSearchField(input, { input = it }) { nav.navigate(searchRoute(it)) } }
        item {
            OceanRow("Pulso azul", "Demo de Oceans con letra sincronizada")
            OceansDemo(Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
internal fun OceansSearchResults(nav: NavController, model: OnlineSearchViewModel = hiltViewModel()) {
    var input by rememberSaveable(model.query) { mutableStateOf(model.query) }
    val filter by model.filter.collectAsState()
    val page = filter?.let { model.viewStateMap[it.value] }
    val summary = model.summaryPage
    val failed = model.failures[filter?.value.orEmpty()] == true
    val results = if (filter == null) summary?.summaries?.flatMap { it.items }?.distinctBy { it.id } else page?.items
    val player = LocalPlayerConnection.current
    val menu = LocalMenuState.current
    OceanPage("Buscar", back = { nav.navigateUp() }) {
        item {
            OceanSearchField(input, { input = it }) { query ->
                if (query != model.query) nav.navigate(searchRoute(query)) {
                    popUpTo(searchRoute(model.query)) { inclusive = true }
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SearchFilters) { (label, candidate) ->
                    FilterChip(filter == candidate, { model.filter.value = candidate }, label = { Text(label) })
                }
            }
        }
        when {
            failed -> item {
                OceanRow("No se pudo buscar", "Comprueba tu conexión a Internet.")
                TextButton(onClick = model::retry) { Text("Reintentar") }
            }
            results == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            results.isEmpty() -> item { OceanRow("Sin resultados", "Prueba con otra canción, artista o álbum.") }
            else -> items(results, key = { it.id }) { entry ->
                val subtitle = when (entry) {
                    is SongItem -> entry.artists.joinToString { it.name }
                    is AlbumItem -> listOfNotNull("Álbum", entry.artists?.joinToString { it.name }).joinToString(" · ")
                    is PlaylistItem -> "Lista"
                    is ArtistItem -> "Artista"
                }
                OceanRow(entry.title, subtitle, entry.thumbnail, true, onClick = {
                    when (entry) {
                        is SongItem -> player?.playQueue(YouTubeQueue.radio(entry.toMediaMetadata()))
                        is AlbumItem -> nav.navigate("album/${entry.id}")
                        is ArtistItem -> nav.navigate("artist/${entry.id}")
                        is PlaylistItem -> nav.navigate("online_playlist/${entry.id}")
                    }
                }) {
                    if (entry is SongItem && player != null) OceanTrackActions(
                        onNext = { player.playNext(entry.toMediaItem()) },
                        onQueue = { player.addToQueue(entry.toMediaItem()) },
                        onMore = { menu.show { YouTubeSongMenu(entry, nav, menu::dismiss) } },
                    )
                }
            }
        }
        if (page?.continuation != null) item { TextButton(onClick = model::loadMore) { Text("Cargar más") } }
    }
}

@Composable
private fun OceanSearchField(input: String, onInput: (String) -> Unit, onSearch: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val submit: () -> Unit = {
        val query = input.trim()
        if (query.isNotEmpty()) {
            focus.clearFocus()
            onSearch(query)
        }
    }
    OutlinedTextField(
        value = input, onValueChange = { onInput(it.take(150)) }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, label = { Text("Busca música") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
        trailingIcon = { TextButton(onClick = submit, enabled = input.isNotBlank()) { Text("Buscar") } },
    )
}
