package com.mochyy.mochymusic.ui.oceans

/** Each foreground session starts fresh. Successful idle polls stay within the device presence window. */
internal class OceansPolling {
    private var failures = 0

    fun nextDelay(success: Boolean, active: Boolean): Long {
        if (success) {
            failures = 0
            return if (active) 2_000L else 9_000L
        }
        failures = (failures + 1).coerceAtMost(5)
        return (4_000L shl (failures - 1)).coerceAtMost(60_000L)
    }
}
