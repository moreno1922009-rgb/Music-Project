package com.mochyy.mochymusic.account

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.content.FileProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OceansPhotoTest {
    @Test fun pickerImageIsCroppedToTheCenterAndOriginalIsUnchanged() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val images = File(context.cacheDir, "images").apply { mkdirs() }
        val source = File.createTempFile("portrait-", ".png", images)
        try {
            val bitmap = Bitmap.createBitmap(1280, 960, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.RED)
            Canvas(bitmap).drawRect(160f, 0f, 1120f, 960f, Paint().apply { color = Color.BLUE })
            source.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val original = source.readBytes()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", source)
            val jpeg = runBlocking(Dispatchers.IO) { readOceansPhoto(context, uri) }
            assertArrayEquals(original, source.readBytes())
            val result = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
            assertEquals(512, result.width)
            assertEquals(512, result.height)
            assertTrue(Color.blue(result.getPixel(10, 256)) > 200)
            assertTrue(Color.blue(result.getPixel(501, 256)) > 200)

            source.writeText("invalid image")
            assertThrows(IOException::class.java) {
                runBlocking(Dispatchers.IO) { readOceansPhoto(context, uri) }
            }
        } finally {
            source.delete()
        }
    }
}
