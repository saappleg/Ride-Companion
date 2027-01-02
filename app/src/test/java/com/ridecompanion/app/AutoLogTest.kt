package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLogTest {
    @Test
    fun identicalConsecutiveLinesCollapseIntoOneSummary() {
        val runs = AutoLogRuns()
        val first = runs.add(1_000L, "ble", "fail: Couldn't send the music request.")
        val second = runs.add(4_000L, "ble", "fail: Couldn't send the music request.")
        val third = runs.add(7_000L, "ble", "fail: Couldn't send the music request.")
        val next = runs.add(8_000L, "ble", "send refreshPlayback")
        assertTrue(first.contains("ble: fail: Couldn't send the music request."))
        assertEquals("", second)
        assertEquals("", third)
        assertTrue(next.contains("repeated 2 more times"))
        assertTrue(next.contains("ble: send refreshPlayback"))
    }

    @Test
    fun differentLinesAreWrittenInOrder() {
        val runs = AutoLogRuns()
        val text = runs.add(1_000L, "net", "open tablet") + runs.add(2_000L, "ble", "connected")
        val lines = text.trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].endsWith("net: open tablet"))
        assertTrue(lines[1].endsWith("ble: connected"))
    }

    @Test
    fun latestAutoLogTextKeepsNewestCompleteLines() {
        val text = "old line\nnew line one\nnew line two\n"
        assertEquals("new line one\nnew line two\n", latestAutoLogText(text, 30))
        assertEquals("new line two\n", latestAutoLogText("old line\nnew line two\n", 14))
        assertEquals("short\n", latestAutoLogText("short\n", 30))
    }

    @Test
    fun endRunWritesTheSummaryOnlyWhenLinesRepeated() {
        val quiet = AutoLogRuns()
        quiet.add(1_000L, "ui", "refresh")
        assertEquals("", quiet.endRun())

        val repeating = AutoLogRuns()
        repeating.add(1_000L, "ui", "refresh")
        repeating.add(2_000L, "ui", "refresh")
        val summary = repeating.endRun()
        assertTrue(summary.contains("repeated 1 more times"))
        assertEquals("", repeating.endRun())
    }
}
