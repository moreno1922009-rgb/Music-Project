package com.mochyy.mochymusic.account

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap

/** Keep the bounded source in memory only while framing a new portrait. */
internal suspend fun Context.decodePortrait(uri: Uri): Bitmap {
    require(uri.scheme == "content")
    val request = ImageRequest.Builder(this)
        .data(uri)
        .size(1024, 1024)
        .scale(Scale.FIT)
        .allowHardware(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .diskCachePolicy(CachePolicy.DISABLED)
        .build()
    return checkNotNull(imageLoader.execute(request).image).toBitmap()
}

/** Persist only the chosen square, without location, EXIF or the original URI. */
internal fun Bitmap.cropPortrait(crop: PortraitCrop): Bitmap {
    val (x, y, side) = crop.window(width, height)
    val size = minOf(512, side)
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { photo ->
        Canvas(photo).apply {
            drawColor(Color.rgb(8, 39, 53))
            drawBitmap(this@cropPortrait, Rect(x, y, x + side, y + side),
                Rect(0, 0, size, size), Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }
}
