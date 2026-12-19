package com.mochyy.mochymusic.account

import java.io.File

/** A ZIP can come from another person. A prior link is not permission to upload that ZIP. */
internal class LibrarySyncConsent(directory: File) {
    private val pending = File(directory, "oceans-confirm-restored-library")

    fun requireAfterImport() {
        check(pending.createNewFile() || pending.isFile)
    }

    fun needsConfirmation(): Boolean = pending.exists()

    fun recordSuccessfulMerge() {
        check(!pending.exists() || pending.delete())
    }
}
