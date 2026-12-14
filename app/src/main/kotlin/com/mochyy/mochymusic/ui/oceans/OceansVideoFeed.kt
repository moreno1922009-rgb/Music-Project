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
import com.mochyy.mochymusic.extensions.toMediaItem
import com.mochyy.mochymusic.ui.menu.AddToPlaylistDialog
import com.mochyy.mochymusic.utils.rememberPreference
import com.music.innertube.models.SongItem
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
internal fun rememberVideoNetwork(wifiOnly: Boolean): Boolean {
    val context = LocalContext.current.applicationContext
    if (!rememberVideoForeground()) return false
    var allowed by remember(wifiOnly) { mutableStateOf(allowedNetwork(context, wifiOnly)) }
    DisposableEffect(context, wifiOnly) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: android.net.Network, caps: NetworkCapabilities) {
                allowed = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    (!wifiOnly || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
            }
            override fun onLost(network: android.net.Network) { allowed = false }
        }
        val registered = runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess
        onDispose { if (registered) runCatching { manager.unregisterNetworkCallback(callback) } }
    }
    return allowed
}

@Composable
internal fun rememberVideoForeground(): Boolean {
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
    val context = LocalContext.current
    val origin = "https://" + context.packageName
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


internal object OceansVideoLaunch {
    var requestedId by mutableStateOf<String?>(null)
}

@Composable
internal fun OceansVideoShelf(title: String, entries: List<SongItem>, visible: Boolean, nav: androidx.navigation.NavController) {
    val videos = remember(entries) { entries.filter { videoIdPattern.matches(it.id) }.distinctBy { it.id } }
    if (videos.isEmpty()) return
    val (wifiOnly) = rememberPreference(OceansVideoWifiKey, true)
    val (autoplay) = rememberPreference(OceansVideoAutoplayKey, false)
    val network = visible && rememberVideoNetwork(wifiOnly)
    val connection = LocalPlayerConnection.current
    val playing = connection?.isPlaying?.collectAsState()?.value == true
    val sheet = com.mochyy.mochymusic.ui.component.LocalPlayerBottomSheetState.current
    val rowState = androidx.compose.foundation.lazy.rememberLazyListState()
    val menu = com.mochyy.mochymusic.ui.component.LocalMenuState.current
    val db = LocalDatabase.current
    var saveSong by remember { mutableStateOf<SongItem?>(null) }
    val selected by remember { derivedStateOf {
        val layout = rowState.layoutInfo
        layout.visibleItemsInfo.maxByOrNull { minOf(it.offset + it.size, layout.viewportEndOffset) - maxOf(it.offset, layout.viewportStartOffset) }
            ?.takeIf { (minOf(it.offset + it.size, layout.viewportEndOffset) - maxOf(it.offset, layout.viewportStartOffset)) * 2 > it.size }?.index
    } }
    fun playVideo(index: Int) {
        if (connection == null || !network) return
        OceansVideoLaunch.requestedId = videos[index].id
        connection.playQueue(com.mochyy.mochymusic.playback.queues.ListQueue(title,
            videos.map { it.toMediaItem() }, index))
        sheet?.expandSoft()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OceanSection(title)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = (maxWidth * .89f).coerceAtMost(440.dp)
            androidx.compose.foundation.lazy.LazyRow(state = rowState, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(videos.size, key = { videos[it].id }) { index ->
                    val song = videos[index]
                    val preview = autoplay && visible && network && !playing &&
                        sheet?.isExpandedOrExpanding != true && selected == index && !rowState.isScrollInProgress && saveSong == null
                    Column(Modifier.width(cardWidth), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth().heightIn(min = 200.dp).aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                            if (preview) EmbeddedVideo(song.id, true, Modifier.fillMaxSize())
                            else {
                                OceanCover(song.thumbnail.ifBlank { "https://i.ytimg.com/vi/${song.id}/hqdefault.jpg" }, Modifier.fillMaxSize())
                                FilledTonalIconButton(onClick = { playVideo(index) }, enabled = network && connection != null) {
                                    Icon(androidx.compose.ui.res.painterResource(com.mochyy.mochymusic.R.drawable.play), "Reproducir video")
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(song.artists.joinToString { it.name }, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                            if (preview) IconButton(onClick = { playVideo(index) }, enabled = network) {
                                Icon(androidx.compose.ui.res.painterResource(com.mochyy.mochymusic.R.drawable.play), "Abrir reproductor")
                            }
                            IconButton(onClick = { saveSong = song }) {
                                Icon(androidx.compose.ui.res.painterResource(com.mochyy.mochymusic.R.drawable.add), "Guardar")
                            }
                            IconButton(onClick = { menu.show { com.mochyy.mochymusic.ui.menu.YouTubeSongMenu(song, nav, menu::dismiss) } }) {
                                Icon(androidx.compose.ui.res.painterResource(com.mochyy.mochymusic.R.drawable.more_vert), "Opciones")
                            }
                        }
                    }
                }
            }
        }
    }
    saveSong?.let { song ->
        AddToPlaylistDialog(isVisible = true, onGetSong = {
            db.withTransaction { insert(song.toMediaMetadata()) }
            listOf(song.id)
        }, onDismiss = { saveSong = null }, topSongId = song.id, topSongArtworkUrl = song.thumbnail)
    }
}
