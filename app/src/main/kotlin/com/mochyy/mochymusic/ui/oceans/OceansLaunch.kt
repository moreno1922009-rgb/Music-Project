package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.launch.LaunchGate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val IntroMotionMillis = 1900
private const val FillComplete = .62f
private val Assembled = mutableFloatStateOf(1f)
internal val LocalOceansAssembly = staticCompositionLocalOf<FloatState> { Assembled }

@Composable
internal fun Modifier.oceansAssembly(order: Int): Modifier {
    val assembly = LocalOceansAssembly.current
    return graphicsLayer {
        val progress = ((assembly.floatValue - order * .105f) / .48f).coerceIn(0f, 1f)
        val remaining = (1f - progress) * (1f - progress)
        alpha = progress
        translationY = 34.dp.toPx() * remaining
        rotationX = -21f * remaining
        scaleX = 1f - .08f * remaining
        scaleY = scaleX
        cameraDistance = 36.dp.toPx()
    }
}

@Composable
internal fun OceansLaunchOverlay(enabled: Boolean, essentialsReady: Boolean, assembly: MutableFloatState) {
    if (!enabled) return
    var visible by rememberSaveable { mutableStateOf(true) }
    if (!visible) return
    val motion = oceansNavigationMillis() > 0
    val progress = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val ready by rememberUpdatedState(essentialsReady)
    val sound by rememberUpdatedState(rememberOceansWaterSound(R.raw.oceans_launch_drop))
    LaunchedEffect(motion) {
        try {
            if (motion) {
                assembly.floatValue = 0f
                LaunchGate.awaitSplashGone(1500L)
                var played = false
                progress.animateTo(1f, tween(IntroMotionMillis, easing = LinearEasing)) {
                    if (!played && value >= .12f) {
                        played = true
                        sound()
                    }
                }
                withTimeoutOrNull(500L) { snapshotFlow { ready }.first { it } }
                reveal.animateTo(1f, tween(650, easing = LinearEasing)) {
                    assembly.floatValue = value
                }
            }
        } finally {
            assembly.floatValue = 1f
            visible = false
            LaunchGate.skip()
        }
    }
    if (!motion) return
    val sky = Color(0xFFF1FAFB)
    val depth = Color(0xFF103E53)
    val water = remember { listOf(Color(0xFFF1DFB9), Color(0xFF9ACBAE), Color(0xFF62A898), Color(0xFF28766F), depth) }
    Box(Modifier.fillMaxSize().graphicsLayer {
        alpha = 1f - (reveal.value * 2.35f).coerceIn(0f, 1f)
    }.background(sky).pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val fill = FastOutSlowInEasing.transform((progress.value / FillComplete).coerceIn(0f, 1f))
            val level = size.height * (1f - 1.19f * fill)
            val band = size.height * .037f
            for ((index, color) in water.withIndex()) {
                val top = level + band * index
                val tilt = (1f - fill) * size.height * .024f
                val edge = Path().apply {
                    moveTo(0f, top + tilt)
                    cubicTo(size.width * .33f, top + tilt, size.width * .68f, top - tilt, size.width, top - tilt)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(edge, color)
            }
        }
        val titleFont = FontFamily(Font(R.font.oceans_instrument_serif))
        Text("Oceans", Modifier.graphicsLayer {
            val title = ((progress.value - FillComplete) / .23f).coerceIn(0f, 1f)
            alpha = title
            translationY = 10.dp.toPx() * (1f - title)
        }, color = Color(0xFFFFF0D1), style = MaterialTheme.typography.displayLarge.copy(fontFamily = titleFont))
    }
}
