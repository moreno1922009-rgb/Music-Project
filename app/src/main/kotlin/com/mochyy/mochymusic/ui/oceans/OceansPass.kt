package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun OceansPass(name: String, number: Long?, avatar: String?) {
    val duration = oceansNavigationMillis()
    val reveal = remember(duration) { Animatable(if (duration == 0) 1f else 0f) }
    LaunchedEffect(reveal) {
        if (duration > 0) reveal.animateTo(1f, tween(duration * 2))
    }
    val accent = Color(0xFF80FFEB)
    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * 22.dp.toPx()
                rotationX = 24f * (1f - reveal.value)
                rotationZ = -5f * (1f - reveal.value)
            }.clip(shape).background(Brush.linearGradient(listOf(OceanDeepInk, OceanCyan, OceanDeepInk)))
                .border(1.dp, accent.copy(alpha = .32f), shape),
        ) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .22f), Color.Transparent),
                    center = Offset(.8f * w, h), radius = w * .58f), radius = w * .58f, center = Offset(.8f * w, h))
                val path = Path()
                repeat(22) { i ->
                    val t = i / 21f
                    path.reset()
                    path.moveTo(0f, h * (.76f + .24f * t))
                    path.cubicTo(w * .34f, h * (.92f - .13f * t), w * (.48f + .22f * reveal.value),
                        h * (.34f + .28f * t), w, h * (.45f + .27f * t))
                    drawPath(path, accent.copy(alpha = .20f + .32f * t), style = Stroke(.8.dp.toPx()))
                }
                drawRect(Brush.horizontalGradient(listOf(OceanDeepInk.copy(alpha = .52f), Color.Transparent)))
            }
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!avatar.isNullOrBlank()) OceanCover(avatar, Modifier.size(34.dp))
                    else OceansWaveMark(Modifier.size(34.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Oceans", Modifier.weight(1f), fontFamily = FontFamily.SansSerif, fontSize = 22.sp, color = Color.White)
                    Text("PASE", style = MaterialTheme.typography.labelMedium, letterSpacing = 2.sp, color = accent)
                }
                Spacer(Modifier.height(54.dp))
                Text(name, color = Color.White, fontFamily = FontFamily.SansSerif, fontSize = 23.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(number?.let { "#" + it.toString().padStart(6, '0') } ?: "Número pendiente",
                    color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
            }
        }
    }
}
