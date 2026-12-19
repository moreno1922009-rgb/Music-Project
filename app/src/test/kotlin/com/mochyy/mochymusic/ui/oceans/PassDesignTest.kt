package com.mochyy.mochymusic.ui.oceans

import org.junit.Assert.assertEquals
import org.junit.Test

class PassDesignTest {
    @Test fun everyFrameAndThemeRoundTrips() {
        for (theme in PassTheme.entries) for (frame in PassFrame.entries) {
            val design = PassDesign(theme, frame)
            assertEquals(design, PassDesign.read(design.value))
        }
    }

    @Test fun missingOrObsoleteSettingsKeepTheOriginalPass() {
        val original = PassDesign(PassTheme.TIDE, PassFrame.ROUND)
        assertEquals(original, PassDesign.read(""))
        assertEquals(original, PassDesign.read("removed|old"))
        assertEquals(original.copy(theme = PassTheme.CORAL), PassDesign.read("CORAL|old"))
    }
}
