package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.utils.dataStore
import com.mochyy.mochymusic.constants.PauseSearchHistoryKey
import com.mochyy.mochymusic.ui.menu.AddToPlaylistDialog
import com.music.innertube.models.YTItem
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.mochyy.mochymusic.constants.OfflineModeKey
import com.mochyy.mochymusic.constants.HideExplicitKey
import com.mochyy.mochymusic.utils.rememberPreference
import com.music.innertube.YouTube
import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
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
import com.mochyy.mochymusic.ui.component.navigateToTab
import com.mochyy.mochymusic.ui.screens.Screens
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

private fun recentKey(user: String?) = stringPreferencesKey("oceans_recent_search_items_" + (user ?: "guest"))
private fun decodeRecent(value: String?): List<YTItem> =
    runCatching { tasteJson.decodeFromString<List<YTItem>>(value ?: "[]") }.getOrDefault(emptyList())
        .filter { it is SongItem || it is ArtistItem }.distinctBy { it.id }.take(30)

@Composable
private fun rememberRecentSelection(account: OceansAccountViewModel): (YTItem) -> Unit {
    val store = LocalContext.current.applicationContext.dataStore
    val scope = rememberCoroutineScope()
    val key = recentKey(account.userId)
    return { entry ->
        if (entry is SongItem || entry is ArtistItem) scope.launch {
            store.edit { prefs ->
                if (prefs[PauseSearchHistoryKey] != true) {
                    val updated = (listOf(entry) + decodeRecent(prefs[key]).filterNot { it.id == entry.id }).take(30)
                    prefs[key] = tasteJson.encodeToString<List<YTItem>>(updated)
                }
            }
        }
    }
}

@Composable
internal fun OceansSearch(nav: NavController, account: OceansAccountViewModel) {
    var input by rememberSaveable { mutableStateOf("") }
    val store = LocalContext.current.applicationContext.dataStore
    val prefs by store.data.collectAsState(initial = null)
    val key = recentKey(account.userId)
    val recent = remember(prefs?.get(key)) { decodeRecent(prefs?.get(key)) }
    val record = rememberRecentSelection(account)
    val scope = rememberCoroutineScope()
    val player = LocalPlayerConnection.current
    val db = LocalDatabase.current
    var saveSong by remember { mutableStateOf<SongItem?>(null) }
    val playingId = player?.mediaMetadata?.collectAsState()?.value?.id
    val (offline) = rememberPreference(OfflineModeKey, false)
    val (hideExplicit) = rememberPreference(HideExplicitKey, false)
    var localOnly by rememberSaveable { mutableStateOf(false) }
    val downloads by remember(db) { db.downloadedSongsByCreateDateAsc() }.collectAsState(initial = emptyList())
    var library by remember(db) { mutableStateOf<List<com.mochyy.mochymusic.db.entities.Song>>(emptyList()) }
    LaunchedEffect(db) { library = withContext(Dispatchers.IO) { db.oceansLibrarySongs() } }
    val query = input.trim()
    var online by remember { mutableStateOf<Pair<String, List<SongItem>>?>(null) }
    LaunchedEffect(query, offline, localOnly, hideExplicit) {
        online = null
        if (query.isEmpty() || offline || localOnly) return@LaunchedEffect
        delay(300)
        val response = YouTube.search(query, FILTER_SONG)
        response.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        online = query to response.getOrNull()?.items.orEmpty().filterIsInstance<SongItem>()
            .filter { !hideExplicit || !it.explicit }.take(8)
    }
    val localMatches by produceState(
        "" to emptyList<OceanSearchHit>(), query, library, downloads, recent, offline, localOnly, hideExplicit,
    ) {
        value = query to if (query.isBlank()) emptyList() else withContext(Dispatchers.Default) {
            val terms = oceanSearchWords(query)
            if (terms.isEmpty()) return@withContext emptyList()
            val savedSongs = if (offline) downloads else downloads + library
            val savedCandidates = savedSongs.filter { !hideExplicit || !it.song.explicit }.map { song ->
                OceanSearchHit(song.song.id, song.song.title, song.artists.joinToString { it.name }, song.song.thumbnailUrl, local = song)
            }
            val recentCandidates = if (localOnly || offline) emptyList() else recent.filterIsInstance<SongItem>()
                .filter { !hideExplicit || !it.explicit }.map { item ->
                    OceanSearchHit(item.id, item.title, item.artists.joinToString { it.name }, item.thumbnail, item)
                }
            val candidates = savedCandidates + recentCandidates
            candidates.distinctBy { it.id }.mapNotNull { hit ->
                val words = oceanSearchWords("${hit.title} ${hit.artist}")
                val ranks = terms.map { term ->
                    when {
                        words.any { it == term } -> 3
                        words.any { it.startsWith(term) } -> 2
                        term.length >= 3 && words.any { word ->
                            (-1..1).any { adjustment -> nearOceanWord(term, word.take(term.length + adjustment)) }
                        } -> 1
                        else -> 0
                    }
                }
                if (ranks.any { it == 0 }) null else hit to ranks.sum()
            }.sortedByDescending { it.second }.take(5).map { it.first }
        }
    }
    val suggestions = ((localMatches.second.takeIf { localMatches.first == query }.orEmpty()) +
        online?.second.orEmpty().takeIf { online?.first == query && !localOnly && !offline }.orEmpty().map { item ->
            OceanSearchHit(item.id, item.title, item.artists.joinToString { it.name }, item.thumbnail, item)
        }).distinctBy { it.id }.take(5)
    OceanPage("", heading = {
        if (!isOceansTablet()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                androidx.compose.foundation.Image(painterResource(R.drawable.oceans_launcher), null, Modifier.size(36.dp))
                Text("Oceans", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.headlineSmall)
            }
        }
        OceanSearchField(input, { input = it }) {
            if (!localOnly && !offline) {
                nav.navigate(searchRoute(it))
                input = ""
            }
        }
        FilterChip(
            selected = localOnly || offline,
            onClick = { localOnly = !localOnly },
            label = { Text(if (offline) "Sin conexión · Descargas" else "Solo mi biblioteca") },
            enabled = !offline,
        )
    }) {
        if (query.isNotEmpty()) {
            item { OceanSection("Sugerencias") }
            items(suggestions, key = { "suggestion-${it.id}" }) { hit ->
                OceanRow(hit.title, hit.artist, hit.artwork, true, onClick = {
                    hit.remote?.let { song ->
                        record(song)
                        player?.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                    }
                    hit.local?.let { song ->
                        player?.playQueue(com.mochyy.mochymusic.playback.queues.ListQueue(
                            hit.title, listOf(song.toMediaItem()), 0))
                    }
                })
            }
            if (suggestions.isEmpty() && localMatches.first == query) {
                if (!offline && !localOnly && online?.first != query) {
                    item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                } else item {
                    OceanRow("Sin coincidencias", if (offline) "Solo se muestran las canciones descargadas." else "Prueba con otra parte del nombre.")
                    if (offline) TextButton(onClick = { nav.navigateToTab(Screens.Library.route) }) { Text("Abrir biblioteca") }
                }
            }
        }
        if (query.isBlank() && recent.isNotEmpty() && !localOnly && !offline) item { OceanSection("Recientes") }
        items(recent.takeIf { query.isBlank() && !localOnly && !offline }.orEmpty(), key = { it.id }) { entry ->
            val song = entry as? SongItem
            val subtitle = if (song != null) "Canción · " + song.artists.joinToString { it.name } else "Artista"
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                record(entry)
                when (entry) {
                    is SongItem -> player?.playQueue(YouTubeQueue.radio(entry.toMediaMetadata()))
                    is ArtistItem -> nav.navigate("artist/${entry.id}")
                    else -> Unit
                }
            }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OceanCover(entry.thumbnail, Modifier.size(54.dp).clip(if (song == null) CircleShape else RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1f)) {
                    Text(entry.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (playingId == entry.id) OceanCyan else MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (song != null) IconButton(onClick = { saveSong = song }, modifier = Modifier.size(42.dp)) {
                    Icon(painterResource(R.drawable.add), "Guardar en playlist")
                }
                IconButton(onClick = { scope.launch { store.edit { p ->
                    p[key] = tasteJson.encodeToString<List<YTItem>>(decodeRecent(p[key]).filterNot { it.id == entry.id })
                } } }, modifier = Modifier.size(42.dp)) {
                    Icon(painterResource(R.drawable.close), "Eliminar de recientes", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (query.isBlank() && recent.isNotEmpty() && !localOnly && !offline) item {
            TextButton(onClick = { scope.launch { store.edit { it.remove(key) } } }) { Text("Borrar historial") }
        }
    }
    saveSong?.let { song ->
        AddToPlaylistDialog(isVisible = true, onGetSong = {
            db.withTransaction { db.insert(song.toMediaMetadata()) }
            listOf(song.id)
        }, onDismiss = { saveSong = null }, topSongId = song.id, topSongArtworkUrl = song.thumbnail)
    }
}

@Composable
internal fun OceansSearchResults(nav: NavController, account: OceansAccountViewModel, model: OnlineSearchViewModel = hiltViewModel()) {
    val record = rememberRecentSelection(account)
    var input by rememberSaveable(model.query) { mutableStateOf(model.query) }
    val filter by model.filter.collectAsState()
    val page = filter?.let { model.viewStateMap[it.value] }
    val summary = model.summaryPage
    val failed = model.failures[filter?.value.orEmpty()] == true
    val results = if (filter == null) summary?.summaries?.flatMap { it.items }?.distinctBy { it.id } else page?.items
    val player = LocalPlayerConnection.current
    val menu = LocalMenuState.current
    OceanPage("", heading = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.navigateUp() }) { Icon(painterResource(R.drawable.arrow_back), "Volver") }
            Box(Modifier.weight(1f)) { OceanSearchField(input, { input = it }) { query ->
                if (query != model.query) nav.navigate(searchRoute(query)) {
                    popUpTo(searchRoute(model.query)) { inclusive = true }
                }
            } }
        }
    }) {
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
                    is SongItem -> "Canción · " + entry.artists.joinToString { it.name }
                    is AlbumItem -> listOfNotNull("Álbum", entry.artists?.joinToString { it.name }).joinToString(" · ")
                    is PlaylistItem -> "Lista"
                    is ArtistItem -> "Artista"
                }
                OceanRow(entry.title, subtitle, entry.thumbnail, true, onClick = {
                    record(entry)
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
    TextField(
        value = input, onValueChange = { onInput(it.take(150)) }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, placeholder = { Text("¿Qué quieres escuchar?") },
        leadingIcon = { Icon(painterResource(R.drawable.search_outline), null, tint = OceanCyan) },
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = OceanPanel, unfocusedContainerColor = OceanPanel,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
        trailingIcon = {
            if (input.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onInput("") }, modifier = Modifier.size(36.dp)) { Icon(painterResource(R.drawable.close), "Limpiar") }
                TextButton(onClick = submit) { Text("Buscar") }
            }
        },
    )
}

private data class OceanSearchHit(
    val id: String, val title: String, val artist: String, val artwork: String?,
    val remote: SongItem? = null,
    val local: com.mochyy.mochymusic.db.entities.Song? = null,
)

private val oceanAccents = Regex("\\p{M}+")
private val oceanWordBreak = Regex("[^\\p{L}\\p{N}]+")

private fun oceanSearchWords(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
    .replace(oceanAccents, "").lowercase(Locale.ROOT).split(oceanWordBreak).filter { it.isNotEmpty() }

private fun nearOceanWord(a: String, b: String): Boolean {
    if (kotlin.math.abs(a.length - b.length) > 1) return false
    val i = (0 until minOf(a.length, b.length)).firstOrNull { a[it] != b[it] } ?: return true
    return when {
        a.length > b.length -> a.substring(i + 1) == b.substring(i)
        b.length > a.length -> a.substring(i) == b.substring(i + 1)
        a.substring(i + 1) == b.substring(i + 1) -> true
        i + 1 < a.length -> a[i] == b[i + 1] && a[i + 1] == b[i] &&
            a.substring(i + 2) == b.substring(i + 2)
        else -> false
    }
}
