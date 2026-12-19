package com.mochyy.mochymusic.core.updater

import org.junit.Assert.*
import org.junit.Test

class PinnedUpdateTest {
    private val repo = "https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project"
    private val sha = "b5f5adead92b7c535e44941454c7391e09f33601"
    private val url = "$repo/$sha/Oceans-Prueba-1.0.0-B1-universal.apk"
    private val pkg = "app.oceans.music.next.fast"

    @Test fun acceptsPublishedLinkOnlyForMatchingVersionAndVariant() {
        val body = "[Descargar APK universal]($url)"
        assertEquals(url, pinnedUpdate(body, "1.0.0-B1", "arm64", pkg))
        assertTrue(ApkVerifier.isAllowedUpdateUrl(url))
        assertNull(pinnedUpdate(body, "1.0.0-B2", "arm64", pkg))
        assertNull(pinnedUpdate(body, "1.0.0-B1", "arm64", "$pkg.debug"))
        assertNull(pinnedUpdate(body.replace("universal", "x86"), "1.0.0-B1", "arm64", pkg))
    }

    @Test fun verifiesTheSelectedReleaseIncludingBetaNumbers() {
        assertTrue(matchesOceansRelease("1.0.0-B2", "1.0.0-B2"))
        assertTrue(matchesOceansRelease("1.0.0", "v1.0.0"))
        assertFalse(matchesOceansRelease("1.0.0-B2", "1.0.0-B2.1"))
        assertFalse(matchesOceansRelease("1.0.0", "1.0.0-B2"))
        assertFalse(matchesOceansRelease("1.0.0-B2", "1.0.0"))
        assertFalse(matchesOceansRelease("1.0.0", null))
        assertFalse(matchesOceansRelease("invalid", "invalid"))
    }

    @Test fun rejectsMutableReferencesAndUnexpectedDestinations() {
        for (bad in listOf(url.replace(sha, "main"), url.replace("Music-Project", "another"),
            url.replace("https:", "http:"), "$url?x=y", "$url#fragment", url.replace(".com/", ".com:8443/"),
            url.replace("raw.", "user@raw."), url.replace(sha, "$sha/.."))) {
            assertFalse(ApkVerifier.isAllowedUpdateUrl(bad))
        }
    }
}
