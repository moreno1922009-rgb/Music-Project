package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun OceanHeading(
    title: String,
    eyebrow: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            if (eyebrow != null) OceanKicker(eyebrow)
            Text(title, Modifier.semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
        }
        actions()
    }
}

@Composable
internal fun OceanKicker(text: String) {
    Text(text.uppercase(), color = OceanCyan, style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

// Draw the contours once per size/palette. No frame clock or image download for missing artwork.
@Composable
internal fun OceanArtwork(modifier: Modifier, seed: Int = 0, quiet: Boolean = false) {
    val accent = OceanCyan
    val depth = OceanNavy
    val surface = OceanPanel
    val tone = when (seed.mod(4)) {
        1 -> Color(0xFF7284F6)
        2 -> Color(0xFFF28C82)
        3 -> Color(0xFF24B698)
        else -> accent
    }
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val horizon = Offset(w * .72f, h * .40f)
        val sky = Brush.radialGradient(
            listOf(lerp(surface, tone, if (quiet) .36f else .75f), surface, depth),
            center = horizon, radius = size.maxDimension * .92f,
        )
        val contours = List(16) { i ->
            val t = i / 15f
            Path().apply {
                moveTo(0f, h * (.70f + .32f * t))
                cubicTo(w * .38f, h * (1.12f - .26f * t), w * .63f, h * (.26f + .85f * t),
                    w, h * (.56f + .35f * t))
            }
        }
        val ink = Brush.horizontalGradient(listOf(
            accent.copy(alpha = if (quiet) .035f else .48f),
            Color.White.copy(alpha = if (quiet) .16f else .78f), tone.copy(alpha = .6f)
        ))
        val line = Stroke((size.minDimension * .004f).coerceIn(1f, 1.dp.toPx()))
        onDrawBehind {
            drawRect(sky)
            if (!quiet) drawCircle(lerp(tone, Color.White, .8f), size.minDimension * .105f, horizon)
            contours.forEachIndexed { index, path ->
                drawPath(path, ink, style = line, alpha = 1f - index / 22f)
            }
        }
    })
}

@Composable
internal fun oceanFieldColors() = androidx.compose.material3.TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    unfocusedContainerColor = OceanPanel,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
)
