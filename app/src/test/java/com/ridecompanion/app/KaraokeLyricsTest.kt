package com.ridecompanion.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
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
}
