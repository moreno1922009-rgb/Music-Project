package com.mochyy.mochymusic.account

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LibrarySyncConsentTest {
    @get:Rule val directory = TemporaryFolder()

    private fun reopen() = LibrarySyncConsent(directory.root)

    @Test fun existingInstallKeepsItsLinkUntilAnImport() {
        assertFalse(reopen().needsConfirmation())
        reopen().requireAfterImport()
        assertTrue(reopen().needsConfirmation())
    }

    @Test fun interruptionAndRepeatedImportsKeepSyncPaused() {
        reopen().requireAfterImport()
        reopen().requireAfterImport()
        assertTrue(reopen().needsConfirmation())
        assertTrue(reopen().needsConfirmation())
    }

    @Test fun successfulMergeResumesOnlyUntilTheNextImport() {
        reopen().requireAfterImport()
        reopen().recordSuccessfulMerge()
        assertFalse(reopen().needsConfirmation())
        reopen().requireAfterImport()
        assertTrue(reopen().needsConfirmation())
    }
}
