package com.mochyy.mochymusic.account

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfilePhotoStoreTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun photosSurviveRestartAndRemovalIsScoped() {
        val first = ProfilePhotoStore(folder.root)
        first.replace("a") { it.write(1) }
        first.replace("b") { it.write(2) }
        val reopened = ProfilePhotoStore(folder.root)
        assertEquals(1, reopened.file("a").readBytes().single().toInt())
        reopened.replace("a") { it.write(3) }
        assertEquals(3, reopened.file("a").readBytes().single().toInt())
        reopened.remove("a")
        assertFalse(reopened.file("a").exists())
        assertEquals(2, reopened.file("b").readBytes().single().toInt())
    }

    @Test fun failedEncodingKeepsLastPhotoAndCleansUp() {
        val store = ProfilePhotoStore(folder.root)
        store.replace("a") { it.write(9) }
        assertThrows(IllegalStateException::class.java) {
            store.replace("a") { it.write(5); error("encoding failed") }
        }
        assertEquals(9, store.file("a").readBytes().single().toInt())
        assertEquals(1, folder.root.listFiles()!!.size)
    }

    @Test fun userIdsAreNotPaths() {
        val store = ProfilePhotoStore(folder.root)
        assertEquals(folder.root, store.file("../outside").canonicalFile.parentFile)
        assertThrows(IllegalArgumentException::class.java) { store.file("") }
    }
}
