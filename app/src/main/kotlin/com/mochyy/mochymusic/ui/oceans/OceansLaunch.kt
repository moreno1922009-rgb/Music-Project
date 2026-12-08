package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import java.lang.Math.PI
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun OceansLaunchOverlay(enabled: Boolean, essentialsReady: Boolean) {
    if (!enabled) return
    var visible by rememberSaveable { mutableStateOf(true) }
    val ready by rememberUpdatedState(essentialsReady)
    val millis = oceansNavigationMillis()
    LaunchedEffect(Unit) {
        if (!visible) return@LaunchedEffect
        if (millis > 0) delay(350)
        withTimeoutOrNull(1_200) { snapshotFlow { ready }.first { it } }
        visible = false
    }
    AnimatedVisibility(visible, exit = fadeOut(tween(millis))) {
        val phase = if (millis == 0) null else rememberInfiniteTransition(label = "launch-waves")
            .animateFloat(0f, (2 * PI).toFloat(),
                infiniteRepeatable(tween(1550, easing = LinearEasing)), label = "launch-wave-phase")
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(OceanNavy, OceanPanel, OceanNavy)))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                OceanCover(null, Modifier.size(94.dp))
                Text("Oceans", style = MaterialTheme.typography.headlineLarge)
                OceanWave(Modifier.fillMaxWidth().height(100.dp), amplitude = 0.23f) { phase?.value ?: 0f }
            }
        }
    }
}
