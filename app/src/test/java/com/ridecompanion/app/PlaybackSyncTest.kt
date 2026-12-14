package com.ridecompanion.app

import org.junit.Assert.*
import org.junit.Test

class PlaybackSyncTest {
    private val phone = PlaybackSync()
    private val tablet = PlaybackCursor()

    @Test fun rapidSkipsRejectEarlierSongsAndImages() {
        val a = phone.update(listOf("a"), "playing", "artA", false)
        val b = phone.update(listOf("b"), "playing", "artB", false)
        val c = phone.update(listOf("c"), "playing", "", false)
        assertTrue(tablet.accept(a.track, a.revision))
        assertTrue(tablet.accept(c.track, c.revision))
        assertFalse(tablet.accept(b.track, b.revision))
        assertFalse(tablet.acceptsCover(a.track))
        assertFalse(tablet.acceptsCover(b.track))
        assertTrue(tablet.acceptsCover(c.track))
    }

    @Test fun coverMayArriveAfterTitleAndPauseDoesNotResendIt() {
        val first = phone.update(listOf("a"), "playing", "", false)
        assertTrue(first.sendState)
        assertFalse(first.sendCover)
        val next = phone.update(listOf("a"), "playing", "cover", false)
        assertTrue(next.sendCover)
        assertFalse(next.sendState)
        val pause = phone.update(listOf("a"), "paused", "cover", false)
        assertEquals(first.track, pause.track)
        assertTrue(pause.sendState)
        assertFalse(pause.sendCover)
        assertTrue(tablet.accept(pause.track, pause.revision))
        assertFalse(tablet.accept(first.track, first.revision))
    }

    @Test fun reconnectForcesSnapshotAndResetsOldSession() {
        val a = phone.update(listOf("a"), "playing", "image", false)
        tablet.accept(a.track, a.revision)
        val again = phone.update(listOf("a"), "playing", "image", true)
        assertTrue(again.sendState && again.sendCover)
        assertTrue(tablet.accept(again.track, again.revision))
        tablet.reset()
        assertFalse(tablet.acceptsCover(again.track))
        assertTrue(tablet.accept(1, 1))
    }

    @Test fun sameTitleDifferentRecordingAndRepeatHaveDistinctTracks() {
        val a = phone.update(listOf("id1", "Same title"), "playing", "art", false)
        val b = phone.update(listOf("id2", "Same title"), "playing", "art", false)
        val back = phone.update(listOf("id1", "Same title"), "playing", "art", false)
        assertTrue(a.track < b.track && b.track < back.track)
        assertTrue(b.sendState && back.sendState)
    }
}
