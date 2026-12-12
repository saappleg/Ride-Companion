package com.ridecompanion.app

import java.util.Locale

internal object PassengerName {
    private val whitespace = Regex("\\s+")
    private val nameToken = Regex("^[\\p{L}\\p{M}][\\p{L}\\p{M}'’\\-‐‑‒–—]{1,31}$")
    private val nonNameLabels = setOf(
        "accept", "arrive", "cancel", "decline", "dropoff", "drop-off", "lyft", "name",
        "passenger", "pickup", "pick-up", "request", "rider", "trip", "uber",
    )

    /** Returns a plausible first-name token, or null for labels and malformed input. */
    fun normalizeFirstName(value: String): String? {
        val firstToken = value.trim()
            .split(whitespace, limit = 2)
            .firstOrNull()
            .orEmpty()
            .trimEnd(',', '.', '!', '?', ':', ';', '：')
        if (firstToken.length !in 2..32 || !nameToken.matches(firstToken)) return null
        if (firstToken.lowercase(Locale.ROOT) in nonNameLabels) return null
        return firstToken
    }
}
