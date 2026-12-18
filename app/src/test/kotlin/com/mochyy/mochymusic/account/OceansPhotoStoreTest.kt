package com.mochyy.mochymusic.account

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OceansPhotoStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private fun store(namespace: String = "local") = OceansPhotoStore(folder.root, namespace)

    @Test fun differentProfilesKeepTheirPhotosAfterRestart() {
        val a = byteArrayOf(1, 2)
        val b = byteArrayOf(3, 4)
        store().replace("marina", a)
        assertNull(store().read("other"))
        store().replace("other", b)
        assertArrayEquals(a, store().read("marina"))
        assertArrayEquals(b, store().read("other"))
    }

    @Test fun replacingAndRemovingAffectsOnlyTheSelectedProfile() {
        store().replace("a", byteArrayOf(1))
        store().replace("b", byteArrayOf(2))
        store().replace("a", byteArrayOf(3))
        assertArrayEquals(byteArrayOf(3), store().read("a"))
        store().replace("a", null)
        assertArrayEquals(byteArrayOf(), store().read("a"))
        assertArrayEquals(byteArrayOf(2), store().read("b"))
        assertEquals(2, folder.root.listFiles()!!.size)
        store().replace("a", byteArrayOf(4))
        assertArrayEquals(byteArrayOf(4), store().read("a"))
    }

    @Test fun sameIdInAnotherProjectCannotInheritAPictureOrRemoval() {
        store().replace("user", byteArrayOf(7))
        assertNull(store("remote").read("user"))
        store("remote").replace("user", null)
        assertArrayEquals(byteArrayOf(7), store().read("user"))
        assertNull(store("other-project").read("user"))
    }

    @Test fun invalidReplacementPreservesExistingPhoto() {
        store().replace("user", byteArrayOf(9))
        assertThrows(IllegalArgumentException::class.java) { store().replace("user", byteArrayOf()) }
        assertThrows(IllegalArgumentException::class.java) { store().replace("user", ByteArray(1024 * 1024 + 1)) }
        assertArrayEquals(byteArrayOf(9), store().read("user"))
        assertThrows(IllegalArgumentException::class.java) { store().replace(" ", null) }
    }
}
