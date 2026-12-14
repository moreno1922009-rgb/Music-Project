package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.mochyy.mochymusic.R
import com.mochyy.mochymusic.ui.launch.LaunchGate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private const val IntroMotionMillis = 2400
private const val Impact = .25f

@Composable
internal fun OceansLaunchOverlay(enabled: Boolean, essentialsReady: Boolean) {
    if (!enabled) return
    var visible by rememberSaveable { mutableStateOf(true) }
    if (!visible) return
    val duration = oceansNavigationMillis()
    val progress = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    val ready by rememberUpdatedState(essentialsReady)
    val sound by rememberUpdatedState(rememberOceansWaterSound(R.raw.oceans_launch_drop))
    LaunchedEffect(duration) {
        try {
            if (duration > 0) {
                // The first Compose frame stays opaque underneath Android's splash.
                LaunchGate.awaitSplashGone(1500L)
                var played = false
                progress.animateTo(1f, tween(IntroMotionMillis, easing = LinearEasing)) {
                    // Synchronize with the rendered impact even at a different animation speed.
                    if (!played && value >= Impact) {
                        played = true
                        sound()
                    }
                }
                withTimeoutOrNull(2500L) { snapshotFlow { ready }.first { it } }
                reveal.animateTo(1f, tween(320))
            }
        } finally {
            visible = false
            LaunchGate.skip()
        }
    }
    if (duration == 0) return
    val accent = OceanCyan
    val background = Brush.verticalGradient(listOf(OceanNavy, OceanPanel, OceanNavy))
    Box(Modifier.fillMaxSize().graphicsLayer {
        alpha = 1f - reveal.value
    }.background(background).pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val p = progress.value
            if (p < Impact) {
                val fall = (p / Impact).coerceIn(0f, 1f)
                val center = Offset(size.width / 2, size.height * (.26f + .31f * fall * fall))
                val radius = (4f + 2f * fall).dp.toPx()
                drawLine(accent.copy(alpha = .32f), center - Offset(0f, radius * 3f * fall),
                    center, radius, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawCircle(accent.copy(alpha = .12f), radius * 2.2f, center)
                drawCircle(accent, radius, center)
                drawCircle(androidx.compose.ui.graphics.Color.White, radius * .28f, center - Offset(radius * .3f, radius * .3f))
            }
        }
        OceansWaterRings({ ((progress.value - Impact) / (1f - Impact)).coerceIn(0f, 1f) },
            Offset(.5f, .57f), Modifier.matchParentSize())
        Row(Modifier.graphicsLayer {
            val t = ((progress.value - Impact) / .4f).coerceIn(0f, 1f)
            scaleX = .92f + .08f * t
            scaleY = scaleX
        }, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            OceansWaveMark(Modifier.size(62.dp).graphicsLayer {
                val t = progress.value
                alpha = ((t - .25f) / .18f).coerceIn(0f, 1f)
            })
            val style = MaterialTheme.typography.headlineLarge.copy(fontFamily = FontFamily.Serif)
            Row {
                "Oceans".forEachIndexed { index, letter ->
                    Text(letter.toString(), Modifier.graphicsLayer {
                        val t = progress.value
                        val enter = ((t - (.32f + index * .018f)) / .18f).coerceIn(0f, 1f)
                        alpha = enter
                        translationY = 7.dp.toPx() * (1f - enter)
                    }, color = androidx.compose.ui.graphics.Color.White, style = style)
                }
            }
        }
    }
}
