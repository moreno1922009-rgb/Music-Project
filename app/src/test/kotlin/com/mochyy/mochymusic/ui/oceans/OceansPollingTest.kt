package com.mochyy.mochymusic.ui.oceans

import org.junit.Assert.assertEquals
import org.junit.Test

class OceansPollingTest {
    @Test fun keepsLiveLatencyAndSlowsIdlePolling() {
        val polling = OceansPolling()
        assertEquals(9_000L, polling.nextDelay(success = true, active = false))
        assertEquals(2_000L, polling.nextDelay(success = true, active = true))
    }

    @Test fun failedAttemptsBackOffAndResetAfterRecovery() {
        val polling = OceansPolling()
        assertEquals(listOf(4L, 8L, 16L, 32L, 60L, 60L),
            List(6) { polling.nextDelay(success = false, active = true) / 1000 })
        assertEquals(2_000L, polling.nextDelay(success = true, active = true))
        assertEquals(4_000L, polling.nextDelay(success = false, active = false))
    }
}
