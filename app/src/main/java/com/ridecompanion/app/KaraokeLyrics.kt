package com.ridecompanion.app

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

internal data class KaraokeSyllable(
    val startMs: Long,
    val endMs: Long,
    val startChar: Int,
    val endChar: Int,
)

internal data class KaraokeWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val syllables: List<KaraokeSyllable> = emptyList(),
) {
    fun sungCharacterCount(positionMs: Long): Int {
        if (text.isEmpty() || positionMs <= startMs) return 0
        if (positionMs >= endMs) return text.length
        if (syllables.isEmpty()) {
            val span = (endMs - startMs).coerceAtLeast(1L)
            return (((positionMs - startMs).toFloat() / span) * text.length)
                .roundToInt().coerceIn(0, text.length)
        }
        for (syllable in syllables) {
            if (positionMs < syllable.startMs) return syllable.startChar.coerceIn(0, text.length)
            if (positionMs < syllable.endMs) {
                val span = (syllable.endMs - syllable.startMs).coerceAtLeast(1L)
                val fraction = (positionMs - syllable.startMs).toFloat() / span
                return (syllable.startChar + fraction * (syllable.endChar - syllable.startChar))
                    .roundToInt().coerceIn(0, text.length)
            }
        }
        return text.length
    }
}

internal data class KaraokeLine(
    val index: Int,
    val timeMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<KaraokeWord> = emptyList(),
)

internal data class KaraokeSnapshot(
    val track: Long = -1L,
    val lines: List<KaraokeLine> = emptyList(),
    val activeLineIndex: Int = -1,
    val positionMs: Long = 0L,
    val sampledAtElapsedRealtimeMs: Long = 0L,
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 1f,
    val syncAdjustmentMs: Int = 0,
    val available: Boolean = false,
    val status: String = "",
)

/** Replays a small active lyric window after loss without resending the full timeline. */
internal class KaraokeWindowReplayGate(private val replayIntervalMs: Long) {
    private var lastLineIndex = Int.MIN_VALUE
    private var lastSentAtMs = -1L

    fun shouldSend(lineIndex: Int, nowMs: Long): Boolean =
        lineIndex != lastLineIndex || lastSentAtMs < 0L || nowMs - lastSentAtMs >= replayIntervalMs

    fun recordSent(lineIndex: Int, nowMs: Long) {
        lastLineIndex = lineIndex
        lastSentAtMs = nowMs
    }

    fun reset() {
        lastLineIndex = Int.MIN_VALUE
        lastSentAtMs = -1L
    }
}

internal object KaraokeLyrics {
    fun parseSegment(json: JSONObject, sampledAtElapsedRealtimeMs: Long): KaraokeSnapshot? {
        if (json.optString("kind") != "karaoke") return null
        val track = json.optLong("track", -1L)
        if (track < 0L) return null
        val available = json.optBoolean("available")
        val linesJson = json.optJSONArray("lines") ?: JSONArray()
        val lines = buildList {
            for (index in 0 until linesJson.length()) {
                val line = linesJson.optJSONObject(index) ?: continue
                val lineIndex = line.optInt("index", -1)
                if (lineIndex < 0) continue
                add(
                    KaraokeLine(
                        index = lineIndex,
                        timeMs = line.optLong("timeMs").coerceAtLeast(0L),
                        endMs = line.optLong("endMs").coerceAtLeast(0L),
                        text = line.optString("text").take(MAX_LINE_CHARS),
                        words = parseWords(line.optJSONArray("words")),
                    ),
                )
            }
        }.sortedBy(KaraokeLine::index)
        return KaraokeSnapshot(
            track = track,
            lines = lines,
            activeLineIndex = json.optInt("lineIndex", -1),
            positionMs = json.optLong("positionMs").coerceAtLeast(0L),
            sampledAtElapsedRealtimeMs = sampledAtElapsedRealtimeMs,
            isPlaying = json.optBoolean("isPlaying"),
            playbackSpeed = json.optDouble("playbackSpeed", 1.0).toFloat().takeIf { it.isFinite() }?.coerceIn(0.1f, 8f) ?: 1f,
            syncAdjustmentMs = json.optInt("syncAdjustmentMs", 0).coerceIn(-1_500, 1_500),
            available = available,
            status = json.optString("status").take(MAX_STATUS_CHARS),
        )
    }

    fun estimatePositionMs(snapshot: KaraokeSnapshot, nowElapsedRealtimeMs: Long): Long {
        val elapsed = if (snapshot.isPlaying) {
            (nowElapsedRealtimeMs - snapshot.sampledAtElapsedRealtimeMs)
                .coerceAtLeast(0L)
                .coerceAtMost(MAX_PREDICTION_HORIZON_MS)
        } else 0L
        return (snapshot.positionMs + (elapsed * snapshot.playbackSpeed).toLong() - snapshot.syncAdjustmentMs)
            .coerceAtLeast(0L)
    }

    fun activeLine(lines: List<KaraokeLine>, activeIndex: Int): KaraokeLine? =
        lines.firstOrNull { it.index == activeIndex }

    /** Uses local timestamps between BLE clock updates when the received window has real timing. */
    fun activeLineIndexAt(lines: List<KaraokeLine>, positionMs: Long, fallbackIndex: Int): Int {
        if (lines.size < 2 || lines.map(KaraokeLine::timeMs).distinct().size < 2) return fallbackIndex
        return lines.lastOrNull { it.timeMs <= positionMs }?.index ?: fallbackIndex
    }

    private fun parseWords(wordsJson: JSONArray?): List<KaraokeWord> {
        if (wordsJson == null) return emptyList()
        return buildList {
            for (index in 0 until wordsJson.length()) {
                val word = wordsJson.optJSONObject(index) ?: continue
                val text = word.optString("text").take(MAX_WORD_CHARS)
                if (text.isBlank()) continue
                val syllablesJson = word.optJSONArray("syllables")
                val syllables = buildList {
                    if (syllablesJson != null) for (syllableIndex in 0 until syllablesJson.length()) {
                        val syllable = syllablesJson.optJSONObject(syllableIndex) ?: continue
                        add(
                            KaraokeSyllable(
                                startMs = syllable.optLong("startMs").coerceAtLeast(0L),
                                endMs = syllable.optLong("endMs").coerceAtLeast(0L),
                                startChar = syllable.optInt("startChar").coerceIn(0, text.length),
                                endChar = syllable.optInt("endChar").coerceIn(0, text.length),
                            ),
                        )
                    }
                }
                add(
                    KaraokeWord(
                        startMs = word.optLong("startMs").coerceAtLeast(0L),
                        endMs = word.optLong("endMs").coerceAtLeast(0L),
                        text = text,
                        syllables = syllables,
                    ),
                )
            }
        }.take(MAX_WORDS_PER_LINE)
    }

    private const val MAX_LINE_CHARS = 500
    private const val MAX_WORD_CHARS = 80
    private const val MAX_WORDS_PER_LINE = 64
    private const val MAX_STATUS_CHARS = 180
    private const val MAX_PREDICTION_HORIZON_MS = 1_200L
}
