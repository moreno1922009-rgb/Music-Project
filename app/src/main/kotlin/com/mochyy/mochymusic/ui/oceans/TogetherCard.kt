package com.mochyy.mochymusic.ui.oceans

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.mochyy.mochymusic.discord.GifEncoder
import com.mochyy.mochymusic.discord.SpinningArtwork
import java.io.File
import kotlinx.coroutines.*
import kotlin.math.sin

internal suspend fun shareTogetherCard(context: Context, track: TogetherTrack) {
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
        val mint = 0xff67efda.toInt()
        fun draw(frame: Int) {
            canvas.drawColor(0xff092437.toInt())
            ink.isFakeBoldText = true
            line("Oceans   /   Together", 48f, 20f, mint)
            line(track.title, 122f, 36f, Color.WHITE)
            ink.isFakeBoldText = false
            line(track.artist, 160f, 24f, 0xffafd0e3.toInt())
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
