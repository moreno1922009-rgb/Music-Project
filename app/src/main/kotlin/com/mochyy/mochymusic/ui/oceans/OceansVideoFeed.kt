package com.mochyy.mochymusic.ui.oceans

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebChromeClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mochyy.mochymusic.LocalDatabase
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.models.toMediaMetadata
import com.mochyy.mochymusic.ui.menu.AddToPlaylistDialog
import com.mochyy.mochymusic.utils.rememberPreference
import com.music.innertube.models.SongItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

internal val OceansVideoWifiKey = booleanPreferencesKey("oceans_video_wifi")
internal val OceansVideoAutoplayKey = booleanPreferencesKey("oceans_video_autoplay")
private val videoIdPattern = Regex("[A-Za-z0-9_-]{11}")

private fun allowedNetwork(context: Context, wifiOnly: Boolean): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        (!wifiOnly || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
}

@Composable
private fun rememberVideoNetwork(wifiOnly: Boolean): Boolean {
    val context = LocalContext.current
    var allowed by remember(wifiOnly) { mutableStateOf(allowedNetwork(context, wifiOnly)) }
    LaunchedEffect(wifiOnly) {
        while (true) {
            allowed = allowedNetwork(context, wifiOnly)
            delay(1000)
        }
    }
    return allowed
}

@Composable
private fun rememberVideoForeground(): Boolean {
    val owner = LocalLifecycleOwner.current
    var foreground by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return foreground
}

private fun openYoutube(context: Context, id: String) {
    if (videoIdPattern.matches(id)) runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id")))
    }
}

@Composable
private fun EmbeddedVideo(id: String, autoplay: Boolean, modifier: Modifier = Modifier) {
    if (!videoIdPattern.matches(id)) return
    val connection = LocalPlayerConnection.current
    val context = LocalContext.current
    val origin = "https://" + context.packageName
    LaunchedEffect(id) { connection?.pause() }
    key(id, autoplay) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.mediaPlaybackRequiresUserGesture = !autoplay
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            if (!request.isForMainFrame) return false
                            val url = request.url
                            if (url.scheme == "https" && url.host in listOf("www.youtube.com", "youtube.com", "m.youtube.com")) {
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                            }
                            return true
                        }
                    }
                    val auto = if (autoplay) "e.target.mute();e.target.playVideo();" else ""
                    val html = """
                        <!doctype html><html><head>
                        <meta name="viewport" content="width=device-width,initial-scale=1">
                        <meta name="referrer" content="strict-origin-when-cross-origin">
                        <style>html,body,#player{margin:0;width:100%;height:100%;background:#000;overflow:hidden}</style>
                        </head><body><div id="player"></div>
                        <script src="https://www.youtube.com/iframe_api"></script>
                        <script>
                        function onYouTubeIframeAPIReady(){
                          new YT.Player('player',{videoId:'$id',width:'100%',height:'100%',
                          playerVars:{playsinline:1,controls:1,origin:'$origin',rel:0},
                          events:{onReady:function(e){$auto}}});
                        }
                        </script></body></html>
                    """.trimIndent()
                    loadDataWithBaseURL("$origin/", html, "text/html", "UTF-8", null)
                }
            },
            onRelease = { view ->
                view.stopLoading()
                view.onPause()
                view.destroy()
            },
            update = {},
        )
    }
}

@Composable
internal fun OceansVideoPreview(song: SongItem, visible: Boolean, openFeed: () -> Unit) {
    val (wifiOnly) = rememberPreference(OceansVideoWifiKey, true)
    val (autoplay) = rememberPreference(OceansVideoAutoplayKey, false)
    val network = rememberVideoNetwork(wifiOnly)
    val foreground = rememberVideoForeground()
    val connection = LocalPlayerConnection.current
    val musicPlaying = connection?.isPlaying?.collectAsState()?.value == true
    var manual by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(visible, foreground, network) { if (!visible || !foreground || !network) manual = false }
    val active = visible && foreground && network && (manual || (autoplay && !musicPlaying))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OceanSection("Videos para ti")
            Spacer(Modifier.weight(1f))
            TextButton(onClick = openFeed) { Text("Ver todos") }
        }
        if (active) EmbeddedVideo(song.id, autoplay = !manual, modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9f))
        else Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            OceanCover(song.thumbnail, Modifier.fillMaxSize())
            Button(onClick = { manual = true }, enabled = network) { Text("Ver video") }
        }
        Text(song.title, style = MaterialTheme.typography.titleMedium)
        if (!network) Text("Conéctate a una red permitida para ver videos", style = MaterialTheme.typography.bodySmall)
        if (active) TextButton(onClick = { manual = false; openFeed() }) { Text("Abrir visor vertical") }
    }
}

@Composable
internal fun OceansVideoFeed(entries: List<SongItem>, close: () -> Unit) {
    val videos = remember(entries) { entries.filter { videoIdPattern.matches(it.id) }.distinctBy { it.id } }
    if (videos.isEmpty()) return
    val (wifiOnly) = rememberPreference(OceansVideoWifiKey, true)
    val (autoplay) = rememberPreference(OceansVideoAutoplayKey, false)
    val network = rememberVideoNetwork(wifiOnly)
    val foreground = rememberVideoForeground()
    val pager = rememberPagerState { videos.size }
    val scope = rememberCoroutineScope()
    val db = LocalDatabase.current
    val context = LocalContext.current
    var playlistSong by remember { mutableStateOf<SongItem?>(null) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = OceanNavy) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = close) { Text("Volver") }
                    Spacer(Modifier.weight(1f))
                    Text("Videos", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.weight(1f))
                    Text("${pager.currentPage + 1}/${videos.size}")
                }
                VerticalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                    val song = videos[index]
                    val current = pager.settledPage == index && pager.currentPage == index && !pager.isScrollInProgress
                    val saved by remember(song.id) { db.song(song.id) }.collectAsState(initial = null)
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                        if (current && foreground && network && playlistSong == null) {
                            EmbeddedVideo(song.id, autoplay, Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9f))
                        } else OceanCover(song.thumbnail, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                        Spacer(Modifier.height(20.dp))
                        Text(song.title, style = MaterialTheme.typography.headlineSmall)
                        if (!network) Text("Videos no disponibles con esta conexión.")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                scope.launch {
                                    val metadata = song.toMediaMetadata()
                                    db.transaction { insert(metadata) }
                                    // The transaction helper is asynchronous; wait until the song exists.
                                    val existing = db.song(song.id).first { it != null }?.song
                                    if (existing != null) db.transaction { update(existing.toggleLike()) }
                                }
                            }) { Text(if (saved?.song?.liked == true) "Quitar favorito" else "Favorito") }
                            TextButton(onClick = { playlistSong = song }) { Text("Guardar") }
                            TextButton(onClick = { openYoutube(context, song.id) }) { Text("YouTube") }
                        }
                        Text("Desliza fuera del reproductor para cambiar de video", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(enabled = pager.currentPage > 0, onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) { Text("Anterior") }
                    TextButton(enabled = pager.currentPage < videos.lastIndex, onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) { Text("Siguiente") }
                }
            }
        }
    }
    playlistSong?.let { song ->
        AddToPlaylistDialog(isVisible = true, onGetSong = {
            db.transaction { insert(song.toMediaMetadata()) }
            listOf(song.id)
        }, onDismiss = { playlistSong = null }, topSongId = song.id, topSongArtworkUrl = song.thumbnail)
    }
}
