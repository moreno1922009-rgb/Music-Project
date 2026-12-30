package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.animation.Crossfade
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.LocalGlassState
import com.mochyy.mochymusic.ui.utils.AppMotion
import com.mochyy.mochymusic.ui.component.GlassPillBackground
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.ui.player.models.TrackInfo
import com.mochyy.mochymusic.ui.player.models.TransportState
import com.mochyy.mochymusic.ui.screens.Screens
import com.mochyy.mochymusic.utils.rememberPreference
import com.mochyy.mochymusic.utils.rememberEnumPreference
import com.mochyy.mochymusic.utils.makeTimeString
import kotlin.math.sin

internal val OceansDockPreviousKey = booleanPreferencesKey("oceans_dock_previous")

internal fun oceansDockHeight(wide: Boolean, hasTrack: Boolean) = when {
    wide && hasTrack -> 76.dp
    wide -> 0.dp
    hasTrack -> 140.dp
    else -> 56.dp
}

@Composable
internal fun OceansDock(
    coverMotion: OceansCoverMotion,
    player: PlayerConnection?,
    wide: Boolean,
    showPlayback: Boolean,
    screens: List<Screens>,
    selectedRoute: String,
    onSelect: (Screens) -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (wide && !showPlayback) return
    val (showPrevious) = rememberPreference(OceansDockPreviousKey, false)
    val (miniStyle) = rememberEnumPreference(OceansMiniPlayerStyleKey, OceansMiniPlayerStyle.Marea)
    val frame = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Box(modifier.fillMaxWidth().oceansAssembly(4).clip(frame)) {
        OceansNavigationGlass(Modifier.matchParentSize(), sampleBackdrop = true)
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        if (showPlayback && player != null) {
            val track by player.uiState.trackInfo.collectAsStateWithLifecycle()
            val transport by player.uiState.transportState.collectAsStateWithLifecycle()
            if (miniStyle != OceansMiniPlayerStyle.Marea) {
                CustomMiniPlayer(player, track, transport, miniStyle, wide, showPrevious, coverMotion, onExpand)
            } else {
                if (!wide) OceansWaveProgress(player, track.mediaId)
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val fullControls = wide && maxWidth >= 680.dp
                    Row(
                        Modifier.fillMaxWidth().height(if (wide) 76.dp else 56.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DockTrack(track, onExpand, Modifier.weight(1f), coverMotion)
                        if (fullControls) {
                            DockButton(if (track.liked) R.drawable.favorite else R.drawable.favorite_border,
                                if (track.liked) "Quitar de favoritos" else "Agregar a favoritos", player::toggleLike,
                                tint = if (track.liked) OceanCyan else OceanInk)
                            OceanTimestamp(player, total = false)
                            OceansWaveProgress(player, track.mediaId, Modifier.weight(1.4f))
                            OceanTimestamp(player, total = true)
                        }
                        if (fullControls) DockButton(R.drawable.shuffle, "Aleatorio", {
                            player.player.shuffleModeEnabled = !transport.shuffleModeEnabled
                        }, tint = if (transport.shuffleModeEnabled) OceanCyan else OceanInk)
                        if (fullControls || showPrevious) DockButton(R.drawable.skip_previous, "Anterior", player::seekToPrevious,
                            enabled = transport.canSkipPrevious)
                        DockPlayPause(transport, player::togglePlayPause)
                        DockButton(R.drawable.skip_next, "Siguiente", player::seekToNext, enabled = transport.canSkipNext)
                        if (wide) DockButton(
                            if (transport.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                            "Cambiar repetición",
                            {
                                player.player.repeatMode = when (transport.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            },
                            tint = if (transport.repeatMode == Player.REPEAT_MODE_OFF) OceanInk else OceanCyan,
                        )
                    }
                }
            }
        }
            if (!wide && screens.isNotEmpty()) {
                HorizontalDivider(color = OceanInk.copy(alpha = 0.13f))
                val millis = oceansNavigationMillis()
                BoxWithConstraints(Modifier.fillMaxWidth().height(55.dp)) {
                    val span = maxWidth / screens.size
                    val chosen = screens.indexOfFirst { it.route == selectedRoute }
                    val indicator by animateDpAsState(span * chosen.coerceAtLeast(0), tween(millis), label = "oceans-tab-offset")
                    if (chosen >= 0) {
                        val shape = CircleShape
                        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(indicator.roundToPx(), 0) }
                            .width(span).height(3.dp).padding(horizontal = span * .30f)
                            .background(OceanCyan, shape))
                    }
                    Row(Modifier.fillMaxSize()) {
                        screens.forEach { screen ->
                            DockTab(screen, selectedRoute == screen.route, { onSelect(screen) }, Modifier.weight(1f), millis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomMiniPlayer(
    player: PlayerConnection,
    track: TrackInfo,
    transport: TransportState,
    style: OceansMiniPlayerStyle,
    wide: Boolean,
    showPrevious: Boolean,
    coverMotion: OceansCoverMotion,
    onExpand: () -> Unit,
) {
    val millis = oceansNavigationMillis()
    val sweep = remember { Animatable(1f) }
    var previousTrack by remember { mutableStateOf(track.mediaId) }
    LaunchedEffect(track.mediaId, style, millis) {
        val changed = previousTrack != track.mediaId
        previousTrack = track.mediaId
        if (style == OceansMiniPlayerStyle.Cristal && changed && millis > 0) {
            sweep.snapTo(0f)
            sweep.animateTo(1f, tween(520))
        } else sweep.snapTo(1f)
    }
    MiniPlayerFrame(style, Modifier.padding(horizontal = if (style == OceansMiniPlayerStyle.Abisal) 0.dp else 8.dp),
        cover = track.thumbnailUrl) {
        Column(Modifier.drawWithContent {
            drawContent()
            if (style == OceansMiniPlayerStyle.Cristal && sweep.value < 1f) {
                val center = size.width * (sweep.value * 1.7f - .35f)
                drawRect(Brush.linearGradient(
                    listOf(Color.Transparent, style.highlight.copy(alpha = .20f), Color.Transparent),
                    Offset(center - size.width * .21f, size.height), Offset(center + size.width * .21f, 0f),
                ))
            }
        }) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val availableWidth = maxWidth
                val isCompact = style == OceansMiniPlayerStyle.Compacto
                Row(
                    Modifier.fillMaxWidth().height(if (wide) 56.dp else 62.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (style == OceansMiniPlayerStyle.Cristal && millis > 0) {
                        AnimatedContent(
                            targetState = track, contentKey = { it.mediaId },
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)),
                            transitionSpec = {
                                (fadeIn(tween(millis)) + slideInHorizontally(tween(millis)) { it / 6 }) togetherWith
                                    (fadeOut(tween(millis)) + slideOutHorizontally(tween(millis)) { -it / 6 })
                            },
                            label = "cristal-track",
                        ) { current -> DockTrack(current, onExpand, Modifier.fillMaxWidth(), coverMotion, style) }
                    } else DockTrack(track, onExpand, Modifier.weight(1f), coverMotion, style)
                    val fullControls = wide && availableWidth >= 680.dp
                    if (fullControls) {
                        DockButton(if (track.liked) R.drawable.favorite else R.drawable.favorite_border,
                            if (track.liked) "Quitar de favoritos" else "Agregar a favoritos", player::toggleLike,
                            tint = if (track.liked) style.highlight else style.ink)
                        DockButton(R.drawable.shuffle, "Aleatorio", {
                            player.player.shuffleModeEnabled = !transport.shuffleModeEnabled
                        }, tint = if (transport.shuffleModeEnabled) style.highlight else style.ink)
                    }
                    if (style == OceansMiniPlayerStyle.Frecuencia && availableWidth >= 330.dp) {
                        MiniPlayerSpectrum(transport.isPlaying, style.highlight)
                    }
                    if (wide || (!isCompact && (showPrevious || availableWidth >= 356.dp))) {
                        DockButton(R.drawable.skip_previous, "Anterior", player::seekToPrevious,
                            transport.canSkipPrevious, tint = style.ink)
                    }
                    MiniPlayerPlay(style, transport.isPlaying, player::togglePlayPause, player)
                    if (!isCompact || wide) {
                        DockButton(R.drawable.skip_next, "Siguiente", player::seekToNext,
                            transport.canSkipNext, tint = style.ink)
                    }
                    if (wide) {
                        DockButton(
                            if (transport.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                            "Cambiar repetición",
                            {
                                player.player.repeatMode = when (transport.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            },
                            tint = if (transport.repeatMode == Player.REPEAT_MODE_OFF) style.ink else style.highlight,
                        )
                    }
                }
            }
            OceansWaveProgress(player, track.mediaId, linearAccent = style.highlight, compactLine = true)
        }
    }
}

@Composable
private fun DockTrack(
    track: TrackInfo,
    onExpand: () -> Unit,
    modifier: Modifier,
    coverMotion: OceansCoverMotion,
    miniStyle: OceansMiniPlayerStyle = OceansMiniPlayerStyle.Marea,
) {
    val expand by rememberUpdatedState(onExpand)
    Row(
        modifier.heightIn(min = 48.dp)
            .pointerInput(Unit) {
                var distance = 0f
                detectVerticalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = { if (distance < -24.dp.toPx()) expand() },
                ) { change, amount -> change.consume(); distance += amount }
            }
            .clickable(onClickLabel = "Abrir reproductor", onClick = onExpand),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniPlayerArtwork(track.thumbnailUrl, miniStyle,
            Modifier.size(48.dp).onGloballyPositioned(coverMotion::measureDock))
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Text(track.title.ifBlank { "Reproductor" }, style = MaterialTheme.typography.titleSmall,
                color = if (miniStyle == OceansMiniPlayerStyle.Marea) MaterialTheme.colorScheme.onSurface else miniStyle.ink,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (track.artist.isNotBlank() && miniStyle != OceansMiniPlayerStyle.Compacto) Text(track.artist,
                color = if (miniStyle == OceansMiniPlayerStyle.Marea) MaterialTheme.colorScheme.onSurfaceVariant else miniStyle.ink.copy(alpha = .77f),
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun DockPlayPause(transport: TransportState, onClick: () -> Unit, large: Boolean = false) {
    val millis = oceansNavigationMillis()
    FilledIconButton(oceanHapticClick(onClick), modifier = Modifier.size(if (large) 68.dp else 48.dp), shape = if (large) RoundedCornerShape(23.dp) else CircleShape) {
        Crossfade(transport.isPlaying, animationSpec = tween(millis / 2), label = "oceans-play-pause") { playing ->
            Icon(painterResource(if (playing) R.drawable.pause else R.drawable.play),
                if (playing) "Pausar" else "Reproducir", tint = OceanNavy,
                modifier = Modifier.size(if (large) 31.dp else 21.dp))
        }
    }
}

@Composable
internal fun DockButton(icon: Int, label: String, onClick: () -> Unit, enabled: Boolean = true, tint: Color = OceanInk) {
    IconButton(oceanHapticClick(onClick), enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(painterResource(icon), label, tint = tint.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun DockTab(screen: Screens, active: Boolean, onSelect: () -> Unit, modifier: Modifier, millis: Int) {
    val (icon, label) = when (screen) {
        Screens.Home -> R.drawable.home_outlined to "Inicio"
        Screens.Search -> R.drawable.search_outline to "Buscar"
        Screens.Library -> R.drawable.queue_music to "Biblioteca"
        Screens.Settings -> R.drawable.settings to "Ajustes"
    }
    val color by animateColorAsState(if (active) OceanCyan else MaterialTheme.colorScheme.onSurfaceVariant, tween(millis), label = "dock-tab")
    val scale by animateFloatAsState(if (active) 1.12f else 1f, tween(millis), label = "dock-icon")
    Column(
        modifier.fillMaxHeight().oceanPress(onSelect, label).semantics { selected = active },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(21.dp).graphicsLayer { scaleX = scale; scaleY = scale })
        Text(label, color = color, style = MaterialTheme.typography.labelMedium, fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun oceansNavigationMillis(): Int {
    // MainActivity's window recomposer already applies both user and Android speed.
    return if (AppMotion.durationScale.scaleFactor > 0f) 240 else 0
}

@Composable
internal fun OceansNavigationGlass(modifier: Modifier, sampleBackdrop: Boolean) {
    val (noBlur) = rememberPreference(com.mochyy.mochymusic.constants.DisableBlurKey, false)
    val glass = if (sampleBackdrop && !noBlur) LocalGlassState.current else null
    Box(modifier.background(OceanNavy)) {
        if (glass != null) {
            GlassPillBackground(glass, blurRadius = { 24f }, tint = OceanNavy.copy(alpha = 0.76f),
                foundationColor = OceanNavy, modifier = Modifier.matchParentSize())
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            OceanPanel.copy(alpha = if (glass != null) .54f else .90f),
            OceanNavy.copy(alpha = if (glass != null) .68f else .90f), OceanNavy,
        ))))
    }
}

@Composable
internal fun OceansWaveProgress(
    player: PlayerConnection,
    mediaId: String,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    linearAccent: Color? = null,
    compactLine: Boolean = false,
) {
    val accent = linearAccent ?: OceanCyan
    val progress by player.progressState.collectAsStateWithLifecycle()
    var pending by remember(mediaId) { mutableStateOf<Float?>(null) }
    val duration by remember(player) { derivedStateOf { progress.duration } }
    val fraction by remember(player, mediaId) {
        derivedStateOf {
            val state = progress
            (pending ?: if (state.duration > 0) state.position.toFloat() / state.duration else 0f).coerceIn(0f, 1f)
        }
    }
    val unplayed = linearAccent?.copy(alpha = .32f) ?: MaterialTheme.colorScheme.outline
    Box(modifier.fillMaxWidth().height(if (expanded) 48.dp else if (compactLine) 20.dp else 28.dp)
        .padding(horizontal = if (expanded) 0.dp else 12.dp), contentAlignment = Alignment.Center) {
        Spacer(Modifier.fillMaxSize().drawWithCache {
            val margin = 10.dp.toPx()
            val width = (size.width - 2 * margin).coerceAtLeast(0f)
            val height = (if (linearAccent != null) 0.dp else if (expanded) 3.5.dp else 1.6.dp).toPx()
            fun y(x: Float): Float = size.height / 2 + sin(x * 14f) * height
            val wave = Path()
            for (i in 0..80) {
                val t = i / 80f
                if (i == 0) wave.moveTo(margin, y(t)) else wave.lineTo(margin + width * t, y(t))
            }
            val line = Stroke(if (expanded) 3.dp.toPx() else 2.dp.toPx())
            onDrawBehind {
                drawPath(wave, unplayed, style = line)
                val x = margin + width * fraction
                clipRect(right = x) { drawPath(wave, accent, style = line) }
                if (duration > 0) {
                    val point = Offset(x, y(fraction))
                    if (pending != null) drawCircle(accent.copy(alpha = .22f), 13.dp.toPx(), point)
                    drawCircle(accent, (if (expanded) 6.dp else 3.5.dp).toPx(), point)
                }
            }
        })
        Slider(
            value = fraction,
            onValueChange = { pending = it },
            onValueChangeFinished = {
                pending?.let { if (duration > 0) player.seekTo((it * duration).toLong()) }
                pending = null
            },
            enabled = duration > 0,
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent, activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent, disabledThumbColor = Color.Transparent,
                disabledActiveTrackColor = Color.Transparent, disabledInactiveTrackColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Progreso de reproducción" },
        )
    }
}

@Composable
internal fun OceanTimestamp(player: PlayerConnection, total: Boolean) {
    val progress by player.progressState.collectAsStateWithLifecycle()
    val seconds by remember(player, total) {
        derivedStateOf { (if (total) progress.duration else progress.position).coerceAtLeast(0L) / 1000L }
    }
    Text(makeTimeString(seconds * 1000L), style = MaterialTheme.typography.labelMedium)
}
