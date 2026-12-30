package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.ui.screens.audiolab.LabBars
import com.mochyy.mochymusic.ui.screens.audiolab.rememberLabSpectrum

internal val OceansMiniPlayerStyleKey = stringPreferencesKey("oceans_mini_player_style")

internal enum class OceansMiniPlayerStyle(
    val label: String,
    val description: String,
    val surface: Color,
    val highlight: Color,
    val ink: Color = Color(0xFFF5F8FF),
) {
    Marea("Marea", "La ola marca el avance de la canción", Color(0xFF10272E), Color(0xFF77F3DF)),
    Cristal("Cristal", "Cápsula translúcida con borde violeta", Color(0xFF242342), Color(0xFFD8B0FF)),
    Surco("Surco", "Vinilo en miniatura y mandos cuadrados", Color(0xFFFFE1B5), Color(0xFFA4510A), Color(0xFF3D2718)),
    Abisal("Abisal", "La portada se desvanece sobre negro", Color(0xFF07080B), Color(0xFFAFCAFF)),
    Frecuencia("Frecuencia", "Visualizador junto a los controles", Color(0xFF102B22), Color(0xFF7FFFC1)),
    Compacto("Compacto", "Una línea y un anillo de progreso", Color(0xFF151921), Color(0xFF7CF2D2)),
    ;

    val shape get() = when (this) {
        Cristal, Compacto -> RoundedCornerShape(28.dp)
        Abisal -> RoundedCornerShape(8.dp)
        else -> RoundedCornerShape(16.dp)
    }
}

@Composable
internal fun MiniPlayerFrame(
    style: OceansMiniPlayerStyle,
    modifier: Modifier = Modifier,
    cover: Any? = null,
    content: @Composable () -> Unit,
) {
    val glass = style == OceansMiniPlayerStyle.Cristal
    val colors = if (glass) listOf(lerp(style.surface, style.highlight, .22f),
        style.surface.copy(alpha = .82f), style.surface) else
        listOf(style.surface, lerp(style.surface, style.highlight, .12f), style.surface)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = style.shape,
        color = if (glass) style.surface.copy(alpha = .84f) else style.surface,
        contentColor = style.ink,
        border = BorderStroke(1.dp, style.highlight.copy(alpha = .40f)),
    ) {
        Box(Modifier.fillMaxWidth().background(Brush.horizontalGradient(colors))) {
            if (style == OceansMiniPlayerStyle.Abisal) {
                OceanCover(cover, Modifier.align(Alignment.CenterStart).size(126.dp, 76.dp))
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                    colors = listOf(style.surface.copy(alpha = .18f), style.surface, style.surface),
                    endX = 380f,
                )))
            }
            content()
        }
    }
}

@Composable
internal fun MiniPlayerArtwork(art: Any?, style: OceansMiniPlayerStyle, modifier: Modifier) {
    when (style) {
        OceansMiniPlayerStyle.Surco -> Box(modifier.clip(CircleShape), contentAlignment = Alignment.Center) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color(0xFF171516))
                for (part in 3..7) {
                    drawCircle(Color(0xFF423629), radius = size.minDimension * part / 17f, style = Stroke(1.dp.toPx()))
                }
            }
            OceanCover(art, Modifier.fillMaxSize(.47f).clip(CircleShape))
        }
        OceansMiniPlayerStyle.Compacto -> OceanCover(art, modifier.clip(CircleShape))
        else -> OceanCover(art, modifier)
    }
}

@Composable
internal fun MiniPlayerPlay(
    style: OceansMiniPlayerStyle,
    playing: Boolean,
    onToggle: () -> Unit,
    player: PlayerConnection? = null,
) {
    if (style == OceansMiniPlayerStyle.Compacto && player != null) {
        val progress by player.progressState.collectAsStateWithLifecycle()
        val fraction = if (progress.duration > 0) (progress.position.toFloat() / progress.duration).coerceIn(0f, 1f) else 0f
        val displayed by animateFloatAsState(fraction, tween(oceansNavigationMillis()), label = "mini-player-ring")
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onToggle, modifier = Modifier.fillMaxSize()) {
                Icon(painterResource(if (playing) R.drawable.pause else R.drawable.play),
                    if (playing) "Pausar" else "Reproducir", tint = style.ink)
            }
            Canvas(Modifier.size(40.dp)) {
                drawCircle(style.highlight.copy(alpha = .22f), style = Stroke(2.dp.toPx()))
                drawArc(style.highlight, -90f, displayed * 360f, false,
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    } else {
        val shape = if (style == OceansMiniPlayerStyle.Surco) RoundedCornerShape(10.dp) else CircleShape
        FilledIconButton(onToggle, modifier = Modifier.size(48.dp), shape = shape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (style == OceansMiniPlayerStyle.Abisal) style.ink.copy(alpha = .1f) else style.highlight,
                contentColor = if (style == OceansMiniPlayerStyle.Abisal) style.ink
                    else if (style == OceansMiniPlayerStyle.Surco) Color.White else style.surface,
            )) {
            Icon(painterResource(if (playing) R.drawable.pause else R.drawable.play),
                if (playing) "Pausar" else "Reproducir")
        }
    }
}

@Composable
internal fun MiniPlayerSpectrum(playing: Boolean, accent: Color) {
    val spectrum = rememberLabSpectrum(8)
    val hidden = rememberUpdatedState(!playing || oceansNavigationMillis() == 0)
    LabBars(spectrum, hidden, Modifier.width(38.dp).height(22.dp), color = accent, fill = .56f)
}

@Composable
internal fun MiniPlayerStylePreview(style: OceansMiniPlayerStyle) {
    MiniPlayerFrame(style) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(60.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniPlayerArtwork(null, style, Modifier.size(43.dp))
                Column(Modifier.weight(1f)) {
                    Text("Costa abierta", color = style.ink, style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (style != OceansMiniPlayerStyle.Compacto) Text("Oceans", color = style.ink.copy(alpha = .76f),
                        style = MaterialTheme.typography.labelSmall)
                }
                if (style == OceansMiniPlayerStyle.Frecuencia) {
                    Canvas(Modifier.size(32.dp, 20.dp)) {
                        for (bar in 0..5) {
                            val x = size.width * (bar + .5f) / 6
                            drawLine(style.highlight, androidx.compose.ui.geometry.Offset(x, size.height),
                                androidx.compose.ui.geometry.Offset(x, size.height * kotlin.math.abs(bar - 2.5f) / 3.2f),
                                strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }
                }
                Box(Modifier.size(38.dp).background(style.highlight.copy(alpha = .16f),
                    if (style == OceansMiniPlayerStyle.Surco) RoundedCornerShape(8.dp) else CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.play), null, tint = style.ink, modifier = Modifier.size(20.dp))
                }
            }
            if (style == OceansMiniPlayerStyle.Marea) OceanWave(Modifier.fillMaxWidth().height(13.dp))
            else LinearProgressIndicator(progress = { .46f }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                color = style.highlight, trackColor = style.ink.copy(alpha = .2f))
            Spacer(Modifier.height(6.dp))
        }
    }
}
