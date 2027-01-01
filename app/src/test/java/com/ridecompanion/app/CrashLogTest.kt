package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrashLogTest {
    @Test
    fun completeTabletSyncReplacesSavedLog() {
        val incoming = "--- 2027-01-01 10:00:00 ---\nUncaught exception\njava.lang.IllegalStateException: reset"
        assertEquals(incoming, pickTabletLogUpdate("older short log", incoming, complete = true))
        assertNull(pickTabletLogUpdate(incoming, incoming, complete = true))
    }

    @Test
    fun shortenedBluetoothCopyAlreadySavedIsIgnored() {
        val newestEntry = "--- 2027-01-01 10:00:00 ---\nNext-passenger reset failed on the tablet"
        val fullLog = "--- 2027-01-01 09:00:00 ---\nOld failure\n\tat old.\n" + newestEntry +
            "\njava.lang.IllegalStateException\n\tat com.ridecompanion.app.MainActivity.reset(…)"
        assertNull(pickTabletLogUpdate(fullLog, newestEntry, complete = false))
    }

    @Test
    fun shortenedBluetoothCopyAddsNewEntryToSavedLog() {
        val existing = "--- 2027-01-01 09:00:00 ---\nOld failure"
        val incoming = "--- 2027-01-01 10:00:00 ---\nNext-passenger reset failed"
        assertEquals(existing + "\n" + incoming, pickTabletLogUpdate(existing, incoming, complete = false))
        assertEquals(incoming, pickTabletLogUpdate("", incoming, complete = false))
    }

    @Test
    fun blankTabletCopiesAreIgnored() {
        assertNull(pickTabletLogUpdate("saved", "   ", complete = true))
        assertNull(pickTabletLogUpdate("saved", "\n", complete = false))
    }
}
