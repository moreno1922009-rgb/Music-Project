package com.mochyy.mochymusic.ui.oceans

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import androidx.compose.ui.graphics.toArgb
import com.mochyy.mochymusic.discord.GifEncoder
import com.mochyy.mochymusic.discord.SpinningArtwork
import java.io.File
import kotlinx.coroutines.*
import kotlin.math.sin

internal suspend fun shareTogetherCard(context: Context, track: TogetherTrack, theme: PassTheme) {
    val uri = withContext(Dispatchers.Default) {
        val bitmap = Bitmap.createBitmap(480, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val ink = TextPaint(Paint.ANTI_ALIAS_FLAG)
        fun line(text: String, y: Float, size: Float, color: Int) {
            ink.textSize = size
            ink.color = color
            canvas.drawText(TextUtils.ellipsize(text, ink, 416f, TextUtils.TruncateAt.END).toString(), 32f, y, ink)
        }
        val pixels = IntArray(480 * 300)
        val mint = theme.accent.toArgb()
        val sky = Paint().apply {
            shader = RadialGradient(435f, 65f, 400f, theme.glow.toArgb(), theme.night.toArgb(), Shader.TileMode.CLAMP)
        }
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mint
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        fun draw(frame: Int) {
            canvas.drawRect(0f, 0f, 480f, 300f, sky)
            outline.alpha = 120
            canvas.drawRoundRect(8f, 8f, 472f, 292f, 24f, 24f, outline)
            outline.alpha = 56
            repeat(8) { i -> canvas.drawCircle(406f, 48f, 13f + i * 6f, outline) }
            ink.isFakeBoldText = false
            ink.typeface = Typeface.create("serif", Typeface.ITALIC)
            line("Oceans", 56f, 36f, Color.WHITE)
            ink.typeface = Typeface.DEFAULT
            ink.isFakeBoldText = true
            ink.textSize = 13f
            ink.color = mint
            canvas.drawText("T O G E T H E R", 168f, 49f, ink)
            line(track.title, 122f, 36f, Color.WHITE)
            ink.isFakeBoldText = false
            line(track.artist, 160f, 24f, 0xffe9e4f5.toInt())
            ink.color = mint
            repeat(42) { i ->
                val x = 32f + 10f * i
                val h = 14f + 11f * sin(i * .4f - frame * Math.PI / 12).toFloat()
                canvas.drawRoundRect(x, 235f - h, x + 6f, 235f + h, 3f, 3f, ink)
            }
            bitmap.getPixels(pixels, 0, 480, 0, 0, 480, 300)
        }
        draw(0)
        val palette = SpinningArtwork.Palette.of(pixels)
        val encoder = GifEncoder(480, 300, palette.colors)
        repeat(24) { frame ->
            ensureActive()
            draw(frame)
            encoder.addFrame(ByteArray(pixels.size) { palette.indexOf(pixels[it]).toByte() }, 6)
        }
        bitmap.recycle()
        val folder = File(context.cacheDir, "song_share").apply { mkdirs() }
        val file = File(folder, "oceans-${track.id}.gif")
        file.writeBytes(encoder.finish())
        FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
    }
    val share = Intent(Intent.ACTION_SEND).setType("image/gif")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, "${track.title} · ${track.artist}\nhttps://music.youtube.com/watch?v=${track.id}")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(share, "Compartir canción"))
}
