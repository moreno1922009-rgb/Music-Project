package com.mochyy.mochymusic.account

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.toBitmap
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Decode the picker grant while it is valid. Keep only a small, re-encoded portrait. */
internal suspend fun readOceansPhoto(context: Context, uri: Uri): ByteArray {
    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
    val request = ImageRequest.Builder(context)
        .data(uri)
        .size(768, 768)
        .scale(Scale.FIT)
        .precision(Precision.EXACT)
        .allowHardware(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .diskCachePolicy(CachePolicy.DISABLED)
        .networkCachePolicy(CachePolicy.DISABLED)
        .build()
    val result = context.imageLoader.execute(request) as? SuccessResult
        ?: throw IOException("Unreadable photo")
    val source = result.image.toBitmap()
    val side = minOf(source.width, source.height)
    val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
    val portrait = if (side > 512) Bitmap.createScaledBitmap(square, 512, 512, true) else square
    val bytes = ByteArrayOutputStream()
    if (!portrait.compress(Bitmap.CompressFormat.JPEG, 90, bytes)) throw IOException("Cannot encode photo")
    return bytes.toByteArray()
}
