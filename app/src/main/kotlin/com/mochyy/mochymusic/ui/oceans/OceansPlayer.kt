package com.mochyy.mochymusic.ui.oceans

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.mochyy.mochymusic.ui.theme.rememberCoverThemeColor
import com.mochyy.mochymusic.utils.makeTimeString
import com.mochyy.mochymusic.utils.rememberEnumPreference
import com.mochyy.mochymusic.utils.rememberPreference

private enum class PlayerPanel { Cover, Video, Lyrics, Queue, QueueEditor }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OceansPlayer(state: BottomSheetState, nav: NavController, coverMotion: OceansCoverMotion) {
    val connection = LocalPlayerConnection.current ?: return
    val track by connection.uiState.trackInfo.collectAsStateWithLifecycle()
    val transport by connection.uiState.transportState.collectAsStateWithLifecycle()
    val duration = oceansNavigationMillis()
    val motion = duration > 0
    val (artworkTheme) = rememberPreference(DynamicThemeKey, true)
    val (noBlur) = rememberPreference(DisableBlurKey, false)
    val (background) = rememberEnumPreference(FlagshipBackgroundStyleKey, PlayerBackgroundStyle.AMBIENT)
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
    val metadata by connection.mediaMetadata.collectAsStateWithLifecycle()
    val (wifiOnly) = rememberPreference(OceansVideoWifiKey, true)
    val (offline) = rememberPreference(OfflineModeKey, false)
    val (hideVideo) = rememberPreference(HideVideoSongsKey, false)
    val foreground = rememberVideoForeground()
    val network = !offline && !hideVideo && rememberVideoNetwork(wifiOnly)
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

    val sharedCover = motion && panel == PlayerPanel.Cover &&
        playerStyle == OceansPlayerStyle.Default && coverMotion.dock != null
    DisposableEffect(coverMotion) {
        onDispose {
            coverMotion.sheet = null
            coverMotion.target = null
        }
    }
    Box(Modifier.fillMaxSize()) {
    val activePalette = playerStyle.palette ?: LocalOceansPalette.current
    CompositionLocalProvider(LocalOceansPalette provides activePalette) {
    MaterialTheme(colorScheme = activePalette.colors) {
    val tintEnabled = artworkTheme && !offline && state.isExpandedOrExpanding && panel != PlayerPanel.Video &&
        playerStyle.palette == null && (background == PlayerBackgroundStyle.AMBIENT || background == PlayerBackgroundStyle.COVER_GRADIENT)
    val coverTint by rememberCoverThemeColor(track.thumbnailUrl.takeIf { tintEnabled && !it.isNullOrBlank() })
    val animatedBackground = oceanArtworkTint(coverTint, OceanNavy, if (activePalette.dark) .34f else .10f)
    val animatedPanel = oceanArtworkTint(coverTint, OceanPanel, if (activePalette.dark) .48f else .16f)
    BottomSheet(state = state, collapsedContent = {}, dragsWhenOpen = { panel == PlayerPanel.Cover || panel == PlayerPanel.Video }) {
        val screenHeight = LocalConfiguration.current.screenHeightDp.dp
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { coverMotion.sheet = it }.background(animatedBackground)) {
            val wide = maxWidth >= 600.dp && maxWidth > maxHeight
            if (panel != PlayerPanel.Video && (playerStyle == OceansPlayerStyle.Abisal ||
                    (artworkTheme && (background == PlayerBackgroundStyle.AMBIENT || background == PlayerBackgroundStyle.COVER_GRADIENT)))) {
                Crossfade(track.thumbnailUrl, Modifier.matchParentSize().then(if (playerStyle == OceansPlayerStyle.Abisal || noBlur || background == PlayerBackgroundStyle.COVER_GRADIENT) Modifier else Modifier.blur(24.dp)),
                    animationSpec = tween(duration), label = "oceans-player-background") { art ->
                    if (art != null) OceanCover(art, Modifier.fillMaxSize())
                }
            }
            if (panel != PlayerPanel.Video && (playerStyle == OceansPlayerStyle.Abisal || background != PlayerBackgroundStyle.SOLID)) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    if (playerStyle == OceansPlayerStyle.Abisal) listOf(animatedBackground.copy(alpha = .13f), animatedBackground.copy(alpha = .48f), animatedBackground)
                    else listOf(animatedPanel.copy(alpha = .86f), animatedBackground.copy(alpha = .94f), animatedBackground),
                )))
            }
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DockButton(R.drawable.expand_more, "Cerrar reproductor", state::collapseSoft)
                    Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Text("Oceans", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (track.album.isNotBlank()) Text(track.album, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (!hideVideo) {
                        DockButton(if (panel == PlayerPanel.Video) R.drawable.music_note else R.drawable.slow_motion_video,
                            if (panel == PlayerPanel.Video) "Cambiar a audio" else "Cambiar a video",
                            { panel = if (panel == PlayerPanel.Video) PlayerPanel.Cover else PlayerPanel.Video },
                            enabled = panel == PlayerPanel.Video || videoAllowed,
                            tint = if (panel == PlayerPanel.Video) OceanCyan else OceanInk)
                    }
                    Box {
                        TextButton(onClick = { styleMenu = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                            Text(playerStyle.label, maxLines = 1)
                            Icon(painterResource(R.drawable.expand_more), "Elegir estilo", Modifier.size(16.dp))
                        }
                        DropdownMenu(expanded = styleMenu, onDismissRequest = { styleMenu = false }) {
                            OceansPlayerStyle.entries.forEach { style ->
                                DropdownMenuItem(text = { Text(style.label, color = if (style == playerStyle) OceanCyan else OceanInk) },
                                    modifier = Modifier.semantics { selected = style == playerStyle }, onClick = {
                                    setPlayerStyle(style)
                                    panel = PlayerPanel.Cover
                                    styleMenu = false
                                })
                            }
                        }
                    }
                    DockButton(R.drawable.more_vert, "Opciones", { menu = true })
                }
                PlayerLayout(wide, playerStyle, media = {
                    val coverSize = minOf(maxWidth, maxHeight, 520.dp).coerceAtLeast(0.dp)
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
                    val details: @Composable (PlayerPanel, OceansPlayerStyle) -> Unit = { page, style ->
                        when (page) {
                            PlayerPanel.Cover -> when (style) {
                                OceansPlayerStyle.Default -> artwork()
                                OceansPlayerStyle.Coral -> Box(Modifier.fillMaxSize().padding(12.dp).rotate(-5f),
                                    contentAlignment = Alignment.Center) { artwork() }
                                OceansPlayerStyle.Abisal -> Box(Modifier.fillMaxSize())
                                OceansPlayerStyle.Prism -> OceansQueue(connection) { panel = PlayerPanel.QueueEditor }
                                OceansPlayerStyle.Vintage -> {
                                    if (foreground && state.isExpandedOrExpanding) {
                                        OceansVinyl(connection, track.thumbnailUrl, track.mediaId, transport.isPlaying && motion)
                                    } else artwork()
                                }
                                OceansPlayerStyle.Stage, OceansPlayerStyle.Verse -> LyricsScreen(
                                    onClose = { setPlayerStyle(OceansPlayerStyle.Default) }, screenHeight = screenHeight,
                                    contentBottomInset = 0.dp, showHeader = false, onSwitchSource = { sources = true },
                                    modifier = Modifier.fillMaxSize(),
                                    oceanStyle = if (style == OceansPlayerStyle.Verse) OceansLyricStyle.Cinema else lyricsStyle,
                                )
                                OceansPlayerStyle.Pulse, OceansPlayerStyle.Frequency -> if (foreground && state.isExpandedOrExpanding) {
                                    OceansPulse(track.thumbnailUrl, transport.isPlaying && motion,
                                        spectrumOnly = style == OceansPlayerStyle.Frequency)
                                } else artwork()
                            }
                            PlayerPanel.Video -> Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)).background(OceanPanel), contentAlignment = Alignment.Center) {
                                if (videoAllowed && lookup.video != null) {
                                    OceanCover(track.thumbnailUrl, Modifier.fillMaxSize())
                                    YouTubeVideoBackground(lookup.video, transport.isPlaying, glassState = null,
                                        modifier = Modifier.fillMaxSize(), fit = { 1f })
                                } else {
                                    OceanCover(track.thumbnailUrl, Modifier.fillMaxSize())
                                    Surface(color = OceanPanel.copy(alpha = .8f), shape = RoundedCornerShape(12.dp)) {
                                        Text(when {
                                            !videoAllowed -> "Video no disponible con esta conexión"
                                            lookup.searching -> "Buscando videoclip…"
                                            else -> "No se encontró un videoclip"
                                        }, Modifier.padding(12.dp), color = OceanInk)
                                    }
                                }
                            }
                            PlayerPanel.Lyrics -> LyricsScreen(
                                onClose = { panel = PlayerPanel.Cover }, screenHeight = screenHeight,
                                contentBottomInset = 0.dp, showHeader = false, onSwitchSource = { sources = true },
                                modifier = Modifier.fillMaxSize(), oceanStyle = lyricsStyle,
                            )
                            PlayerPanel.Queue -> OceansQueue(connection) { panel = PlayerPanel.QueueEditor }
                            PlayerPanel.QueueEditor -> QueueScreen(
                                onClose = { panel = PlayerPanel.Queue }, contentBottomInset = 0.dp,
                                controlsClearance = 0.dp, showHeader = false, modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Crossfade(panel to playerStyle, Modifier.fillMaxSize(), animationSpec = tween(duration),
                        label = "oceans-player-panel") { (page, style) ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { details(page, style) }
                    }
                }) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (playerStyle == OceansPlayerStyle.Prism || playerStyle == OceansPlayerStyle.Verse || panel == PlayerPanel.Video || (wide && panel != PlayerPanel.Cover)) OceanCover(track.thumbnailUrl, Modifier.size(48.dp))
                        Crossfade(track.copy(liked = false), Modifier.weight(1f), animationSpec = tween(duration),
                            label = "oceans-track-title") { current ->
                            val artistId = metadata?.takeIf { it.id == current.mediaId }?.artists?.firstOrNull()?.id
                            Column(Modifier.padding(horizontal = 8.dp)
                                .then(if (artistId == null) Modifier else Modifier.clickable(
                                    onClickLabel = "Abrir perfil del artista", onClick = { openRoute("artist/$artistId") },
                                )).heightIn(min = 56.dp), verticalArrangement = Arrangement.Center) {
                                Text(current.title, style = MaterialTheme.typography.headlineSmall,
                                    letterSpacing = (-.6).sp, fontWeight = FontWeight.Bold, color = OceanInk,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(current.artist, style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                tint = if (track.liked) OceanCyan else OceanInk)
                        }
                    }
                    val failure by connection.error.collectAsStateWithLifecycle()
                    if (failure != null) {
                        OceanRow("No se pudo reproducir", "Comprueba la conexión o el archivo.") {
                            TextButton(onClick = { connection.player.prepare(); connection.play() }) { Text("Reintentar") }
                        }
                    }
                    if (playerStyle == OceansPlayerStyle.Frequency) {
                        TextButton(onClick = { openRoute("audio_lab") }) { Text("Ajustar Audio Lab") }
                    }
                    OceansPlayerProgress(connection, track.mediaId, playerStyle)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        DockButton(R.drawable.shuffle, "Aleatorio", {
                            connection.player.shuffleModeEnabled = !transport.shuffleModeEnabled
                        }, tint = if (transport.shuffleModeEnabled) OceanCyan else OceanInk)
                        DockButton(R.drawable.skip_previous, "Anterior", connection::seekToPrevious, transport.canSkipPrevious)
                        DockPlayPause(transport, connection::togglePlayPause, large = true)
                        DockButton(R.drawable.skip_next, "Siguiente", connection::seekToNext, transport.canSkipNext)
                        DockButton(if (transport.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                            "Cambiar repetición", {
                                connection.player.repeatMode = when (transport.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            }, tint = if (transport.repeatMode == Player.REPEAT_MODE_OFF) OceanInk else OceanCyan)
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlayerShortcut(R.drawable.speaker_apple, "Dispositivos", false,
                            onClick = { state.collapseSoft(); sheets.showDeviceIntegration(devices) })
                        listOf(leftShortcut, rightShortcut).forEachIndexed { index, shortcut ->
                            val target = when (shortcut) {
                                OceansShortcut.Lyrics -> PlayerPanel.Lyrics
                                OceansShortcut.Queue -> PlayerPanel.Queue
                                OceansShortcut.AudioLab -> null
                            }
                            val icon = when (shortcut) {
                                OceansShortcut.Lyrics -> R.drawable.lyrics
                                OceansShortcut.Queue -> R.drawable.queue_music
                                OceansShortcut.AudioLab -> R.drawable.equalizer
                            }
                            PlayerShortcut(icon, shortcut.label, panel == target, onClick = {
                                if (target == null) openRoute("audio_lab")
                                else panel = if (panel == target) PlayerPanel.Cover else target
                            }, onEdit = { editingShortcut = index })
                        }
                    }
                }
            }
            if (motion && foreground && state.isExpandedOrExpanding) LikeBurstOverlay(like, Modifier.matchParentSize())
        }
    }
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
    BackHandler(enabled = state.isExpanded && panel != PlayerPanel.Cover) {
        panel = if (panel == PlayerPanel.QueueEditor) PlayerPanel.Queue else PlayerPanel.Cover
    }
    if (menu) AlertDialog(onDismissRequest = { menu = false }, title = { Text("Opciones de canción") },
        text = {
            Column {
                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { addToPlaylist = metadata; menu = false }, enabled = metadata != null) { Text("Añadir a playlist") }
                TextButton(onClick = { openRoute("oceans_recent") }) { Text("Reproducidas recientemente") }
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
private fun OceansPlayerProgress(connection: com.mochyy.mochymusic.playback.PlayerConnection, mediaId: String, style: OceansPlayerStyle) {
    val progress by connection.progressState.collectAsStateWithLifecycle()
    var remaining by rememberSaveable { mutableStateOf(false) }
    val duration by remember(connection) { derivedStateOf { progress.duration.coerceAtLeast(0L) } }
    val position by remember(connection) {
        derivedStateOf { (progress.position.coerceIn(0L, duration) / 1000L) * 1000L }
    }
    if (style == OceansPlayerStyle.Default || style == OceansPlayerStyle.Stage || style == OceansPlayerStyle.Pulse) {
        OceansWaveProgress(connection, mediaId, expanded = true)
    } else {
        var drag by remember(mediaId) { mutableStateOf<Float?>(null) }
        val max = duration.coerceAtLeast(1L).toFloat()
        Slider(
            value = drag ?: progress.position.toFloat().coerceIn(0f, max),
            onValueChange = { drag = it },
            onValueChangeFinished = {
                drag?.let { connection.seekTo(it.toLong()) }
                drag = null
            },
            valueRange = 0f..max,
            enabled = duration > 0L,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        )
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(makeTimeString(position), style = MaterialTheme.typography.labelMedium)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = { connection.seekTo((connection.progressState.value.position - 10_000L).coerceAtLeast(0L)) },
                enabled = duration > 0L && position > 0L, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("−10 s") }
            TextButton(onClick = { connection.seekTo((connection.progressState.value.position + 10_000L).coerceAtMost(duration)) },
                enabled = duration > 0L && position < duration, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+10 s") }
        }
        TextButton(onClick = { remaining = !remaining }, enabled = duration > 0L, contentPadding = PaddingValues(0.dp)) {
            val timestamp = makeTimeString(if (remaining) duration - position else duration)
            Text(if (remaining) "−$timestamp" else timestamp, style = MaterialTheme.typography.labelMedium)
        }
    }
}

// Keep the player and its queue above the layout switch. Only the arrangement changes on rotation.
@Composable
private fun PlayerLayout(
    wide: Boolean,
    style: OceansPlayerStyle,
    media: @Composable BoxWithConstraintsScope.() -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (wide) {
            Row(Modifier.fillMaxSize().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center, content = media)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Column(Modifier.widthIn(max = 460.dp).consoleSurface(style).verticalScroll(rememberScrollState()), content = controls)
                }
            }
        } else {
            val limit = maxHeight * .74f
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center, content = media)
                Column(Modifier.widthIn(max = 520.dp).heightIn(max = limit).consoleSurface(style).verticalScroll(rememberScrollState()),
                    content = controls)
            }
        }
    }
}

@Composable
private fun RowScope.PlayerShortcut(
    icon: Int, label: String, active: Boolean, onClick: () -> Unit, onEdit: (() -> Unit)? = null,
) {
    val tint = if (active) OceanCyan else MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
        .background(if (active) OceanPanel else Color.Transparent)
        .combinedClickable(role = Role.Button, onClick = onClick,
            onLongClickLabel = if (onEdit != null) "Cambiar acceso" else null, onLongClick = onEdit)
        .semantics { selected = active }.padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = tint)
        Text(label, color = tint, style = MaterialTheme.typography.labelMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


@Composable
private fun Modifier.consoleSurface(style: OceansPlayerStyle): Modifier = this
    .background(
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (style == OceansPlayerStyle.Abisal) .26f else .94f),
        RoundedCornerShape(when (style) {
            OceansPlayerStyle.Vintage -> 13.dp
            OceansPlayerStyle.Coral -> 36.dp
            OceansPlayerStyle.Frequency -> 16.dp
            else -> 24.dp
        }),
    )
    .padding(horizontal = 10.dp, vertical = 8.dp)
