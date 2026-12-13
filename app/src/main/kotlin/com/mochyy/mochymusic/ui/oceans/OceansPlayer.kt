package com.mochyy.mochymusic.ui.oceans

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.res.painterResource
import com.mochyy.mochymusic.ui.component.LocalZoomOutOverlayState
import com.mochyy.mochymusic.ui.screens.devices.rememberDevicesLink
import com.mochyy.mochymusic.ui.screens.devices.showDeviceIntegration
import com.mochyy.mochymusic.ui.player.LikeBurstState
import com.mochyy.mochymusic.ui.player.LikeBurstOverlay
import com.mochyy.mochymusic.ui.player.LikeSlot
import com.mochyy.mochymusic.ui.player.likeButtonTarget
import com.mochyy.mochymusic.LocalDatabase
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.navigation.NavController
import com.mochyy.mochymusic.LocalPlayerConnection
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.constants.*
import com.mochyy.mochymusic.ui.component.BottomSheet
import com.mochyy.mochymusic.ui.component.BottomSheetState
import com.mochyy.mochymusic.ui.player.LyricsScreen
import com.mochyy.mochymusic.ui.player.YouTubeVideoBackground
import com.mochyy.mochymusic.ui.player.rememberSongVideoLookup
import com.mochyy.mochymusic.ui.player.QueueScreen
import com.mochyy.mochymusic.ui.player.menu.LyricsProviderSheet
import com.mochyy.mochymusic.ui.menu.AddToPlaylistDialog
import com.mochyy.mochymusic.ui.player.menu.PlayerActionMenu
import com.mochyy.mochymusic.utils.makeTimeString
import com.mochyy.mochymusic.utils.rememberEnumPreference
import com.mochyy.mochymusic.utils.rememberPreference

private enum class PlayerPanel { Cover, Video, Lyrics, Queue }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OceansPlayer(state: BottomSheetState, nav: NavController, coverMotion: OceansCoverMotion) {
    val connection = LocalPlayerConnection.current ?: return
    val track by connection.uiState.trackInfo.collectAsState()
    val transport by connection.uiState.transportState.collectAsState()
    val (motion) = rememberPreference(EnableElementBlurAnimatorKey, true)
    val (animationSpeed) = rememberPreference(AnimationSpeedKey, 1f)
    val (artworkTheme) = rememberPreference(DynamicThemeKey, true)
    val (noBlur) = rememberPreference(DisableBlurKey, false)
    val (background) = rememberEnumPreference(FlagshipBackgroundStyleKey, PlayerBackgroundStyle.AMBIENT)
    val duration = if (motion) (270 / animationSpeed.coerceIn(0.5f, 2f)).toInt() else 0
    var panel by rememberSaveable { mutableStateOf(PlayerPanel.Cover) }
    val (playerStyle, setPlayerStyle) = rememberEnumPreference(OceansPlayerStyleKey, OceansPlayerStyle.Default)
    val (lyricsStyle) = rememberEnumPreference(OceansLyricStyleKey, OceansLyricStyle.Classic)
    val (leftShortcut, setLeftShortcut) = rememberEnumPreference(OceansShortcutLeftKey, OceansShortcut.Lyrics)
    val (rightShortcut, setRightShortcut) = rememberEnumPreference(OceansShortcutRightKey, OceansShortcut.Queue)
    val like = remember { LikeBurstState() }
    val sheets = LocalZoomOutOverlayState.current
    val devices = rememberDevicesLink()
    val database = LocalDatabase.current
    var styleMenu by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<Int?>(null) }
    var advancedMenu by remember { mutableStateOf(false) }
    var addToPlaylist by remember { mutableStateOf<com.mochyy.mochymusic.models.MediaMetadata?>(null) }
    val metadata by connection.mediaMetadata.collectAsState()
    val (wifiOnly) = rememberPreference(OceansVideoWifiKey, true)
    val (offline) = rememberPreference(OfflineModeKey, false)
    val (hideVideo) = rememberPreference(HideVideoSongsKey, false)
    val foreground = rememberVideoForeground()
    val network = rememberVideoNetwork(wifiOnly)
    val videoAllowed = !offline && !hideVideo && network && foreground && state.isExpandedOrExpanding
    val lookup = rememberSongVideoLookup(track.mediaId, track.title, track.artist,
        metadata?.id == track.mediaId && metadata?.isVideoSong == true,
        enabled = panel == PlayerPanel.Video && videoAllowed)
    val pendingVideo = OceansVideoLaunch.requestedId
    LaunchedEffect(pendingVideo, track.mediaId, state.isExpandedOrExpanding) {
        if (pendingVideo != null && pendingVideo == track.mediaId && state.isExpandedOrExpanding) {
            panel = PlayerPanel.Video
            OceansVideoLaunch.requestedId = null
        }
    }
    LaunchedEffect(state.isExpandedOrExpanding) {
        if (!state.isExpandedOrExpanding) panel = PlayerPanel.Cover
    }
    var menu by remember { mutableStateOf(false) }
    var sources by remember { mutableStateOf(false) }

    fun openRoute(route: String) {
        menu = false
        advancedMenu = false
        state.collapseSoft()
        nav.navigate(route) { launchSingleTop = true }
    }

    val sharedCover = oceansNavigationMillis() > 0 && panel == PlayerPanel.Cover &&
        playerStyle == OceansPlayerStyle.Default && coverMotion.dock != null
    DisposableEffect(coverMotion) {
        onDispose {
            coverMotion.sheet = null
            coverMotion.target = null
        }
    }
    Box(Modifier.fillMaxSize()) {
    BottomSheet(state = state, collapsedContent = {}, dragsWhenOpen = { panel == PlayerPanel.Cover || panel == PlayerPanel.Video }) {
        val screenHeight = LocalConfiguration.current.screenHeightDp.dp
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { coverMotion.sheet = it }.background(OceanNavy)) {
            val wide = maxWidth >= 700.dp && maxWidth > maxHeight
            if (panel != PlayerPanel.Video && artworkTheme && background in listOf(PlayerBackgroundStyle.AMBIENT, PlayerBackgroundStyle.COVER_GRADIENT)) {
                Crossfade(track.thumbnailUrl, Modifier.matchParentSize().then(if (noBlur) Modifier else Modifier.blur(35.dp)),
                    animationSpec = tween(duration), label = "oceans-player-background") { art ->
                    if (art != null) OceanCover(art, Modifier.fillMaxSize())
                }
            }
            if (panel != PlayerPanel.Video && background != PlayerBackgroundStyle.SOLID) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    listOf(OceanNavy.copy(alpha = 0.72f), OceanPanel.copy(alpha = 0.85f), OceanNavy),
                )))
            }
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DockButton(R.drawable.expand_more, "Cerrar reproductor", state::collapseSoft)
                    Text("En reproducción", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Box {
                        TextButton(onClick = { styleMenu = true }) { Text(playerStyle.label) }
                        DropdownMenu(expanded = styleMenu, onDismissRequest = { styleMenu = false }) {
                            OceansPlayerStyle.entries.forEach { style ->
                                DropdownMenuItem(text = { Text(style.label) }, onClick = {
                                    setPlayerStyle(style)
                                    panel = PlayerPanel.Cover
                                    styleMenu = false
                                })
                            }
                        }
                    }
                    DockButton(R.drawable.more_vert, "Opciones", { menu = true })
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val coverSize = minOf(if (wide) maxWidth * 0.44f else maxWidth, maxHeight, 460.dp).coerceAtLeast(0.dp)
                    val artwork: @Composable () -> Unit = {
                        val placement = if (sharedCover) Modifier.onGloballyPositioned(coverMotion::measureCover)
                            .graphicsLayer {
                                alpha = if ((coverMotion.target?.width ?: 0f) > 0f &&
                                    state.progress < 1f) 0f else 1f
                            } else Modifier
                        Crossfade(track.thumbnailUrl, Modifier.size(coverSize).then(placement).clip(RoundedCornerShape(20.dp)),
                            animationSpec = tween(duration), label = "oceans-player-cover") { art ->
                            OceanCover(art, Modifier.fillMaxSize())
                        }
                    }
                    val details: @Composable (PlayerPanel, Modifier) -> Unit = { page, modifier ->
                        when (page) {
                            PlayerPanel.Cover -> when (playerStyle) {
                                OceansPlayerStyle.Default -> artwork()
                                OceansPlayerStyle.Vintage -> {
                                    if (foreground && state.isExpandedOrExpanding) {
                                        OceansVinyl(connection, track.thumbnailUrl, track.mediaId, transport.isPlaying && motion)
                                    } else artwork()
                                }
                                OceansPlayerStyle.Stage -> LyricsScreen(
                                    onClose = { setPlayerStyle(OceansPlayerStyle.Default) }, screenHeight = screenHeight,
                                    contentBottomInset = 0.dp, showHeader = false, onSwitchSource = { sources = true },
                                    modifier = modifier.fillMaxSize(), oceanStyle = lyricsStyle,
                                )
                                OceansPlayerStyle.Pulse -> if (foreground && state.isExpandedOrExpanding) {
                                    OceansPulse(track.thumbnailUrl, transport.isPlaying && motion)
                                } else artwork()
                            }
                            PlayerPanel.Video -> Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                                if (videoAllowed && lookup.video != null) {
                                    OceanCover(track.thumbnailUrl, Modifier.fillMaxSize())
                                    YouTubeVideoBackground(lookup.video, transport.isPlaying, glassState = null,
                                        modifier = Modifier.fillMaxSize(), fit = { 1f })
                                } else {
                                    OceanCover(track.thumbnailUrl, Modifier.fillMaxSize())
                                    Surface(color = Color.Black.copy(alpha = .8f), shape = RoundedCornerShape(12.dp)) {
                                        Text(when {
                                            !videoAllowed -> "Video no disponible con esta conexión"
                                            lookup.searching -> "Buscando videoclip…"
                                            else -> "No se encontró un videoclip"
                                        }, Modifier.padding(12.dp), color = Color.White)
                                    }
                                }
                            }
                            PlayerPanel.Lyrics -> LyricsScreen(
                                onClose = { panel = PlayerPanel.Cover }, screenHeight = screenHeight,
                                contentBottomInset = 0.dp, showHeader = false, onSwitchSource = { sources = true },
                                modifier = modifier.fillMaxSize(), oceanStyle = lyricsStyle,
                            )
                            PlayerPanel.Queue -> QueueScreen(
                                onClose = { panel = PlayerPanel.Cover }, contentBottomInset = 0.dp,
                                controlsClearance = 0.dp, showHeader = false, modifier = modifier.fillMaxSize(),
                            )
                        }
                    }
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        if (wide && panel != PlayerPanel.Cover && panel != PlayerPanel.Video) artwork()
                        Crossfade(panel, Modifier.weight(1f).fillMaxHeight(), animationSpec = tween(duration),
                            label = "oceans-player-panel") { page ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { details(page, Modifier) }
                        }
                    }
                }
                if (!hideVideo) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        FilterChip(selected = panel == PlayerPanel.Video,
                            onClick = { panel = if (panel == PlayerPanel.Video) PlayerPanel.Cover else PlayerPanel.Video },
                            label = { Text(if (panel == PlayerPanel.Video) "Cambiar a audio" else "Cambiar a video") },
                            enabled = panel == PlayerPanel.Video || videoAllowed,
                            shape = RoundedCornerShape(24.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (panel == PlayerPanel.Video) OceanCover(track.thumbnailUrl, Modifier.size(48.dp))
                    Crossfade(track, Modifier.weight(1f), animationSpec = tween(duration),
                        label = "oceans-track-title") { current ->
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(current.title, style = MaterialTheme.typography.titleLarge, color = Color.White,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val artistId = metadata?.takeIf { it.id == current.mediaId }?.artists?.firstOrNull()?.id
                            Text(current.artist, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFA6B9D1),
                                modifier = if (artistId == null) Modifier else Modifier.clickable(
                                    onClickLabel = "Abrir perfil del artista",
                                    onClick = { openRoute("artist/$artistId") },
                                ),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(
                        onClick = { if (motion) like.likeFromButton(LikeSlot.PLAYER, track.liked, connection::toggleLike)
                            else connection.toggleLike() },
                        modifier = Modifier.likeButtonTarget(like, LikeSlot.PLAYER),
                    ) {
                        Icon(painterResource(if (track.liked) R.drawable.favorite else R.drawable.favorite_border),
                            if (track.liked) "Quitar de favoritos" else "Agregar a favoritos",
                            tint = if (track.liked) OceanCyan else Color.White)
                    }
                }
                OceansPlayerProgress(connection, track.mediaId)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    DockButton(R.drawable.shuffle, "Aleatorio", {
                        connection.player.shuffleModeEnabled = !transport.shuffleModeEnabled
                    }, tint = if (transport.shuffleModeEnabled) OceanCyan else Color.White)
                    DockButton(R.drawable.skip_previous, "Anterior", connection::seekToPrevious, transport.canSkipPrevious)
                    DockPlayPause(transport, connection::togglePlayPause)
                    DockButton(R.drawable.skip_next, "Siguiente", connection::seekToNext, transport.canSkipNext)
                    DockButton(if (transport.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                        "Cambiar repetición", {
                            connection.player.repeatMode = when (transport.repeatMode) {
                                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                else -> Player.REPEAT_MODE_OFF
                            }
                        }, tint = if (transport.repeatMode == Player.REPEAT_MODE_OFF) Color.White else OceanCyan)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { state.collapseSoft(); sheets.showDeviceIntegration(devices) },
                        modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 2.dp),
                    ) { Text("Dispositivos", maxLines = 1) }
                    listOf(leftShortcut, rightShortcut).forEachIndexed { index, shortcut ->
                        Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(24.dp))
                            .background(OceanPanel).combinedClickable(
                                onLongClick = { editingShortcut = index },
                                onClick = {
                                    when (shortcut) {
                                        OceansShortcut.Lyrics -> panel = if (panel == PlayerPanel.Lyrics) PlayerPanel.Cover else PlayerPanel.Lyrics
                                        OceansShortcut.Queue -> panel = if (panel == PlayerPanel.Queue) PlayerPanel.Cover else PlayerPanel.Queue
                                        OceansShortcut.AudioLab -> openRoute("audio_lab")
                                    }
                                },
                                onLongClickLabel = "Cambiar acceso",
                            ), contentAlignment = Alignment.Center) {
                            Text(shortcut.label, maxLines = 1)
                        }
                    }
                }
            }
            if (motion && foreground && state.isExpandedOrExpanding) LikeBurstOverlay(like, Modifier.matchParentSize())
        }
    }
        if (sharedCover) OceansMovingCover(coverMotion, state, track.thumbnailUrl)
    }
    editingShortcut?.let { index ->
        AlertDialog(onDismissRequest = { editingShortcut = null }, title = { Text("Accesos rápidos") },
            text = {
                Column {
                    Text("Dispositivos permanece fijo.")
                    OceansShortcut.entries.forEach { shortcut ->
                        TextButton(onClick = {
                            if (index == 0) {
                                if (shortcut == rightShortcut) setRightShortcut(leftShortcut)
                                setLeftShortcut(shortcut)
                            } else {
                                if (shortcut == leftShortcut) setLeftShortcut(rightShortcut)
                                setRightShortcut(shortcut)
                            }
                            editingShortcut = null
                        }) { Text(shortcut.label) }
                    }
                }
            }, confirmButton = { TextButton(onClick = { editingShortcut = null }) { Text("Cerrar") } })
    }
    BackHandler(enabled = state.isExpanded && panel != PlayerPanel.Cover) { panel = PlayerPanel.Cover }
    if (menu) AlertDialog(onDismissRequest = { menu = false }, title = { Text("Opciones de canción") },
        text = {
            Column {
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { addToPlaylist = metadata; menu = false }, enabled = metadata != null) { Text("Añadir a playlist") }
                TextButton(onClick = { panel = PlayerPanel.Queue; menu = false }) { Text("Abrir cola") }
                TextButton(onClick = { panel = PlayerPanel.Lyrics; menu = false }) { Text("Ver letras") }
                TextButton(onClick = { openRoute("audio_lab") }) { Text("Audio Lab") }
                TextButton(onClick = { menu = false; advancedMenu = true }) { Text("Más opciones de reproducción") }
            }
        }, confirmButton = { TextButton(onClick = { menu = false }) { Text("Cerrar") } })
    addToPlaylist?.let { song ->
        AddToPlaylistDialog(isVisible = true, onGetSong = {
            database.withTransaction { insert(song) }
            listOf(song.id)
        }, onDismiss = { addToPlaylist = null }, topSongId = song.id, topSongArtworkUrl = song.thumbnailUrl)
    }
    if (advancedMenu) PlayerActionMenu(
        onDismiss = { advancedMenu = false },
        onEditPlayer = { openRoute(OceansAppearanceRoute) },
        fromLyrics = panel == PlayerPanel.Lyrics,
        onEqualizer = { openRoute("audio_lab") },
        onOpenRoute = ::openRoute,
    )
    if (sources) LyricsProviderSheet(onDismiss = { sources = false })
}

@Composable
private fun OceansPlayerProgress(connection: com.mochyy.mochymusic.playback.PlayerConnection, mediaId: String) {
    val progress by connection.progressState.collectAsState()
    var remaining by rememberSaveable { mutableStateOf(false) }
    val duration = progress.duration.coerceAtLeast(0L)
    val position = progress.position.coerceIn(0L, duration)
    OceansWaveProgress(connection, mediaId)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(makeTimeString(position), style = MaterialTheme.typography.labelSmall)
        Row {
            TextButton(onClick = { connection.seekTo((connection.progressState.value.position - 10_000L).coerceAtLeast(0L)) },
                enabled = duration > 0L && position > 0L, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("−10 s") }
            TextButton(onClick = { connection.seekTo((connection.progressState.value.position + 10_000L).coerceAtMost(duration)) },
                enabled = duration > 0L && position < duration, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+10 s") }
        }
        TextButton(onClick = { remaining = !remaining }, enabled = duration > 0L, contentPadding = PaddingValues(0.dp)) {
            val timestamp = makeTimeString(if (remaining) duration - position else duration)
            Text(if (remaining) "−$timestamp" else timestamp, style = MaterialTheme.typography.labelSmall)
        }
    }
}
