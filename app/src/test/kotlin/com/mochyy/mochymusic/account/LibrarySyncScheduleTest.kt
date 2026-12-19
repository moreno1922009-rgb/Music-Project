package com.mochyy.mochymusic.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySyncScheduleTest {
    @Test fun periodicChecksPerHourExcludeStartupAndEdits() {
        fun checks(solo: Boolean): Int {
            val schedule = LibrarySyncSchedule()
            schedule.completed(true)
            return (1..(3_600_000L / LibrarySyncSchedule.TICK_MS).toInt()).count {
                schedule.onTick(solo).also { due -> if (due) schedule.completed(true) }
            }
        }
        assertEquals(13, checks(solo = true))
        assertEquals(40, checks(solo = false))
    }

    @Test fun anotherDeviceOrUnknownPresenceResumesAtTheNextTick() {
        val schedule = LibrarySyncSchedule()
        schedule.completed(true)
        assertFalse(schedule.onTick(solo = true))
        assertTrue(schedule.onTick(solo = false))
    }

    @Test fun failedOrMissingInitialSyncKeepsTheShortRetry() {
        val schedule = LibrarySyncSchedule()
        assertTrue(schedule.onTick(solo = true))
        schedule.completed(false)
        assertTrue(schedule.onTick(solo = true))
        schedule.completed(true)
        assertFalse(schedule.onTick(solo = true))
    }

    @Test fun successfulEditRestartsTheIdleWindow() {
        val schedule = LibrarySyncSchedule()
        schedule.completed(true)
        repeat(2) { assertFalse(schedule.onTick(solo = true)) }
        schedule.completed(true)
        repeat(2) { assertFalse(schedule.onTick(solo = true)) }
        assertTrue(schedule.onTick(solo = true))
    }

    @Test fun disablingHistoryOnlySkipsIsolatedEventNotifications() {
        assertFalse(LibrarySyncSchedule.shouldSyncChange(setOf("event"), false))
        assertFalse(LibrarySyncSchedule.shouldSyncChange(setOf("EVENT"), false))
        assertTrue(LibrarySyncSchedule.shouldSyncChange(setOf("event"), true))
        for (table in listOf("song", "playlist", "playlist_song_map")) {
            assertTrue(LibrarySyncSchedule.shouldSyncChange(setOf(table, "event"), false))
            assertTrue(LibrarySyncSchedule.shouldSyncChange(setOf(table), false))
        }
    }
}
