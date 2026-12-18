package com.mochyy.mochymusic.account

import java.io.File
import java.io.OutputStream
import java.util.UUID

/** Private to this installation. Publish only a fully encoded image, never the source URI. */
internal class ProfilePhotoStore(private val directory: File) {
    fun file(owner: String): File {
        require(owner.isNotBlank())
        return File(directory, "${UUID.nameUUIDFromBytes(owner.toByteArray())}.jpg")
    }

    fun replace(owner: String, encode: (OutputStream) -> Unit) {
        val target = file(owner)
        check(directory.isDirectory || directory.mkdirs())
        val pending = File.createTempFile("portrait-", ".tmp", directory)
        try {
            pending.outputStream().use(encode)
            check(pending.length() > 0 && pending.renameTo(target))
        } finally {
            pending.delete()
        }
    }

    fun remove(owner: String) {
        val target = file(owner)
        check(!target.exists() || target.delete())
    }
}
