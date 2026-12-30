package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mochyy.mochymusic.R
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
import com.mochyy.mochymusic.playback.queues.RadioCatalog
import com.mochyy.mochymusic.playback.queues.stationMix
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private val videoShelfKeys = setOf("video_trending", "video_new", "video_personal")

internal data class TasteFeed(
    val songs: List<SongItem> = emptyList(),
    val genres: List<SongItem> = emptyList(),
    val relatedArtists: List<ArtistItem> = emptyList(),
    val catalog: RadioCatalog? = null,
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
    val prefs by store.data.collectAsStateWithLifecycle(initialValue = null)
    val taste = remember(prefs, account.userId) { prefs?.let { readOceansTaste(it, account.userId) } ?: OceansTaste() }
    val db = LocalDatabase.current
    val player = LocalPlayerConnection.current
    val top by remember(db) { db.mostPlayedArtists(System.currentTimeMillis() - 30L * 86400000L, limit = 8) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val followed by remember(db) { db.artistsBookmarked(ArtistSortType.CREATE_DATE, true) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val recent by remember(db) { db.recentlyPlayedSongs(12) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val categories by model.homeCategories.collectAsStateWithLifecycle()
    val discovery by model.dailyDiscover.collectAsStateWithLifecycle()
    val explore by model.explorePage.collectAsStateWithLifecycle()
    val videoRow by model.musicVideoRow.collectAsStateWithLifecycle()
    val hideExplicit = prefs?.get(HideExplicitKey) ?: false
    val hideVideo = prefs?.get(HideVideoSongsKey) ?: false
    val hideShorts = prefs?.get(HideYoutubeShortsKey) ?: true
    val hideAi = !(prefs?.get(DisableAiFilterKey) ?: false)
    val offline = prefs?.get(OfflineModeKey) ?: false
    val favoriteIds = remember(followed) { followed.filter { it.artist.isYouTubeArtist }.map { it.id }.distinct().sorted().take(12) }
    var refresh by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var handledRefresh by remember { mutableIntStateOf(0) }
    val feed = if (tasteState.owner == account.userId) tasteState.feed else TasteFeed()
    val seeds = remember(taste, favoriteIds, top) {
        (taste.artists.map { it.id } + favoriteIds).ifEmpty {
            top.filter { it.artist.isYouTubeArtist }.map { it.id }.sorted().take(4)
        }.distinct().take(12)
    }
    val requestKey = listOf(account.userId, seeds, taste.genres, favoriteIds)
    LaunchedEffect(account.userId, feed.catalog) {
        RadioCatalog.current = feed.catalog ?: RadioCatalog()
    }
    LaunchedEffect(requestKey, refresh, offline, prefs != null) {
        if (!tasteState.initialized || tasteState.owner != account.userId) {
            tasteState.feed = TasteFeed()
            tasteState.owner = account.userId
            tasteState.initialized = true
            tasteState.requestKey = null
        }
        if (prefs == null || offline) return@LaunchedEffect
        val manualRefresh = refresh != handledRefresh
        if (!manualRefresh && tasteState.requestKey == requestKey &&
            android.os.SystemClock.elapsedRealtime() - tasteState.loadedAt < 15 * 60_000L) return@LaunchedEffect
        handledRefresh = refresh
        loading = true
        failed = false
        try {
            val gate = Semaphore(4)
            val data = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                suspend fun tracks(query: String) = gate.withPermit {
                    YouTube.search(query, FILTER_SONG).getOrNull()?.items.orEmpty()
                        .filterIsInstance<SongItem>().filterNot { it.isVideoSong }.take(12)
                }
                val chartsJob = async { gate.withPermit { YouTube.getChartsPage().getOrNull() } }
                val genreJobs = taste.genres.take(4).map { genre ->
                    async { genre to tracks("$genre música") }
                }
                val pages = seeds.map { id -> async {
                    id to gate.withPermit { YouTube.artist(id).getOrNull() }
                } }.awaitAll().toMap()
                val artistPages = pages.values.filterNotNull()
                val byArtist = seeds.map { id -> async {
                    val items = pages[id]?.sections.orEmpty().flatMap { it.items }
                        .filterIsInstance<SongItem>().filterNot { it.isVideoSong }.take(10)
                    val artist = taste.artists.firstOrNull { it.id == id }
                    if (items.isEmpty() && artist != null) tracks(artist.title) else items
                } }.awaitAll()
                val buckets = genreJobs.awaitAll().toMap()
                val genreSongs = weaveTracks(buckets.values.toList()).distinctBy { it.id }
                val charts = chartsJob.await()
                val chartItems = charts?.sections.orEmpty().filter {
                    it.chartType in setOf(ChartsPage.ChartType.TOP, ChartsPage.ChartType.TRENDING)
                }.flatMap { it.items }
                val songs = weaveTracks(byArtist).distinctBy { it.id }
                val fallback = if (songs.size + genreSongs.size < 6) tracks("éxitos musicales") else emptyList()
                val related = weaveTracks(artistPages.map { page ->
                    page.sections.flatMap { it.items }.filterIsInstance<ArtistItem>()
                })
                val chartArtists = chartItems.filterIsInstance<ArtistItem>().associateBy { it.id }
                val collaborators = (genreSongs + songs).flatMap { it.artists }.mapNotNull { artist ->
                    val id = artist.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    chartArtists[id] ?: ArtistItem(id, artist.name, null, shuffleEndpoint = null, radioEndpoint = null)
                }
                val albums = artistPages.flatMap { page -> page.sections.flatMap { it.items }.filterIsInstance<AlbumItem>().take(5) }
                val followedAlbums = favoriteIds.mapNotNull { pages[it] }.flatMap { page -> page.sections.flatMap { it.items }.filterIsInstance<AlbumItem>().take(5) }
                TasteFeed(
                    songs = songs + fallback,
                    genres = genreSongs,
                    relatedArtists = weaveTracks(listOf(related, collaborators)).distinctBy { it.id },
                    catalog = RadioCatalog(
                        buckets.mapValues { (_, tracks) -> tracks.map { it.id } },
                        genreSongs.associate { it.id to it.artists.firstOrNull()?.name.orEmpty() },
                    ),
                    albums = albums.distinctBy { it.id },
                    followed = followedAlbums.distinctBy { it.id },
                    videos = artistPages.flatMap { ArtistVideos.shelves(it.sections).musicVideos }.distinctBy { it.id },
                    popular = chartItems.distinctBy { it.id },
                    popularAlbums = chartItems.filterIsInstance<AlbumItem>().distinctBy { it.id },
                    newVideos = charts?.sections.orEmpty().filter { it.chartType == ChartsPage.ChartType.NEW_RELEASES }
                        .flatMap { it.items }.filterIsInstance<SongItem>().filter { it.isVideoSong }.distinctBy { it.id },
                )
            }
            failed = data.songs.isEmpty() && data.genres.isEmpty() &&
                data.popular.filterIsInstance<SongItem>().none { !it.isVideoSong }
            if (!failed || tasteState.feed == TasteFeed()) tasteState.feed = data
            if (!failed) {
                tasteState.requestKey = requestKey
                tasteState.loadedAt = android.os.SystemClock.elapsedRealtime()
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failed = true }
        finally { loading = false }
    }
    fun clean(items: List<YTItem>) = items.filterNot { it.id in com.mochyy.mochymusic.utils.NotRecommended }.filterExplicit(hideExplicit).filterVideoSongs(hideVideo).filterYoutubeShorts(hideShorts).filterAiGenerated(hideAi).distinctBy { it.id }
    fun open(item: YTItem) {
        when (item) {
            is ArtistItem -> nav.navigate("artist/${item.id}")
            is AlbumItem -> nav.navigate("album/${item.id}")
            is PlaylistItem -> nav.navigate("online_playlist/${item.id}")
            is SongItem -> player?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
        }
    }
    val preferred = remember(top, taste) { (taste.artists.map { Triple(it.id, it.title, it.thumbnail) } + top.map { Triple(it.id, it.title, it.thumbnailUrl) }).distinctBy { it.first }.take(8) }
    val events by remember(db) { db.recentEvents(180) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val dna = remember(events) {
        events.flatMap { it.song.artists }.groupingBy { it.name }.eachCount()
            .entries.sortedByDescending { it.value }.associate { it.key to it.value }
    }
    val rediscover = remember(events, hideExplicit, hideVideo) {
        val cutoff = java.time.LocalDateTime.now().minusDays(14)
        events.distinctBy { it.song.id }.filter { it.event.timestamp.isBefore(cutoff) }
            .map { it.song }.filterNot { (hideExplicit && it.song.explicit) || (hideVideo && it.song.isVideo) }
            .sortedByDescending { it.song.totalPlayTime }.take(12)
    }
    val (exploring, _) = com.mochyy.mochymusic.utils.rememberPreference(exploreKey, false)
    val flowMode = useFlow()
    var hidden by remember { mutableStateOf(com.mochyy.mochymusic.utils.NotRecommended.songs) }
    var undo by remember { mutableStateOf<String?>(null) }
    val pool = remember(feed, discovery, categories, hidden, hideExplicit, hideVideo, hideShorts, hideAi) {
        clean(feed.songs + feed.genres + discovery.orEmpty().map { it.recommendation } +
            feed.popular + categories.orEmpty().flatMap { it.items })
            .filterIsInstance<SongItem>().filterNot { it.isVideoSong }.take(240)
    }
    val skipJson = prefs?.get(androidx.datastore.preferences.core.stringPreferencesKey("oceans_radio_skips"))
    val ranked by produceState<List<MixCandidate<SongItem>>>(emptyList(), pool, events, preferred, hidden, skipJson, exploring, flowMode, feed, taste, account.userId) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val saved = db.getSongsByIds(pool.map { it.id }).associateBy { it.id }
            val hour = java.time.LocalTime.now().hour / 4
            val affinity = mutableMapOf<String, Int>()
            for ((event, song) in events) {
                val full = song.song.duration > 0 && event.playTime >= song.song.duration * 850L
                val points = 1 + (if (full) 2 else 0) + (if (event.timestamp.hour / 4 == hour) 2 else 0)
                for (artist in song.artists) affinity[artist.name] = (affinity[artist.name] ?: 0) + points
            }
            val skips = runCatching { org.json.JSONObject(skipJson ?: "{}") }.getOrDefault(org.json.JSONObject())
            val recentIds = events.take(12).mapTo(hashSetOf()) { it.song.id }
            val charts = feed.popular.map { it.id }.toSet()
            val related = (feed.genres.map { it.id } + discovery.orEmpty().map { it.recommendation.id }).toSet()
            val favorites = preferred.map { it.second }.toSet()
            val chosen = taste.artists.map { it.id }.toSet()
            val fromGenres = feed.genres.map { it.id }.toSet()
            val speed = Regex("""\b(slowed|sped[ -]*up|speed[ -]*up)\b""", RegexOption.IGNORE_CASE)
            oceanMix(pool.mapNotNull { item ->
                val skipped = skips.optInt(item.id)
                if (item.id in hidden || skipped >= 3 || speed.containsMatchIn(item.title)) return@mapNotNull null
                val localSong = saved[item.id]?.song
                val artist = item.artists.firstOrNull()?.name.orEmpty()
                val score = item.artists.maxOfOrNull { affinity[it.name] ?: 0 } ?: 0
                val selected = item.artists.any { it.id in chosen }
                val familiar = selected || artist in favorites || score > 0 || localSong?.liked == true || localSong?.inLibrary != null
                val group = when {
                    familiar -> 0
                    item.id in related -> 1
                    item.id in charts -> 3
                    else -> 2
                }
                val reason = when {
                    localSong?.liked == true -> "La guardaste en favoritos."
                    score > 0 -> "Has escuchado a $artist en tus sesiones recientes."
                    selected || artist in favorites -> "Está entre tus artistas preferidos."
                    group == 3 -> "Aparece en las listas de tendencias."
                    group == 1 -> "Viene de tus géneros o recomendaciones relacionadas."
                    else -> "Una propuesta para descubrir artistas."
                }
                val preference = (if (selected) 8 else 0) + (if (item.id in fromGenres) 6 else 0)
                MixCandidate(item, group, artist, score.coerceAtMost(25) + preference - (if (item.id in recentIds) 12 else 0) +
                    (if (localSong?.liked == true) 12 else if (localSong?.inLibrary != null) 6 else 0) - skipped * 10, reason)
            }, exploring && flowMode)
        }
    }
    val recommendations = remember(ranked, pool, hidden) {
        val available = pool.map { it.id }.toSet()
        ranked.map { it.track }.filter { it.id in available && it.id !in hidden }
    }
    val knownArtists = remember(taste, followed, top) {
        (taste.artists.map { it.id } + followed.map { it.id } + top.map { it.id }).toSet()
    }
    val suggestedArtists = clean(feed.relatedArtists).filterNot { it.id in knownArtists }.take(14)
    val actions: @Composable (SongItem) -> Unit = { track ->
        DiscoveryActions(track, ranked.firstOrNull { it.track.id == track.id }?.reason.orEmpty(), { open(track) }) {
            com.mochyy.mochymusic.utils.NotRecommended.add(track.id)
            hidden = hidden + track.id
            undo = track.id
        }
    }
    val homeState = rememberLazyListState()
    val trendingVideos = clean(feed.popular + videoRow.orEmpty().map { it.item }).filterIsInstance<SongItem>().filter { it.isVideoSong }.take(16)
    val newVideos = clean(feed.newVideos).filterIsInstance<SongItem>().filter { it.isVideoSong }.take(16)
    val otherIds = (trendingVideos + newVideos).map { it.id }.toSet()
    val personalVideos = clean(feed.videos).filterIsInstance<SongItem>().filter { it.isVideoSong && it.id !in otherIds }.take(16)
    val activeVideoShelf by remember { derivedStateOf {
        val layout = homeState.layoutInfo
        layout.visibleItemsInfo.filter { it.key in videoShelfKeys && it.size > 0 }
            .maxByOrNull { minOf(it.offset + it.size, layout.viewportEndOffset) - maxOf(it.offset, layout.viewportStartOffset) }
            ?.takeIf { (minOf(it.offset + it.size, layout.viewportEndOffset) - maxOf(it.offset, layout.viewportStartOffset)) * 2 > it.size }?.key
    } }
    val local = if (offline) {
        val downloads by remember(db) { db.downloadedSongsByCreateDateAsc() }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        remember(downloads, hideExplicit) {
            downloads.asReversed().filterNot { hideExplicit && it.song.explicit }
        }
    } else remember(recent, hideExplicit) { recent.filterNot { hideExplicit && it.song.explicit } }
    val picks = if (offline) emptyList() else recommendations.take((recommendations.size / 3).coerceIn(1, 5))
    val forYou = recommendations.drop(picks.size).take(18)
    val remaining = recommendations.drop(picks.size + forYou.size)
    val genreIds = remember(feed.genres) { feed.genres.mapTo(hashSetOf()) { it.id } }
    val byGenre = remaining.filter { it.id in genreIds }.take(18)
    val moreTracks = remaining.filterNot { it.id in genreIds }.take(18)
    OceanPage("", state = homeState, heading = {
        Box(Modifier.oceansAssembly(0)) {
            OceanHeading(
                account.displayName?.takeIf { it.isNotBlank() }?.let { "Hola, $it" } ?: "Oceans",
                if (offline) "Sin conexión" else null,
            ) {
                if (!offline) DockButton(R.drawable.refresh, "Actualizar inicio", {
                    refresh++
                    model.refresh()
                }, enabled = !loading)
                DockButton(R.drawable.group, "Oceans Together", { nav.navigate("oceans_together") })
                OceansAvatar(account) { nav.navigate(OceansProfileRoute) }
            }
        }
    }) {
        if (!offline) item(key = "discovery") { DiscoverySelector() }
        undo?.let { id ->
            item { TextButton({
                com.mochyy.mochymusic.utils.NotRecommended.remove(id)
                hidden = hidden - id
                undo = null
            }) { Text("Canción oculta · Deshacer") } }
        }
        if (flowMode && picks.isNotEmpty()) item(key = "flow") {
            FlowScene(recommendations, ::open, actions)
        } else if (picks.isNotEmpty() || local.isNotEmpty()) item(key = "featured") {
            val count = picks.size.takeIf { it > 0 } ?: minOf(local.size, 5)
            val pager = rememberPagerState { count }
            val motion = oceansNavigationMillis() > 0
            HorizontalPager(state = pager, pageSpacing = 12.dp, modifier = Modifier.fillMaxWidth()) { index ->
                val remote = picks.getOrNull(index)
                val song = local.getOrNull(index)
                val artist = remote?.artists?.joinToString { it.name } ?: song?.artists?.joinToString { it.name }.orEmpty()
                FeaturedTrack(
                    title = remote?.title ?: song?.title ?: return@HorizontalPager, artist = artist,
                    cover = remote?.thumbnail ?: song?.thumbnailUrl,
                    label = when {
                        remote != null -> "Para ti"
                        offline -> "Descargas"
                        else -> "Historial"
                    },
                    modifier = Modifier.oceansAssembly(1).graphicsLayer {
                        val distance = if (motion) kotlin.math.abs(pager.getOffsetDistanceInPages(index)).coerceAtMost(1f) else 0f
                        scaleX = 1f - .05f * distance
                        scaleY = scaleX
                        alpha = 1f - .25f * distance
                    },
                ) {
                    if (remote != null) open(remote)
                    else player?.playQueue(ListQueue(if (offline) "Descargas" else "Historial", local.map { it.toMediaItem() }, index))
                }
            }
            picks.getOrNull(pager.currentPage)?.let { actions(it) }
            if (count > 1) Row(Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
                repeat(count) { i ->
                    val active = pager.currentPage == i
                    Box(Modifier.size(if (active) 18.dp else 6.dp, 5.dp)
                        .background(if (active) OceanCyan else MaterialTheme.colorScheme.outline, CircleShape))
                }
            }
        } else if (offline && prefs != null) item(key = "welcome_track") {
            Box(Modifier.fillMaxWidth().oceansAssembly(1).clip(RoundedCornerShape(24.dp))) {
                OceanArtwork(Modifier.matchParentSize(), quiet = true)
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OceanKicker("Sesión sin conexión")
                    Text("Pulso azul", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    OceansDemo(label = "Reproducir demo")
                }
            }
        }
        if (loading && picks.isEmpty()) item(key = "loading_home") { OceanLoading(layout = OceanSkeleton.Home) }
        if (!offline && forYou.isNotEmpty()) item(key = "song_picks") {
            OceanSection("Canciones para ti")
            OceanSongBento(forYou.take(3), ::open)
            if (forYou.size > 3) SongColumns("Más para ti", forYou.drop(3), ::open)
        }
        if (!offline && suggestedArtists.isNotEmpty()) item(key = "related_artists") {
            OceanHomeShelf("Artistas que podrían gustarte", suggestedArtists, ::open)
        }
        if (local.isNotEmpty() && (picks.isNotEmpty() || local.size > 1)) item(key = "recent") {
            Column(Modifier.oceansAssembly(2)) {
                OceanSection(if (offline) "Para escuchar sin conexión" else "Sigue escuchando")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(local.size, key = { local[it].id }) { index ->
                        val song = local[index]
                        OceanHomeCard(song.title, song.artists.joinToString { it.name }, song.thumbnailUrl) {
                            player?.playQueue(ListQueue(if (offline) "Descargas" else "Historial", local.map { it.toMediaItem() }, index))
                        }
                    }
                }
            }
        }
        if (dna.isNotEmpty()) item(key = "dna") { MusicalDNA(dna) }
        if (!offline && rediscover.isNotEmpty()) item(key = "rediscover") {
            OceanSection("Viaje musical")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(rediscover.size, key = { rediscover[it].id }) { i ->
                    val track = rediscover[i]
                    OceanHomeCard(track.title, track.artists.joinToString { it.name }, track.thumbnailUrl) {
                        player?.playQueue(ListQueue("Viaje musical", rediscover.map { it.toMediaItem() }, i))
                    }
                }
            }
        }
        if (!offline) {
            if (!taste.complete && prefs != null) item(key = "personalize") {
                Box(Modifier.oceansAssembly(2)) {
                    OceanRow("Personaliza tu inicio", "Elige tus artistas y géneros favoritos",
                        icon = R.drawable.tune, onClick = { nav.navigate(OceansTasteRoute) })
                }
            }
            if (preferred.isNotEmpty()) item(key = "artists") {
                OceanSection("Tus artistas")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(preferred, key = { it.first }) { (id, name, cover) ->
                        OceanHomeCard(name, null, cover, true) { nav.navigate("artist/$id") }
                    }
                }
            }
            if (failed && recommendations.isEmpty()) item { TextButton(onClick = { refresh++ }) { Text("Reintentar sugerencias") } }
            if (recommendations.isNotEmpty()) item(key = "mixes") {
                val day = java.time.LocalDate.now()
                val mixes = remember(recommendations, events, day, feed.catalog) {
                    val styles = recommendations.associate { song ->
                        song.id to feed.catalog?.style(song.id, song.title, song.album?.name,
                            song.artists.firstOrNull()?.name.orEmpty())
                    }
                    val heard = events.map { it.song.id }.toSet()
                    val daily = recommendations.take(30).shuffled(kotlin.random.Random(day.toEpochDay())).stationMix(12) { styles[it.id] }
                    val weekly = recommendations.filterNot { it.id in heard }
                        .shuffled(kotlin.random.Random(day.with(java.time.DayOfWeek.MONDAY).toEpochDay())).stationMix(15) { styles[it.id] }
                    listOf("Mix diario" to daily, "Descubrimiento semanal" to weekly)
                }
                Column {
                    OceanSection("Hecho para ti")
                    for ((name, tracks) in mixes) {
                        if (tracks.isEmpty()) continue
                        OceanRow(name, "▶  ${tracks.size} · ${tracks.first().title}", tracks.first().thumbnail, true,
                            onClick = { player?.playQueue(ListQueue(name, tracks.map { it.toMediaItem() }, 0)) })
                    }
                }
            }
            if (byGenre.isNotEmpty()) item(key = "genre_songs") {
                OceanHomeShelf("De tus géneros favoritos", byGenre, ::open)
            }
            if (trendingVideos.isNotEmpty()) item(key = "video_trending") {
                OceansVideoShelf("Videos musicales en tendencia", trendingVideos, activeVideoShelf == "video_trending", nav)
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
            if (moreTracks.isNotEmpty()) item(key = "more_songs") {
                SongColumns("Más canciones para descubrir", moreTracks, ::open)
            }
            if (feed.popularAlbums.isNotEmpty()) item { OceanHomeShelf("Álbumes populares", clean(feed.popularAlbums), ::open) }
            val releases = clean(explore?.newReleaseAlbums.orEmpty())
            if (releases.isNotEmpty()) item { OceanHomeShelf("Nuevos lanzamientos", releases, ::open) }
            if (newVideos.isNotEmpty()) item(key = "video_new") {
                OceansVideoShelf("Lo último: videos musicales", newVideos, activeVideoShelf == "video_new", nav)
            }
            if (personalVideos.isNotEmpty()) item(key = "video_personal") {
                OceansVideoShelf("Videos para ti", personalVideos, activeVideoShelf == "video_personal", nav)
            }
        }
    }
}

// Three recommendations, one large cover and two compact tiles. On narrow screens use a stacked layout.
@Composable
private fun OceanSongBento(tracks: List<SongItem>, open: (SongItem) -> Unit) {
    if (tracks.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val shape = RoundedCornerShape(20.dp)
        val primary = tracks.first()
        val large: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().clip(shape).oceanGlassCard(shape)
                .oceanPress({ open(primary) }, "Reproducir ${primary.title}").padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OceanCover(primary.thumbnail, Modifier.fillMaxWidth().aspectRatio(1.3f))
                Text(primary.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(primary.artists.joinToString { it.name }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val small: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tracks.drop(1).forEach { song ->
                    Row(Modifier.fillMaxWidth().clip(shape).oceanGlassCard(shape)
                        .oceanPress({ open(song) }, "Reproducir ${song.title}").padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OceanCover(song.thumbnail, Modifier.size(52.dp))
                        Column(Modifier.weight(1f)) {
                            Text(song.title, style = MaterialTheme.typography.titleSmall, maxLines = 2,
                                overflow = TextOverflow.Ellipsis)
                            Text(song.artists.joinToString { it.name }, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (maxWidth < 340.dp || tracks.size == 1 || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { large(); small() }
        } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { large() }
            Box(Modifier.weight(1f)) { small() }
        }
    }
}

@Composable
private fun SongColumns(title: String, tracks: List<SongItem>, open: (SongItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OceanSection(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(tracks.chunked(3), key = { it.first().id }) { group ->
                Column(Modifier.fillParentMaxWidth(.9f).clip(RoundedCornerShape(20.dp))
                    .oceanGlassCard(RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    group.forEachIndexed { index, song ->
                        if (index > 0) HorizontalDivider(Modifier.padding(start = 68.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                        OceanRow(song.title, song.artists.joinToString { it.name }, song.thumbnail, true,
                            onClick = { open(song) }) {
                            Icon(androidx.compose.ui.res.painterResource(R.drawable.play),
                                "Reproducir", tint = OceanCyan, modifier = Modifier.size(22.dp))
                        }
                    }
                }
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
                val artist = when (entry) {
                    is SongItem -> entry.artists.joinToString { it.name }
                    is AlbumItem -> entry.artists?.joinToString { it.name }
                    else -> null
                }
                OceanHomeCard(entry.title, artist, entry.thumbnail, entry is ArtistItem) { open(entry) }
            }
        }
    }
}
@Composable
private fun OceanHomeCard(title: String, artist: String?, thumbnail: String?, circle: Boolean = false, open: () -> Unit) {
    val side = if (circle) 88.dp else 144.dp
    Column(Modifier.width(side).clip(RoundedCornerShape(14.dp)).oceanPress(open),
        horizontalAlignment = if (circle) Alignment.CenterHorizontally else Alignment.Start) {
        if (circle && thumbnail.isNullOrBlank()) {
            Box(Modifier.size(side).background(OceanPanel, CircleShape), contentAlignment = Alignment.Center) {
                Text(title.take(2).uppercase(), color = OceanCyan, style = MaterialTheme.typography.headlineSmall)
            }
        } else OceanCover(thumbnail, Modifier.size(side).clip(if (circle) CircleShape else RoundedCornerShape(14.dp)))
        Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold, textAlign = if (circle) TextAlign.Center else TextAlign.Start,
            maxLines = if (circle) 2 else 1, overflow = TextOverflow.Ellipsis)
        if (!artist.isNullOrBlank()) Text(artist, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun FeaturedTrack(
    title: String, artist: String, cover: String?, label: String, modifier: Modifier, play: () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .oceanPress(play, "Reproducir $title")) {
        val large = maxWidth >= 480.dp
        val side = minOf(maxWidth * .40f, 242.dp)
        OceanArtwork(Modifier.matchParentSize(), title.hashCode(), quiet = true)
        Row(Modifier.fillMaxWidth().padding(if (large) 26.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                OceanKicker(label)
                Text(title, Modifier.padding(top = 7.dp), style = if (large) MaterialTheme.typography.headlineLarge
                    else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, letterSpacing = (-.6).sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (artist.isNotBlank()) Text(artist, Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(if (large) 24.dp else 14.dp))
                Box(Modifier.size(48.dp).background(OceanCyan, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(androidx.compose.ui.res.painterResource(R.drawable.play), null, Modifier.size(26.dp), tint = OceanNavy)
                }
            }
            OceanCover(cover, Modifier.size(side).clip(RoundedCornerShape(16.dp)))
        }
    }
}
