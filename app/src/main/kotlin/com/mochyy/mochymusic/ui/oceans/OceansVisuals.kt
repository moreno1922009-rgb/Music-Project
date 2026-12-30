package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

// Keep the selected light/dark palette readable: cover colors tint surfaces rather than replacing text colors.
@Composable
internal fun oceanArtworkTint(tone: Color?, base: Color, amount: Float): Color {
    val target = if (tone != null) lerp(base, tone, amount.coerceIn(0f, .48f)) else base
    val displayed by animateColorAsState(target, tween(oceansNavigationMillis()), label = "ocean-artwork-tint")
    return displayed
}

@Composable
internal fun Modifier.oceanGlassCard(shape: RoundedCornerShape = RoundedCornerShape(22.dp)): Modifier {
    val panel = OceanPanel
    val accent = OceanCyan
    return background(Brush.verticalGradient(listOf(lerp(panel, accent, .09f), panel)), shape)
        .border(1.dp, Brush.linearGradient(listOf(accent.copy(alpha = .27f),
            accent.copy(alpha = .06f), accent.copy(alpha = .16f))), shape)
}

@Composable
internal fun oceanHapticClick(onClick: () -> Unit): () -> Unit {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(onClick)
    return remember(haptic) {
        {
            // The platform respects the device's touch-feedback preference.
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            current()
        }
    }
}

@Composable
internal fun Modifier.oceanPress(onClick: () -> Unit, label: String? = null): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val millis = oceansNavigationMillis()
    val scale by animateFloatAsState(if (pressed && millis > 0) .97f else 1f,
        tween(if (millis == 0) 0 else 100), label = "ocean-press")
    val click = oceanHapticClick(onClick)
    return graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(),
            onClickLabel = label, onClick = click)
}
