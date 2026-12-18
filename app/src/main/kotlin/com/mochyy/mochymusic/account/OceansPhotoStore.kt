package com.mochyy.mochymusic.account

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** A private thumbnail per identity. Local profiles and remote projects never share a key. */
internal class OceansPhotoStore(private val directory: File, private val namespace: String) {
    private fun file(userId: String): File {
        require(userId.isNotBlank())
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$namespace\u0000$userId".toByteArray())
        return File(directory, digest.joinToString("") { "%02x".format(it) })
    }

    // Missing = use the provider's picture. Empty = the user explicitly removed it.
    fun read(userId: String): ByteArray? {
        val target = file(userId)
        if (!target.exists()) return null
        if (target.length() > MaxBytes) throw IOException("Invalid thumbnail size")
        return target.readBytes()
    }

    fun replace(userId: String, jpeg: ByteArray?) {
        val target = file(userId)
        require(jpeg == null || jpeg.size in 1..MaxBytes)
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Photo directory unavailable")
        val pending = File.createTempFile("photo-", ".tmp", directory)
        try {
            pending.outputStream().use { stream ->
                if (jpeg != null) stream.write(jpeg)
                stream.fd.sync()
            }
            // Same-directory rename on Android keeps the previous photo intact if writing fails.
            if (!pending.renameTo(target)) throw IOException("Cannot replace photo")
        } finally {
            pending.delete()
        }
    }

    private companion object {
        const val MaxBytes = 1024 * 1024
    }
}
