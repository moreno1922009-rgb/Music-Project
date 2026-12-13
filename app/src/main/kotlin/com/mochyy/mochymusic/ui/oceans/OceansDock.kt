package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.mochyy.mochymusic.constants.AnimationSpeedKey
import com.mochyy.mochymusic.constants.EnableElementBlurAnimatorKey
import com.mochyy.mochymusic.ui.component.GlassPillBackground
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.ui.player.models.TrackInfo
import com.mochyy.mochymusic.ui.player.models.TransportState
import com.mochyy.mochymusic.ui.screens.Screens
import com.mochyy.mochymusic.utils.rememberPreference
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
    val frame = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Box(modifier.fillMaxWidth().clip(frame)) {
        OceansNavigationGlass(Modifier.matchParentSize(), sampleBackdrop = true)
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
        if (showPlayback && player != null) {
            val track by player.uiState.trackInfo.collectAsState()
            val transport by player.uiState.transportState.collectAsState()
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
                        tint = if (track.liked) OceanCyan else Color.White)
                    val progress by player.progressState.collectAsState()
                    Text(makeTimeString(progress.position.coerceAtLeast(0L)), style = MaterialTheme.typography.labelSmall)
                    OceansWaveProgress(player, track.mediaId, Modifier.weight(1.4f))
                    Text(makeTimeString(progress.duration.coerceAtLeast(0L)), style = MaterialTheme.typography.labelSmall)
                }
                if (fullControls) DockButton(R.drawable.shuffle, "Aleatorio", {
                    player.player.shuffleModeEnabled = !transport.shuffleModeEnabled
                }, tint = if (transport.shuffleModeEnabled) OceanCyan else Color.White)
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
                    tint = if (transport.repeatMode == Player.REPEAT_MODE_OFF) Color.White else OceanCyan,
                )
            }
            }
        }
            if (!wide && screens.isNotEmpty()) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.13f))
                val millis = oceansNavigationMillis()
                BoxWithConstraints(Modifier.fillMaxWidth().height(55.dp)) {
                    val span = maxWidth / screens.size
                    val chosen = screens.indexOfFirst { it.route == selectedRoute }
                    val indicator by animateDpAsState(span * chosen.coerceAtLeast(0), tween(millis), label = "oceans-tab-offset")
                    if (chosen >= 0) {
                        val shape = RoundedCornerShape(19.dp)
                        Box(Modifier.offset(x = indicator).width(span).fillMaxHeight().padding(5.dp)
                            .background(Brush.verticalGradient(listOf(OceanCyan.copy(alpha = 0.29f), Color.White.copy(alpha = 0.07f))), shape)
                            .border(1.dp, OceanCyan.copy(alpha = 0.45f), shape))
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
private fun DockTrack(track: TrackInfo, onExpand: () -> Unit, modifier: Modifier, coverMotion: OceansCoverMotion) {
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
        OceanCover(track.thumbnailUrl, Modifier.size(46.dp).onGloballyPositioned(coverMotion::measureDock))
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Text(track.title.ifBlank { "Reproductor" }, style = MaterialTheme.typography.titleSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (track.artist.isNotBlank()) Text(track.artist, color = Color(0xFFA6B9D1),
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun DockPlayPause(transport: TransportState, onClick: () -> Unit) {
    IconButton(onClick, modifier = Modifier.size(48.dp)) {
        Box(Modifier.size(42.dp).background(OceanCyan, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(if (transport.isPlaying) R.drawable.pause else R.drawable.play),
                if (transport.isPlaying) "Pausar" else "Reproducir", tint = OceanNavy, modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
internal fun DockButton(icon: Int, label: String, onClick: () -> Unit, enabled: Boolean = true, tint: Color = Color.White) {
    IconButton(onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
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
    val color by animateColorAsState(if (active) OceanCyan else Color(0xFFA6B9D1), tween(millis), label = "dock-tab")
    val scale by animateFloatAsState(if (active) 1.12f else 1f, tween(millis), label = "dock-icon")
    Column(
        modifier.fillMaxHeight().clickable(onClick = onSelect).semantics { selected = active },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(21.dp).graphicsLayer { scaleX = scale; scaleY = scale })
        Text(label, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun oceansNavigationMillis(): Int {
    val (motion) = rememberPreference(EnableElementBlurAnimatorKey, true)
    val (speed) = rememberPreference(AnimationSpeedKey, 1f)
    val systemMotion = android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled()
    return if (motion && systemMotion) {
        (260 / speed.coerceIn(0.5f, 2f)).toInt()
    } else 0
}

@Composable
internal fun OceansNavigationGlass(modifier: Modifier, sampleBackdrop: Boolean) {
    val glass = if (sampleBackdrop) LocalGlassState.current else null
    Box(modifier.background(OceanNavy)) {
        if (glass != null) {
            GlassPillBackground(glass, blurRadius = { 24f }, tint = OceanNavy.copy(alpha = 0.76f),
                foundationColor = OceanNavy, modifier = Modifier.matchParentSize())
        }
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            OceanCyan.copy(alpha = 0.18f), Color.Transparent, OceanCyan.copy(alpha = 0.06f),
        ))))
    }
}

@Composable
internal fun OceansWaveProgress(player: PlayerConnection, mediaId: String, modifier: Modifier = Modifier) {
    val accent = OceanCyan
    val progress by player.progressState.collectAsState()
    var pending by remember(mediaId) { mutableStateOf<Float?>(null) }
    val duration = progress.duration
    val fraction = (pending ?: if (duration > 0) progress.position.toFloat() / duration else 0f).coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(28.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val margin = 10.dp.toPx()
            val width = (size.width - 2 * margin).coerceAtLeast(0f)
            fun y(x: Float): Float = center.y + sin(x * 14f) * 2.6.dp.toPx()
            val wave = Path()
            for (i in 0..80) {
                val t = i / 80f
                if (i == 0) wave.moveTo(margin, y(t)) else wave.lineTo(margin + width * t, y(t))
            }
            drawPath(wave, Color(0xFF426B84), style = Stroke(1.5.dp.toPx()))
            val x = margin + width * fraction
            clipRect(right = x) { drawPath(wave, accent, style = Stroke(2.dp.toPx())) }
            if (duration > 0) drawCircle(accent, radius = 3.5.dp.toPx(), center = Offset(x, y(fraction)))
        }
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
