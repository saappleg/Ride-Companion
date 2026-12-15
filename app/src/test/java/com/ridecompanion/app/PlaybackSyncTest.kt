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

    @Test fun notificationArtworkRequiresExactMediaIdAndNeverFallsBackToTitle() {
        assertTrue(mediaIdsMatch("recording-a", "recording-a"))
        assertFalse(mediaIdsMatch("recording-a", "recording-b"))
        assertFalse(mediaIdsMatch("recording-a", null))
        assertFalse(mediaIdsMatch("", "recording-a"))
    }

    @Test fun selectionUsesExactMediaIdWhenRecordingsShareATitle() {
        val pending = PendingPlaybackSelection()
        assertTrue(pending.begin("request-remix", "media-remix", baselineRevision = 12))

        // Both items may display the same title; only the selected recording's ID confirms it.
        assertFalse(pending.confirms("request-remix", mediaId = "media-original", revision = 13))
        assertTrue(pending.confirms("request-remix", mediaId = "media-remix", revision = 13))
    }

    @Test fun selectionRejectsSnapshotAtOrBeforeBaselineRevision() {
        val pending = PendingPlaybackSelection()
        assertTrue(pending.begin("request-stale", "media-1", baselineRevision = 20))

        assertFalse(pending.confirms("request-stale", mediaId = "media-1", revision = 19))
        assertFalse(pending.confirms("request-stale", mediaId = "media-1", revision = 20))
        assertTrue(pending.confirms("request-stale", mediaId = "media-1", revision = 21))
    }

    @Test fun selectionConfirmsNewerSnapshotWithExactMediaId() {
        val pending = PendingPlaybackSelection()
        assertTrue(pending.begin("request-success", "media-42", baselineRevision = 4))

        assertTrue(pending.confirms("request-success", mediaId = "media-42", revision = 5))
    }

    @Test fun staleRequestCannotClearOrConfirmReplacementSelection() {
        val pending = PendingPlaybackSelection()
        assertTrue(pending.begin("request-old", "media-old", baselineRevision = 4))
        assertTrue(pending.begin("request-new", "media-new", baselineRevision = 8))

        assertFalse(pending.clear("request-old"))
        assertEquals("request-new", pending.currentRequestId)
        assertFalse(pending.confirms("request-old", mediaId = "media-old", revision = 9))
        assertTrue(pending.confirms("request-new", mediaId = "media-new", revision = 9))
        assertTrue(pending.clear("request-new"))
        assertNull(pending.currentRequestId)
        assertFalse(pending.confirms("request-new", mediaId = "media-new", revision = 10))
    }

    @Test fun playbackCursorRejectsStaleSnapshotsWithoutChangingAcceptedTrack() {
        val cursor = PlaybackCursor()
        assertTrue(cursor.accept(8, 21))
        assertFalse(cursor.accept(8, 20))
        assertFalse(cursor.accept(7, 22))
        assertFalse(cursor.accept(8, 21))

        assertEquals(8L, cursor.currentTrackId())
        assertEquals(21L, cursor.currentRevision())
        assertTrue(cursor.acceptsCover(8))
        assertFalse(cursor.acceptsCover(7))
    }

    @Test fun binaryTransferStartFramePreservesArtworkAndLyricKind() {
        val artwork = BridgeProtocol.parseBinaryTransferStart(
            requireNotNull(BridgeProtocol.binaryTransferStart(47, "playerArtwork")),
        )
        val lyrics = BridgeProtocol.parseBinaryTransferStart(
            requireNotNull(BridgeProtocol.binaryTransferStart(48, "karaoke")),
        )

        assertEquals(47 to "playerArtwork", artwork)
        assertEquals(48 to "karaoke", lyrics)
        assertNull(BridgeProtocol.binaryTransferStart(49, "catalogArtwork"))
        assertNull(BridgeProtocol.parseBinaryTransferStart(byteArrayOf(0x52, 0x43, 1, 0, 47, 1)))
    }
}
