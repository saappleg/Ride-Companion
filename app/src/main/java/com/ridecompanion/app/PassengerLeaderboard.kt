package com.ridecompanion.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** On-device results shared by the tablet's passenger games. */
object PassengerLeaderboard {
    const val TRIVIA = "trivia"
    const val BRAIN_BREAK = "brain_break"
    const val DIFFERENCES = "differences"
    const val MEMORY_MATCH = "memory_match"
    const val WORD_SCRAMBLE = "word_scramble"
    const val RETENTION_DAYS = 90
    private const val MAX_ENTRIES = 10
    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1_000L

    data class Entry(
        val points: Int,
        val total: Int,
        val elapsedSeconds: Int,
        val achievedAtMillis: Long,
        val playerName: String = "Guest",
    )

    data class Result(val isNewBest: Boolean, val best: Entry)

    fun entries(context: Context, game: String): List<Entry> = read(context, game).sortedWith(orderFor(game))

    /** Clears every passenger game leaderboard. Call only from the driver's PIN-protected controls. */
    fun clearAll(context: Context) {
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(key(TRIVIA))
            .remove(key(BRAIN_BREAK))
            .remove(key(DIFFERENCES))
            .remove(key(MEMORY_MATCH))
            .remove(key(WORD_SCRAMBLE))
            .apply()
    }

    fun record(
        context: Context,
        game: String,
        points: Int,
        total: Int,
        elapsedSeconds: Int,
        playerName: String = "Guest",
    ): Result {
        val current = entries(context, game)
        val entry = Entry(
            points = points.coerceIn(0, total.coerceAtLeast(0)),
            total = total.coerceAtLeast(0),
            elapsedSeconds = elapsedSeconds.coerceAtLeast(0),
            achievedAtMillis = System.currentTimeMillis(),
            playerName = playerName.trim().take(28).ifBlank { "Guest" },
        )
        val previousBest = current.firstOrNull()
        val isNewBest = previousBest == null || if (game == DIFFERENCES) {
            entry.elapsedSeconds < previousBest.elapsedSeconds
        } else {
            entry.points > previousBest.points ||
                (entry.points == previousBest.points && entry.elapsedSeconds < previousBest.elapsedSeconds)
        }
        val updated = (listOf(entry) + current)
            .distinctBy { Triple(it.points, it.total, it.elapsedSeconds) to it.playerName }
            .sortedWith(orderFor(game))
            .take(MAX_ENTRIES)
        write(context, game, updated)
        return Result(isNewBest, updated.first())
    }

    fun wouldQualify(context: Context, game: String, points: Int, total: Int, elapsedSeconds: Int): Boolean {
        val current = entries(context, game)
        if (current.size < MAX_ENTRIES) return true
        val candidate = Entry(points, total, elapsedSeconds, System.currentTimeMillis())
        return orderFor(game).compare(candidate, current.last()) < 0
    }

    private fun orderFor(game: String): Comparator<Entry> = if (game == DIFFERENCES) {
        compareBy<Entry> { it.elapsedSeconds }
            .thenByDescending { it.points }
            .thenByDescending { it.achievedAtMillis }
    } else {
        compareByDescending<Entry> { it.points }
            .thenBy { it.elapsedSeconds }
            .thenByDescending { it.achievedAtMillis }
    }

    private fun read(context: Context, game: String): List<Entry> {
        val raw = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
            .getString(key(game), null) ?: return emptyList()
        val loaded = runCatching {
            val json = JSONArray(raw)
            (0 until json.length()).mapNotNull { index ->
                json.optJSONObject(index)?.let { row ->
                    Entry(
                        points = row.optInt("points").coerceAtLeast(0),
                        total = row.optInt("total").coerceAtLeast(0),
                        elapsedSeconds = row.optInt("elapsedSeconds").coerceAtLeast(0),
                        achievedAtMillis = row.optLong("achievedAtMillis").coerceAtLeast(0),
                        playerName = row.optString("playerName").ifBlank { "Guest" }.take(28),
                    )
                }
            }
        }.getOrDefault(emptyList())
        val now = System.currentTimeMillis()
        val oldestAllowed = now - RETENTION_DAYS * MILLIS_PER_DAY
        val retained = loaded.filter { it.achievedAtMillis in oldestAllowed..now }
        if (retained.size != loaded.size) write(context, game, retained)
        return retained
    }

    private fun write(context: Context, game: String, entries: List<Entry>) {
        val json = JSONArray()
        entries.forEach { entry ->
            json.put(JSONObject()
                .put("points", entry.points)
                .put("total", entry.total)
                .put("elapsedSeconds", entry.elapsedSeconds)
                .put("achievedAtMillis", entry.achievedAtMillis)
                .put("playerName", entry.playerName))
        }
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
            .edit().putString(key(game), json.toString()).apply()
    }

    private fun key(game: String) = "passenger_scores_$game"
}
