package com.mochyy.mochymusic.importer.transfer

import org.junit.Assert.*
import org.junit.Test

class TransferPrivacyTest {
    @Test fun accountIdentifiersAndPendingEditsStayOutOfLibraryArchives() {
        for (owner in listOf("profile-A", "profile-B")) {
            for (key in listOf("taste_artists", "taste_genres", "taste_pending", "taste_later", "pass_design")) {
                assertTrue(isAccountSetting("oceans_${key}_$owner"))
            }
        }
        assertFalse(isAccountSetting("oceans_welcome_seen"))
        assertFalse(isAccountSetting("audio_lab"))
    }
}
