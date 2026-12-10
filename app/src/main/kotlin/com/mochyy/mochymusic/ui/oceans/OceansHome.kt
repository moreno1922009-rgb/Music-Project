package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.account.OceansAccountViewModel
import com.mochyy.mochymusic.constants.ArtistSortType
import com.mochyy.mochymusic.constants.HideExplicitKey
import com.mochyy.mochymusic.constants.HideVideoSongsKey
import com.mochyy.mochymusic.constants.HideYoutubeShortsKey
import com.mochyy.mochymusic.constants.DisableAiFilterKey
import com.mochyy.mochymusic.constants.OfflineModeKey
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.playback.queues.ListQueue
import com.mochyy.mochymusic.playback.queues.YouTubeQueue
import com.mochyy.mochymusic.utils.dataStore
import com.mochyy.mochymusic.utils.ArtistVideos
import com.mochyy.mochymusic.viewmodels.HomeViewModel
import com.music.innertube.YouTube
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.music.innertube.models.*
import com.music.innertube.pages.ChartsPage
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal data class TasteFeed(
    val songs: List<SongItem> = emptyList(),
    val genres: List<SongItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val followed: List<AlbumItem> = emptyList(),
    val videos: List<SongItem> = emptyList(),
    val popular: List<YTItem> = emptyList(),
    val popularAlbums: List<AlbumItem> = emptyList(),
    val newVideos: List<SongItem> = emptyList(),
)

internal class OceansTasteFeedState : androidx.lifecycle.ViewModel() {
    var feed by mutableStateOf(TasteFeed())
    var requestKey: List<Any?>? = null
    var loadedAt = 0L
    var owner: String? = null
    var initialized = false
}

@Composable
internal fun OceansHome(nav: NavController, account: OceansAccountViewModel, model: HomeViewModel, tasteState: OceansTasteFeedState) {
    val store = LocalContext.current.applicationContext.dataStore
    val prefs by store.data.collectAsState(initial = null)
    val taste = remember(prefs, account.userId) { prefs?.let { readOceansTaste(it, account.userId) } ?: OceansTaste() }
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val top by remember(db) { db.mostPlayedArtists(System.currentTimeMillis() - 30L * 86400000L, limit = 8) }.collectAsState(initial = emptyList())
    val followed by remember(db) { db.artistsBookmarked(ArtistSortType.CREATE_DATE, true) }.collectAsState(initial = emptyList())
    val recent by remember(db) { db.recentlyPlayedSongs(12) }.collectAsState(initial = emptyList())
    val categories by model.homeCategories.collectAsState()
    val discovery by model.dailyDiscover.collectAsState()
    val explore by model.explorePage.collectAsState()
    val videoRow by model.musicVideoRow.collectAsState()
    val hideExplicit = prefs?.get(HideExplicitKey) ?: false
    val hideVideo = prefs?.get(HideVideoSongsKey) ?: false
    val hideShorts = prefs?.get(HideYoutubeShortsKey) ?: true
    val hideAi = !(prefs?.get(DisableAiFilterKey) ?: false)
    val offline = prefs?.get(OfflineModeKey) ?: false
    val favoriteIds = remember(followed) { followed.filter { it.artist.isYouTubeArtist }.map { it.id }.distinct().sorted().take(12) }
    var refresh by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val feed = if (tasteState.owner == account.userId) tasteState.feed else TasteFeed()
    val requestKey = listOf(account.userId, taste.artists.map { it.id }.sorted(), taste.genres.sorted(), favoriteIds)
    LaunchedEffect(requestKey, refresh, offline) {
        if (!tasteState.initialized || tasteState.owner != account.userId) {
            tasteState.feed = TasteFeed()
            tasteState.owner = account.userId
            tasteState.initialized = true
            tasteState.requestKey = null
        }
        if (!taste.complete || offline) return@LaunchedEffect
        if (refresh == 0 && tasteState.requestKey == requestKey &&
            android.os.SystemClock.elapsedRealtime() - tasteState.loadedAt < 15 * 60_000L) return@LaunchedEffect
        loading = true
        failed = false
        try {
            val gate = Semaphore(4)
            val data = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val ids = (favoriteIds + taste.artists.map { it.id }).distinct().take(12)
                val pages = ids.map { id -> async { id to gate.withPermit { YouTube.artist(id).getOrNull() } } }.awaitAll().toMap()
                val genreSongs = taste.genres.take(4).map { g -> async { gate.withPermit {
                    YouTube.search("$g música", FILTER_SONG).getOrNull()?.items.orEmpty().filterIsInstance<SongItem>().take(5)
                } } }.awaitAll().flatten()
                val charts = gate.withPermit { YouTube.getChartsPage().getOrNull() }
                val chartItems = charts?.sections.orEmpty().filter { it.chartType in setOf(ChartsPage.ChartType.TOP, ChartsPage.ChartType.TRENDING) }.flatMap { it.items }
                val artistPages = (favoriteIds + taste.artists.map { it.id }).distinct().mapNotNull { pages[it] }
                val songs = artistPages.flatMap { page -> page.sections.flatMap { it.items }.filterIsInstance<SongItem>().filterNot { it.isVideoSong }.take(5) }
                val albums = artistPages.flatMap { page -> page.sections.flatMap { it.items }.filterIsInstance<AlbumItem>().take(5) }
                val followedAlbums = favoriteIds.mapNotNull { pages[it] }.flatMap { page -> page.sections.flatMap { it.items }.filterIsInstance<AlbumItem>().take(5) }
                TasteFeed(songs.distinctBy { it.id }, genreSongs.distinctBy { it.id }, albums.distinctBy { it.id }, followedAlbums.distinctBy { it.id },
                    artistPages.flatMap { ArtistVideos.shelves(it.sections).musicVideos }.distinctBy { it.id },
                    chartItems.distinctBy { it.id }, chartItems.filterIsInstance<AlbumItem>().distinctBy { it.id },
                    charts?.sections.orEmpty().filter { it.chartType == ChartsPage.ChartType.NEW_RELEASES }.flatMap { it.items }.filterIsInstance<SongItem>().filter { it.isVideoSong }.distinctBy { it.id })
            }
            failed = data.songs.isEmpty() && data.genres.isEmpty()
            if (!failed || tasteState.feed == TasteFeed()) tasteState.feed = data
            if (!failed) {
                tasteState.requestKey = requestKey
                tasteState.loadedAt = android.os.SystemClock.elapsedRealtime()
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failed = true }
        finally { loading = false }
    }
    fun clean(items: List<YTItem>) = items.filterExplicit(hideExplicit).filterVideoSongs(hideVideo).filterYoutubeShorts(hideShorts).filterAiGenerated(hideAi).distinctBy { it.id }
    fun open(item: YTItem) {
        when (item) {
            is ArtistItem -> nav.navigate("artist/${item.id}")
            is AlbumItem -> nav.navigate("album/${item.id}")
            is PlaylistItem -> nav.navigate("online_playlist/${item.id}")
            is SongItem -> player?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
        }
    }
    val preferred = (top.map { Triple(it.id, it.title, it.thumbnailUrl) } + taste.artists.map { Triple(it.id, it.title, it.thumbnail) }).distinctBy { it.first }.take(8)
    val recommendations = clean(feed.songs + discovery.orEmpty().map { it.recommendation } + categories.orEmpty().flatMap { it.items }).filterIsInstance<SongItem>()
    val homeState = rememberLazyListState()
    val trendingVideos = clean(feed.popular + videoRow.orEmpty().map { it.item }).filterIsInstance<SongItem>().filter { it.isVideoSong }.take(16)
    val newVideos = clean(feed.newVideos).filterIsInstance<SongItem>().filter { it.isVideoSong }.take(16)
    val otherIds = (trendingVideos + newVideos).map { it.id }.toSet()
    val personalVideos = clean(feed.videos).filterIsInstance<SongItem>().filter { it.isVideoSong && it.id !in otherIds }.take(16)
    val activeVideoShelf by remember { derivedStateOf {
        val layout = homeState.layoutInfo
        layout.visibleItemsInfo.filter { it.key in setOf("video_trending", "video_new", "video_personal") && it.size > 0 }
            .maxByOrNull { minOf(it.offset + it.size, layout.viewportEndOffset) - maxOf(it.offset, layout.viewportStartOffset) }
            ?.takeIf { (minOf(it.offset + it.size, layout.viewportEndOffset) - maxOf(it.offset, layout.viewportStartOffset)) * 2 > it.size }?.key
    } }
    OceanPage("", state = homeState, heading = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(account.displayName?.let { "Hola, $it" } ?: "Tu música", style = MaterialTheme.typography.headlineSmall)
            }
            TextButton(onClick = { refresh++; model.refresh(); /* preferences sync separately */ }, enabled = !loading && !offline) { Text("↻", style = MaterialTheme.typography.titleLarge) }
            OceansAvatar(account) { nav.navigate(OceansProfileRoute) }
        }
    }) {
        if (!taste.complete) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        } else {
            item {
                preferred.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (id, name, cover) ->
                            Surface(onClick = { nav.navigate("artist/$id") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = OceanPanel) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(7.dp)) {
                                    OceanCover(cover, Modifier.size(48.dp).clip(CircleShape))
                                    Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (failed && feed == TasteFeed() && !offline) item { TextButton(onClick = { refresh++ }) { Text("Reintentar sugerencias") } }
            if (recommendations.isNotEmpty()) item { OceanHomeShelf("Sugerencias para ti", recommendations.take(24), ::open) }
            if (!offline && trendingVideos.isNotEmpty()) item(key = "video_trending") {
                OceansVideoShelf("Videos musicales en tendencia", trendingVideos, activeVideoShelf == "video_trending", nav)
            }
            if (feed.genres.isNotEmpty()) item { OceanHomeShelf("De tus géneros favoritos", clean(feed.genres), ::open) }
            if (recent.isNotEmpty()) item {
                OceanSection("Sigue escuchando")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.id }) { song ->
                        OceanHomeCard(song.title, song.thumbnailUrl, false) { player?.playQueue(ListQueue("Historial", recent.map { it.toMediaItem() }, recent.indexOf(song))) }
                    }
                }
            }
            if (feed.albums.isNotEmpty()) item { OceanHomeShelf("Álbumes y sencillos para ti", clean(feed.albums), ::open) }
            item {
                OceanSection("De los artistas que sigues")
                if (favoriteIds.isEmpty()) OceanRow("Encuentra artistas para seguir", onClick = { nav.navigate("search") })
                else if (feed.followed.isNotEmpty()) OceanHomeShelf(null, clean(feed.followed), ::open)
                else if (!loading) Text("No hay álbumes disponibles por ahora.", style = MaterialTheme.typography.bodySmall)
            }
            val popularArtists = clean(feed.popular.filterIsInstance<ArtistItem>())
            if (popularArtists.isNotEmpty()) item { OceanHomeShelf("Artistas populares", popularArtists, ::open) }
            val popularMusic = clean(feed.popular.filterIsInstance<SongItem>())
            if (popularMusic.isNotEmpty()) item { OceanHomeShelf("Canciones populares", popularMusic, ::open) }
            if (feed.popularAlbums.isNotEmpty()) item { OceanHomeShelf("Álbumes populares", clean(feed.popularAlbums), ::open) }
            val releases = clean(explore?.newReleaseAlbums.orEmpty())
            if (releases.isNotEmpty()) item { OceanHomeShelf("Nuevos lanzamientos", releases, ::open) }
            if (!offline && newVideos.isNotEmpty()) item(key = "video_new") {
                OceansVideoShelf("Lo último: videos musicales", newVideos, activeVideoShelf == "video_new", nav)
            }
            if (!offline && personalVideos.isNotEmpty()) item(key = "video_personal") {
                OceansVideoShelf("Videos para ti", personalVideos, activeVideoShelf == "video_personal", nav)
            }
        }
    }
}

@Composable
private fun OceanHomeShelf(title: String?, entries: List<YTItem>, open: (YTItem) -> Unit) {
    if (entries.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) OceanSection(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(entries.take(24), key = { it.id }) { entry ->
                OceanHomeCard(entry.title, entry.thumbnail, entry is ArtistItem) { open(entry) }
            }
        }
    }
}
@Composable
private fun OceanHomeCard(title: String, thumbnail: String?, circle: Boolean, open: () -> Unit) {
    Column(Modifier.width(132.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = open), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OceanCover(thumbnail, Modifier.size(132.dp).clip(if (circle) CircleShape else RoundedCornerShape(12.dp)))
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
