package com.ridecompanion.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KaraokeLyricsTest {
    @Test fun parsesLineAndWordTimingWithSyllableBoundaries() {
        val json = JSONObject(
            """
            {"kind":"karaoke","track":7,"lineIndex":3,"positionMs":1250,"isPlaying":true,"available":true,
             "lines":[{"index":3,"timeMs":1000,"endMs":2200,"text":"hello","words":[
               {"startMs":1000,"endMs":2200,"text":"hello","syllables":[
                 {"startMs":1000,"endMs":1400,"startChar":0,"endChar":2},
                 {"startMs":1800,"endMs":2200,"startChar":2,"endChar":5}]}]}]}
            """.trimIndent(),
        )
        val snapshot = requireNotNull(KaraokeLyrics.parseSegment(json, sampledAtElapsedRealtimeMs = 500L))
        val word = snapshot.lines.single().words.single()

        assertEquals(7L, snapshot.track)
        assertEquals(3, snapshot.activeLineIndex)
        assertEquals(1, word.sungCharacterCount(1200L))
        assertEquals(2, word.sungCharacterCount(1600L))
        assertEquals(4, word.sungCharacterCount(2000L))
        assertEquals(2250L, KaraokeLyrics.estimatePositionMs(snapshot, nowElapsedRealtimeMs = 1500L))
    }

    @Test fun pausesClockAndRejectsMalformedOrWrongKindPayloads() {
        val paused = KaraokeLyrics.parseSegment(
            JSONObject("""{"kind":"karaoke","track":2,"positionMs":900,"isPlaying":false,"available":true}"""),
            sampledAtElapsedRealtimeMs = 10L,
        )
        assertEquals(900L, KaraokeLyrics.estimatePositionMs(requireNotNull(paused), 50_000L))
        assertNull(KaraokeLyrics.parseSegment(JSONObject("""{"kind":"player","track":2}"""), 0L))
        assertTrue(requireNotNull(paused).available)
        assertTrue(KaraokeLyrics.activeLine(paused.lines, 0) == null)
    }

    @Test fun playbackPredictionUsesSpeedAndStopsAfterShortRecoveryWindow() {
        val snapshot = requireNotNull(
            KaraokeLyrics.parseSegment(
                JSONObject("""{"kind":"karaoke","track":4,"positionMs":1000,"isPlaying":true,"playbackSpeed":2.0,"available":true}"""),
                sampledAtElapsedRealtimeMs = 100L,
            ),
        )

        assertEquals(3_000L, KaraokeLyrics.estimatePositionMs(snapshot, nowElapsedRealtimeMs = 1_100L))
        assertEquals(3_400L, KaraokeLyrics.estimatePositionMs(snapshot, nowElapsedRealtimeMs = 9_100L))
    }

    @Test fun driverSyncAdjustmentMovesLyricClockAndStaysWithinSupportedRange() {
        val later = requireNotNull(
            KaraokeLyrics.parseSegment(
                JSONObject("""{"kind":"karaoke","track":5,"positionMs":2000,"isPlaying":false,"syncAdjustmentMs":500,"available":true}"""),
                sampledAtElapsedRealtimeMs = 100L,
            ),
        )
        val earlier = requireNotNull(
            KaraokeLyrics.parseSegment(
                JSONObject("""{"kind":"karaoke","track":5,"positionMs":2000,"isPlaying":false,"syncAdjustmentMs":-500,"available":true}"""),
                sampledAtElapsedRealtimeMs = 100L,
            ),
        )
        val clamped = requireNotNull(
            KaraokeLyrics.parseSegment(
                JSONObject("""{"kind":"karaoke","track":5,"syncAdjustmentMs":5000,"available":true}"""),
                sampledAtElapsedRealtimeMs = 100L,
            ),
        )

        assertEquals(1_500L, KaraokeLyrics.estimatePositionMs(later, 100L))
        assertEquals(2_500L, KaraokeLyrics.estimatePositionMs(earlier, 100L))
        assertEquals(1_500, clamped.syncAdjustmentMs)
    }

    @Test fun activeLyricWindowIsReplayedAtBoundedIntervals() {
        val replay = KaraokeWindowReplayGate(replayIntervalMs = 10_000L)

        assertTrue(replay.shouldSend(lineIndex = 2, nowMs = 1_000L))
        replay.recordSent(lineIndex = 2, nowMs = 1_000L)
        assertFalse(replay.shouldSend(lineIndex = 2, nowMs = 9_000L))
        assertTrue(replay.shouldSend(lineIndex = 3, nowMs = 9_000L))
        replay.recordSent(lineIndex = 3, nowMs = 9_000L)
        assertTrue(replay.shouldSend(lineIndex = 3, nowMs = 19_000L))
    }

    @Test fun activeLyricCanAdvanceFromLocalTimestampsBetweenClockPackets() {
        val lines = listOf(
            KaraokeLine(index = 4, timeMs = 1_000L, endMs = 1_900L, text = "First"),
            KaraokeLine(index = 5, timeMs = 2_000L, endMs = 2_900L, text = "Second"),
            KaraokeLine(index = 6, timeMs = 3_000L, endMs = 3_900L, text = "Third"),
        )

        assertEquals(4, KaraokeLyrics.activeLineIndexAt(lines, 1_800L, fallbackIndex = 4))
        assertEquals(5, KaraokeLyrics.activeLineIndexAt(lines, 2_100L, fallbackIndex = 4))
        assertEquals(6, KaraokeLyrics.activeLineIndexAt(lines, 3_400L, fallbackIndex = 5))
        assertEquals(-1, KaraokeLyrics.activeLineIndexAt(lines, 500L, fallbackIndex = -1))
    }

    @Test fun activeLyricUsesPhoneIndexWhenTimingIsMissing() {
        val lines = listOf(
            KaraokeLine(index = 7, timeMs = 0L, endMs = 0L, text = "First"),
            KaraokeLine(index = 8, timeMs = 0L, endMs = 0L, text = "Second"),
        )

        assertEquals(8, KaraokeLyrics.activeLineIndexAt(lines, 8_000L, fallbackIndex = 8))
    }
}
