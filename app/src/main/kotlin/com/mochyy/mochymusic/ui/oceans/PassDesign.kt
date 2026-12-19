package com.mochyy.mochymusic.ui.oceans

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mochyy.mochymusic.utils.rememberPreference

internal enum class PassTheme(val label: String, val night: Color, val glow: Color, val accent: Color) {
    TIDE("Marea", Color(0xFF02192A), Color(0xFF07676A), Color(0xFF81FCE1)),
    ORBIT("Órbita", Color(0xFF100F30), Color(0xFF52358E), Color(0xFFDFBDFF)),
    CORAL("Coral", Color(0xFF281330), Color(0xFFA64058), Color(0xFFFFD39F)),
}

internal enum class PassFrame(val label: String, val shape: Shape) {
    ROUND("Círculo", CircleShape),
    SOFT("Suave", RoundedCornerShape(24)),
    ARCH("Arco", RoundedCornerShape(50, 50, 12, 12)),
}

internal data class PassDesign(val theme: PassTheme, val frame: PassFrame) {
    val value get() = "${theme.name}|${frame.name}"

    companion object {
        fun read(value: String) = PassDesign(
            PassTheme.entries.firstOrNull { it.name == value.substringBefore('|') } ?: PassTheme.TIDE,
            PassFrame.entries.firstOrNull { it.name == value.substringAfter('|', "") } ?: PassFrame.ROUND,
        )
    }
}

@Composable
internal fun passPreference(owner: String?) =
    rememberPreference(stringPreferencesKey("oceans_pass_design_${owner ?: "guest"}"), "")

// Shared by the full pass, the three design previews and the owner's Together card.
internal fun Modifier.passArt(theme: PassTheme) = drawWithCache {
    val w = size.width
    val h = size.height
    val center = Offset(w * .76f, h * .5f)
    val sky = Brush.radialGradient(listOf(theme.glow, theme.night), center, w * .76f)
    val light = Brush.radialGradient(listOf(theme.accent.copy(.42f), Color.Transparent), center, w * .37f)
    val shade = Brush.horizontalGradient(listOf(theme.night.copy(.8f), Color.Transparent), endX = w * .69f)
    val waves = List(if (theme == PassTheme.TIDE) 26 else 12) { i ->
        val t = i / 25f
        Path().apply {
            moveTo(-w * .02f, h * (.82f + .27f * t))
            cubicTo(w * .24f, h * (.61f + .43f * t), w * .34f, h * (1.20f - .39f * t),
                w * .55f, h * (.82f + .12f * t))
            cubicTo(w * .76f, h * (.44f + .86f * t), w * .86f, h * (1.14f - .32f * t),
                w * 1.04f, h * (.43f + .33f * t))
        }
    }
    val hairline = Stroke((w / 530f).coerceAtLeast(.8f))
    onDrawBehind {
        drawRect(sky)
        drawRect(light)
        when (theme) {
            PassTheme.ORBIT -> {
                repeat(48) { i ->
                    val star = Offset(w * ((i * 73) % 109) / 109f, h * ((i * 37) % 67) / 67f)
                    drawCircle(Color.White.copy(.28f + .1f * (i % 6)), w * (.0009f + .0006f * (i % 4)), star)
                }
                rotate(-23f, center) {
                    repeat(9) { i ->
                        val radius = w * (.28f + .014f * i)
                        drawOval(theme.accent.copy(if (i == 3) .8f else .24f),
                            center - Offset(radius, radius * .28f), Size(radius * 2, radius * .56f), style = hairline)
                    }
                }
            }
            PassTheme.CORAL -> {
                drawCircle(Brush.verticalGradient(listOf(theme.accent, Color(0xFFFF7C60)), h * .12f, h * .72f),
                    w * .195f, Offset(w * .77f, h * .48f))
                drawRect(theme.night.copy(.65f), Offset(0f, h * .69f), Size(w, h * .31f))
                repeat(9) { i ->
                    val half = w * (.18f - i * .016f)
                    val y = h * (.70f + .032f * i)
                    drawLine(theme.accent.copy(.5f), Offset(w * .77f - half, y),
                        Offset(w * .77f + half, y), hairline.width)
                }
            }
            PassTheme.TIDE -> {
                repeat(4) { i ->
                    drawCircle(theme.accent.copy(.16f - i * .03f), w * (.17f + i * .042f), center, style = hairline)
                }
            }
        }
        if (theme != PassTheme.ORBIT) waves.forEachIndexed { i, path ->
            drawPath(path, theme.accent.copy(if (i % 8 == 0) .82f else .35f), style = hairline)
        }
        drawRect(shade)
    }
}
