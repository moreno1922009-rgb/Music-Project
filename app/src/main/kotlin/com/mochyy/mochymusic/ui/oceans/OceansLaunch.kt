package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.unit.sp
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
private const val Impact = .20f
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
                    if (!played && value >= Impact) {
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
    Box(Modifier.fillMaxSize().graphicsLayer {
        alpha = 1f - FastOutSlowInEasing.transform((reveal.value / .54f).coerceIn(0f, 1f))
    }.background(Color(0xFFF1FAFB)).pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().pearlDive { progress.value })
        Column(
            Modifier.graphicsLayer {
                val enter = progress.value.ease(.49f, .82f)
                alpha = enter * (1f - reveal.value.phase(0f, .32f))
                translationY = 18.dp.toPx() * (1f - enter) - 8.dp.toPx() * reveal.value
                scaleX = .93f + .07f * enter
                scaleY = scaleX
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(56.dp, 34.dp)) {
                for (i in -3..3) {
                    val distance = kotlin.math.abs(i)
                    val start = .52f + distance * .04f
                    val rise = progress.value.ease(start, start + .17f)
                    val settle = progress.value.ease(start + .14f, start + .30f)
                    val x = center.x + i * 7.dp.toPx()
                    val h = (when (distance) {
                        0 -> 12f
                        1 -> 7f
                        2 -> 9f
                        else -> 3f
                    } * rise * (1.18f - .18f * settle)).dp.toPx()
                    drawLine(
                        if (i == 0) Color(0xFFFFE5B4) else Color(0xFF9CF5DC),
                        Offset(x, center.y - h), Offset(x, center.y + h),
                        3.5.dp.toPx(), StrokeCap.Round,
                    )
                }
            }
            BasicText(
                "Oceans",
                autoSize = TextAutoSize.StepBased(24.sp, 74.sp, 2.sp),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = remember { FontFamily(Font(R.font.oceans_instrument_serif)) },
                    color = Color(0xFFFFF4D9),
                    letterSpacing = (-1.5).sp,
                ),
                maxLines = 1,
            )
        }
    }
}

private fun Float.phase(from: Float, to: Float) = ((this - from) / (to - from)).coerceIn(0f, 1f)

private fun Float.ease(from: Float, to: Float) = FastOutSlowInEasing.transform(phase(from, to))

// Cache the shaders at viewport size. Only the clip and particle coordinates change per frame.
private fun Modifier.pearlDive(time: () -> Float) = drawWithCache {
    val w = size.width
    val h = size.height
    val radius = 13.dp.toPx()
    val horizon = h * .76f
    val pearl = Brush.radialGradient(
        listOf(Color.White, Color(0xFF92EFE0), Color(0xFF12778B), Color(0xFF08405D)),
        Offset(-radius * .32f, -radius * .4f), radius * 1.45f,
    )
    val sea = Brush.verticalGradient(
        0f to Color(0xFF1CACA7), .34f to Color(0xFF075668),
        .7f to Color(0xFF062B44), 1f to Color(0xFF061829),
    )
    val light = Brush.radialGradient(
        listOf(Color(0xA6FFF5BD), Color(0x5576FBD8), Color.Transparent),
        Offset(w * .28f, -h * .08f), h * .62f,
    )
    val rays = List(6) { i ->
        val x = w * (.06f + i * .105f)
        val spread = (i - 1.8f) * .14f
        val width = w * (if (i % 2 == 0) .09f else .04f)
        // Limit each shaft to its horizontal extent to avoid six full-screen passes.
        val left = (x - width + minOf(0f, spread * h)).coerceAtLeast(0f)
        val right = (x + width + maxOf(0f, spread * h)).coerceAtMost(w)
        Triple(left, Size(right - left, h), Brush.linearGradient(
            listOf(Color.Transparent, Color(0x19DEFFF1), Color.Transparent),
            Offset(x - width, 0f), Offset(x + width, -2f * width * spread),
        ))
    }
    val surface = Brush.verticalGradient(
        listOf(Color(0xFFFFEAC0), Color(0xFF86F2D9), Color.Transparent),
        endY = h * .105f,
    )
    onDrawBehind {
        val t = time()
        val fall = t.phase(.015f, Impact)
        val fill = t.ease(Impact, .69f)
        val level = horizon - h * .87f * fill
        clipRect(top = level.coerceAtLeast(0f)) {
            drawRect(sea)
            drawRect(light)
            for ((left, bounds, ray) in rays) {
                drawRect(ray, Offset(left, 0f), bounds, alpha = fill)
            }
            translate(0f, level) {
                drawRect(surface, size = Size(w, h * .105f))
            }
            for (i in 0 until 32) {
                val x = w * ((i * 37 + 5) % 101) / 101f
                val y = h * (((i * 67 + 13) % 109) / 100f - t * (.07f + i % 4 * .038f))
                if (y < level || y < 0f || (x in w * .22f..w * .78f && y in h * .36f..h * .64f)) continue
                val r = (.7f + (i % 5) * .52f).dp.toPx()
                drawCircle(Color.White, r, Offset(x, y), alpha = .24f)
                if (i % 5 == 4) drawCircle(Color.White, r, Offset(x, y), .5f, Stroke(.6.dp.toPx()))
            }
        }
        if (t < Impact) {
            val y = center.y + (horizon - center.y - radius) * fall * fall
            translate(center.x, y) {
                drawCircle(pearl, radius, Offset.Zero)
            }
        }
        if (t >= Impact && t < .45f) {
            val impact = t.phase(Impact, .45f)
            val rx = size.minDimension * (.03f + .46f * impact)
            val ry = rx * .21f
            drawOval(Color.White, Offset(center.x - rx, horizon - ry), Size(rx * 2, ry * 2),
                1f - impact, Stroke(1.5.dp.toPx()))
        }
    }
}
