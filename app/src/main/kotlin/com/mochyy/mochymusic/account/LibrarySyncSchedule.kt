package com.mochyy.mochymusic.account

/** Runs on the library observer's main dispatcher. Local edits bypass the periodic timer. */
internal class LibrarySyncSchedule {
    private var idleTicks = 0
    private var upToDate = false

    fun completed(success: Boolean) {
        upToDate = success
        idleTicks = 0
    }

    fun onTick(solo: Boolean): Boolean {
        if (!solo || !upToDate) return true
        // Recheck even if another installation never appears in Connect.
        return ++idleTicks >= 3
    }

    companion object {
        const val TICK_MS = 90_000L

        fun shouldSyncChange(tables: Set<String>, includeHistory: Boolean): Boolean =
            tables.any { includeHistory || !it.equals("event", ignoreCase = true) }
    }
}
