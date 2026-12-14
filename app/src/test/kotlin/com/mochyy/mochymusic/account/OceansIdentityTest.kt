package com.mochyy.mochymusic.account

import org.junit.Assert.*
import org.junit.Test

class OceansIdentityTest {
    @Test fun addressLookupIsStableAndSeparated() {
        val id = DemoCredentials.identifier("  Marina@EXAMPLE.org ")
        assertEquals(id, DemoCredentials.identifier("marina@example.org"))
        assertNotEquals(id, DemoCredentials.identifier("lucas@example.org"))
        assertNotEquals("google-demo", id)
    }

    @Test fun passwordIsBoundToTheProfile() {
        val hash = DemoCredentials.hash("ola-de-prueba", "perfil-a")
        assertTrue(DemoCredentials.verify("ola-de-prueba", "perfil-a", hash))
        assertFalse(DemoCredentials.verify("otra-clave", "perfil-a", hash))
        assertFalse(DemoCredentials.verify("ola-de-prueba", "perfil-b", hash))
    }

    @Test fun profilesRequireBothIdentifiersAndAName() {
        assertThrows(IllegalArgumentException::class.java) { OceansIdentity(" ", "Marina", 1) }
        assertThrows(IllegalArgumentException::class.java) { OceansIdentity("id", "", 1) }
        assertThrows(IllegalArgumentException::class.java) { OceansIdentity("id", "Marina", 0) }
    }
}
