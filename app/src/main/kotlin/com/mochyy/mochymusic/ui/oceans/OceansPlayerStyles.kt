package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mochyy.mochymusic.playback.PlayerConnection
import com.mochyy.mochymusic.ui.screens.audiolab.LabBars
import com.mochyy.mochymusic.ui.screens.audiolab.rememberLabSpectrum
import com.mochyy.mochymusic.utils.makeTimeString

internal val OceansPlayerStyleKey = stringPreferencesKey("oceans_player_style")
internal val OceansLyricStyleKey = stringPreferencesKey("oceans_lyric_style")
internal val OceansShortcutLeftKey = stringPreferencesKey("oceans_shortcut_left")
internal val OceansShortcutRightKey = stringPreferencesKey("oceans_shortcut_right")

internal enum class OceansPlayerStyle(val label: String) {
    Default("Default"), Vintage("Vintage · Surco"), Stage("Escenario"), Pulse("Pulso"),
    Coral("Coral"), Abisal("Abisal"), Frequency("Frecuencia"), Verse("Verso"), Prism("Prisma"),
    ;

    val palette: OceansPalette?
        get() = when (this) {
            Coral -> OceansPalette.Coral
            Vintage -> OceansPalette.Dorado
            Abisal -> OceansPalette.Medianoche
            Frequency -> OceansPalette.Aurora
            Verse -> OceansPalette.Violeta
            Prism -> OceansPalette.Prisma
            else -> null
        }
}

enum class OceansLyricStyle(val label: String) {
    Classic("Clásico"), Karaoke("Karaoke"), Cinema("Cine"), Wave("Ola"),
}

internal enum class OceansShortcut(val label: String) {
    Lyrics("Letras"), Queue("Cola"), AudioLab("Audio Lab"),
}

@Composable
internal fun OceansVinyl(connection: PlayerConnection, artwork: String?, mediaId: String, spinning: Boolean) {
    val progress = connection.progressState.collectAsStateWithLifecycle()
    val accent = OceanCyan
    val panel = OceanPanel
    val angle = remember(mediaId) { Animatable(0f) }
    var pending by remember(mediaId) { mutableStateOf<Float?>(null) }
    LaunchedEffect(angle, spinning) {
        if (!spinning) return@LaunchedEffect
        while (true) {
            angle.animateTo(angle.value + 360f, tween(4000, easing = LinearEasing))
            angle.snapTo(angle.value % 360)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val diameter = minOf(maxWidth * 1.10f, maxHeight * 1.06f)
        val fraction = {
            val data = progress.value
            pending ?: if (data.duration > 0L) (data.position.toFloat() / data.duration).coerceIn(0f, 1f) else 0f
        }
        Box(Modifier.align(Alignment.CenterStart).offset(x = -diameter * .16f).size(diameter), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.value }) {
                drawCircle(Color(0xFF081120))
                repeat(28) { i ->
                    val ring = size.minDimension * (.49f - i * .010f)
                    drawCircle(accent.copy(alpha = .15f), radius = ring, style = Stroke(1.dp.toPx()))
                }
                drawArc(accent.copy(alpha = .30f), -22f, 51f, false, style = Stroke(2.dp.toPx()))
            }
            OceanCover(artwork, Modifier.size(diameter * .44f).clip(CircleShape).graphicsLayer { rotationZ = angle.value })
            Canvas(Modifier.size(12.dp)) { drawCircle(Color(0xFF081120)) }
        }
        Canvas(Modifier.fillMaxSize().pointerInput(mediaId) {
            fun preview(x: Float) { pending = ((.86f - x / size.width) / .36f).coerceIn(0f, 1f) }
            detectDragGestures(
                onDragStart = { if (progress.value.duration > 0) preview(it.x) },
                onDragEnd = {
                    val duration = progress.value.duration
                    pending?.let { if (duration > 0) connection.seekTo((it * duration).toLong()) }
                    pending = null
                },
                onDragCancel = { pending = null },
            ) { change, _ ->
                if (pending != null) {
                    change.consume()
                    preview(change.position.x)
                }
            }
        }) {
            val f = fraction()
            val pivot = Offset(size.width * .93f, size.height * .23f)
            val bend = Offset(size.width * .91f, size.height * .44f)
            val end = Offset(size.width * (.86f - .36f * f), size.height * (.70f + f * .10f))
            drawLine(Color(0xFFA9CDE0), pivot, bend, strokeWidth = 4.dp.toPx())
            drawLine(Color(0xFFA9CDE0), bend, end, strokeWidth = 4.dp.toPx())
            drawCircle(accent, 5.dp.toPx(), end)
            drawCircle(panel, 9.dp.toPx(), pivot)
            drawCircle(accent, 9.dp.toPx(), pivot, style = Stroke(1.dp.toPx()))
        }
        pending?.let { value ->
            Surface(Modifier.align(Alignment.BottomCenter), color = panel, shape = RoundedCornerShape(12.dp)) {
                Text(makeTimeString((value * progress.value.duration.coerceAtLeast(0L)).toLong()), Modifier.padding(10.dp))
            }
        }
    }
}

@Composable
internal fun OceansPulse(artwork: String?, playing: Boolean, spectrumOnly: Boolean = false) {
    val spectrum = rememberLabSpectrum(32)
    val hidden = rememberUpdatedState(!playing)
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        val side = minOf(maxWidth * .70f, maxHeight * .63f)
        if (!spectrumOnly) OceanCover(artwork, Modifier.align(Alignment.TopCenter).size(side).clip(RoundedCornerShape(20.dp)))
        LabBars(spectrum, hidden, Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(if (spectrumOnly) .85f else .30f),
            color = OceanCyan, resolution = .9f, fill = .60f)
    }
}
