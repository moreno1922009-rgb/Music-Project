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
    var retry by remember { mutableIntStateOf(0) }
    var searchFailed by remember { mutableStateOf(false) }
    var continuation by remember { mutableStateOf<String?>(null) }
    var moreFailed by remember { mutableStateOf(false) }
    LaunchedEffect(query, offline, localOnly, hideExplicit, retry) {
        searchFailed = false
        moreFailed = false
        continuation = null
        online = null
        if (query.isEmpty() || offline || localOnly) return@LaunchedEffect
        delay(300)
        val response = YouTube.search(query, FILTER_SONG)
        response.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        searchFailed = response.isFailure
        continuation = response.getOrNull()?.continuation
        online = query to response.getOrNull()?.items.orEmpty().filterIsInstance<SongItem>()
            .filter { !hideExplicit || !it.explicit }
    }
    // Rebuild only when the visible catalogue changes, never per keystroke.
    val index = remember(library, downloads, recent, offline, localOnly, hideExplicit) {
        mutableStateOf<OceanSearchIndex<OceanSearchHit>?>(null)
    }
    LaunchedEffect(index) {
        index.value = withContext(Dispatchers.Default) {
            val songs = if (offline) downloads else downloads + library
            val saved = songs.asSequence().filter { !hideExplicit || !it.song.explicit }.map { song ->
                OceanSearchHit(song.id, song.title, song.artists.joinToString { it.name }, song.thumbnailUrl, local = song)
            }
            val history = recent.asSequence().filterIsInstance<SongItem>()
                .filter { !localOnly && !offline && (!hideExplicit || !it.explicit) }.map { item ->
                    OceanSearchHit(item.id, item.title, item.artists.joinToString { it.name }, item.thumbnail, item)
                }
            OceanSearchIndex((saved + history).distinctBy { it.id }) { "${it.title} ${it.artist}" }
        }
    }
    val catalogue = index.value
    val localMatches by key(catalogue, query) {
        produceState<List<OceanSearchHit>?>(null) {
            if (catalogue != null && query.isNotEmpty()) {
                value = withContext(Dispatchers.Default) { catalogue.matches(query, 40) }
                if (query.length >= 4) {
                    delay(300)
                    val ids = db.oceansLyricsMatches(query).toSet()
                    val matches = (if (offline) downloads else downloads + library)
                        .filter { it.id in ids && (!hideExplicit || !it.song.explicit) }
                        .map { OceanSearchHit(it.id, it.title, it.artists.joinToString { a -> a.name }, it.thumbnailUrl, local = it) }
                    value = (value.orEmpty() + matches).distinctBy { it.id }
                }
            }
        }
    }
    val suggestions = (localMatches.orEmpty() +
        online?.second.orEmpty().takeIf { online?.first == query && !localOnly && !offline }.orEmpty().filter { !hideExplicit || !it.explicit }.map { item ->
            OceanSearchHit(item.id, item.title, item.artists.joinToString { it.name }, item.thumbnail, item)
        }).distinctBy { it.id }
    val tablet = isOceansTablet()
    fun playHit(hit: OceanSearchHit) {
        hit.remote?.let {
            record(it)
            player?.playQueue(YouTubeQueue.radio(it.toMediaMetadata()))
        }
        hit.local?.let {
            player?.playQueue(com.mochyy.mochymusic.playback.queues.ListQueue(hit.title, listOf(it.toMediaItem()), 0))
        }
    }
    OceanPage("", heading = {
        OceanHeading("Buscar")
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
            if (suggestions.isNotEmpty()) {
                val best = suggestions.first()
                val preview = if (tablet && suggestions.size > 1) suggestions.drop(1).take(3) else emptyList()
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { BestMatch(best) { playHit(best) } }
                        if (preview.isNotEmpty()) Column(Modifier.weight(1f)) {
                            preview.forEach { hit ->
                                OceanRow(hit.title, hit.artist, hit.artwork, true, onClick = { playHit(hit) })
                            }
                        }
                    }
                }
                items(suggestions.drop(1 + preview.size), key = { "suggestion-${it.id}" }) { hit ->
                    OceanRow(hit.title, hit.artist, hit.artwork, true, onClick = { playHit(hit) })
                }
            }
            if (!offline && !localOnly && searchFailed) item {
                TextButton({ retry++ }) { Text("No se pudo buscar en línea · Reintentar") }
            }
            if (!offline && !localOnly && online?.first == query) continuation?.let { token ->
                item(key = "more-$query") {
                    if (moreFailed) TextButton({ moreFailed = false }) { Text("Reintentar más resultados") }
                    else {
                        OceanLoading(2)
                        LaunchedEffect(token, query) {
                            val next = YouTube.searchContinuation(token).getOrElse {
                                if (it is CancellationException) throw it
                                moreFailed = true
                                return@LaunchedEffect
                            }
                            val before = online?.second.orEmpty()
                            val extra = next.items.filterIsInstance<SongItem>().filter { !hideExplicit || !it.explicit }
                            val combined = (before + extra).distinctBy { it.id }
                            online = query to combined
                            continuation = next.continuation?.takeIf { it != token && combined.size > before.size }
                        }
                    }
                }
            }
            if (suggestions.isEmpty() && !searchFailed && continuation == null) {
                if (localMatches == null || (!offline && !localOnly && online?.first != query)) {
                    item { OceanLoading() }
                } else item {
                    OceanRow("Sin coincidencias", if (offline) "Solo se muestran las canciones descargadas." else "Prueba con otra parte del nombre.")
                    if (offline) TextButton(onClick = { nav.navigateToTab(Screens.Library.route) }) { Text("Abrir biblioteca") }
                }
            }
        }
        if (query.isBlank() && !localOnly && !offline) item(key = "recognition") {
            IdentifySong { input = it }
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
                if (song != null) IconButton(onClick = { saveSong = song }, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.add), "Guardar en playlist")
                }
                IconButton(onClick = { scope.launch { store.edit { p ->
                    p[key] = tasteJson.encodeToString<List<YTItem>>(decodeRecent(p[key]).filterNot { it.id == entry.id })
                } } }, modifier = Modifier.size(48.dp)) {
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
            results == null -> item { OceanLoading() }
            results.isEmpty() -> item { OceanRow("Sin resultados", "Prueba con otra canción, artista o álbum.") }
            else -> {
                if (filter == null) item {
                    TextButton({ model.filter.value = FILTER_SONG }) { Text("Explorar todas las canciones") }
                }
                items(results, key = { it.id }) { entry ->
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
        }
        if (page?.continuation != null) item {
            LaunchedEffect(page.continuation, filter) { model.loadMore() }
            if (model.loadingMore) OceanLoading(2)
            else TextButton(onClick = model::loadMore) { Text("Cargar más") }
        }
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
        shape = RoundedCornerShape(18.dp),
        colors = oceanFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit() }),
        trailingIcon = {
            if (input.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onInput("") }, modifier = Modifier.size(48.dp)) { Icon(painterResource(R.drawable.close), "Limpiar") }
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

@Composable
private fun BestMatch(hit: OceanSearchHit, play: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 450.dp
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.primaryContainer).clickable(onClick = play).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            OceanCover(hit.artwork, Modifier.size(if (wide) 148.dp else 80.dp))
            Column(Modifier.weight(1f)) {
                Text("Mejor resultado", style = MaterialTheme.typography.labelMedium)
                Text(hit.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(hit.artist, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledIconButton(play) { Icon(painterResource(R.drawable.play), "Reproducir") }
        }
    }
}
