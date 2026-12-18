package com.mochyy.mochymusic.ui.oceans

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.mochyy.mochymusic.R

private val PassMint = Color(0xFF85F7E0)
private val PassIvory = Color(0xFFFFFAED)

@Composable
internal fun OceansPortrait(avatar: Any?, modifier: Modifier, description: String? = null) {
    Box(
        modifier.clip(CircleShape).background(Color(0xFF0B404A)).border(1.dp, PassMint, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val fallback = painterResource(R.drawable.person)
        if (avatar == null) {
            Icon(fallback, description, Modifier.fillMaxSize(.56f), tint = PassMint)
        } else key(avatar) {
            AsyncImage(avatar, description, Modifier.fillMaxSize().padding(1.dp).clip(CircleShape),
                contentScale = ContentScale.Crop, error = fallback)
        }
    }
}

@Composable
internal fun OceansPass(name: String, number: Long?, avatar: Any?) {
    val duration = oceansNavigationMillis()
    val reveal = remember(duration) { Animatable(if (duration == 0) 1f else 0f) }
    LaunchedEffect(reveal) {
        if (duration > 0) reveal.animateTo(1f, tween(duration * 3))
    }
    val serif = remember { FontFamily(Font(R.font.oceans_instrument_serif)) }
    val shape = RoundedCornerShape(19.dp)
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        BoxWithConstraints(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().graphicsLayer {
                alpha = reveal.value
                translationY = (1f - reveal.value) * 18.dp.toPx()
                rotationX = 16f * (1f - reveal.value)
            }.clip(shape).background(Brush.linearGradient(listOf(Color(0xFF003341), Color(0xFF001927),
                Color(0xFF002F39)))).border(1.dp, PassMint, shape).semantics(mergeDescendants = true) {},
        ) {
            val width = maxWidth
            PassWaves(Modifier.matchParentSize()) { reveal.value }
            Row(
                Modifier.fillMaxWidth().heightIn(min = width * .44f)
                    .padding(start = width * .05f, end = width * .115f, top = 16.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 6.dp)) {
                    BasicText(
                        "Oceans", style = TextStyle(color = PassIvory, fontFamily = serif, fontStyle = FontStyle.Italic),
                        autoSize = TextAutoSize.StepBased(24.sp, (width.value * .115f).coerceIn(28f, 54f).sp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(width * .068f))
                    BasicText(
                        name, style = TextStyle(color = PassIvory, fontFamily = serif),
                        autoSize = TextAutoSize.StepBased(17.sp, (width.value * .087f).coerceIn(22f, 40f).sp),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(number?.let { "#" + it.toString().padStart(6, '0') } ?: "Número pendiente",
                        color = PassMint, fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp,
                        fontSize = 14.sp, lineHeight = 19.sp)
                }
                OceansPortrait(avatar, Modifier.size(width * .30f).offset(y = 4.dp))
            }
            Text("PASE", Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 12.dp),
                color = PassMint, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun PassWaves(modifier: Modifier, progress: () -> Float) {
    val path = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val crest = .23f * (1f - progress())
        val halo = Offset(.73f * w, .48f * h)
        drawCircle(Brush.radialGradient(listOf(PassMint.copy(alpha = .23f), Color.Transparent),
            halo, w * .33f), w * .33f, halo)
        val ink = Brush.horizontalGradient(listOf(PassMint.copy(alpha = .36f),
            Color(0xFF51DED5), Color(0xFFB0FFEA), Color(0xFF62F0D4)))
        val stroke = Stroke(.55.dp.toPx())
        repeat(30) { i ->
            val t = i / 29f
            path.reset()
            path.moveTo(0f, h * (.87f + .17f * t))
            path.cubicTo(w * .17f, h * (.71f + .17f * t), w * .22f, h * (1.18f - .04f * t),
                w * .42f, h * (.81f + .14f * t))
            path.cubicTo(w * (.64f + crest), h * (.19f + .50f * t), w * .68f,
                h * (1.43f - .52f * t), w, h * (.30f + .48f * t))
            drawPath(path, ink, alpha = .26f + .48f * t, style = stroke)
        }
    }
}
