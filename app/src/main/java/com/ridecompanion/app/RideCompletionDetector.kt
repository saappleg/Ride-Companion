package com.ridecompanion.app

import java.util.Locale
import java.text.Normalizer

/** Matches only explicit ride-end wording. Notification text is examined in memory and never retained. */
internal object RideCompletionDetector {
    val SUPPORTED_PACKAGES = setOf("com.ubercab.driver", "com.lyft.android.driver")

    private const val CROSS_NOTIFICATION_DEBOUNCE_MS = 12_000L
    private val completionNotificationKeys = mutableSetOf<String>()
    private var lastSignalAtElapsedMs: Long? = null

    private val completionPhrases = listOf(
        "your trip is complete",
        "your ride is complete",
        "trip is complete",
        "ride is complete",
        "trip completed",
        "ride completed",
        "you completed your trip",
        "you completed the trip",
        "trip complete",
        "ride complete",
        "tu viaje ha finalizado",
        "su viaje ha finalizado",
        "el viaje ha finalizado",
        "viaje finalizado",
        "tu viaje ha terminado",
        "su viaje ha terminado",
        "el viaje ha terminado",
        "viaje terminado",
        "tu viaje completado",
        "su viaje completado",
        "el viaje completado",
        "viaje completado",
        "viaje concluido"
    ).map { phrase ->
        val pattern = phrase.split(' ').joinToString("\\s+") { Regex.escape(it) }
        Regex("^$pattern(?:$|[\\s.!?,:;—–-])")
    }

    @Synchronized
    fun isCompletionRisingEdge(
        packageName: String,
        notificationKey: String,
        notificationFields: Iterable<CharSequence?>,
        nowElapsedMs: Long,
    ): Boolean {
        if (packageName !in SUPPORTED_PACKAGES) return false
        val stateKey = "$packageName\u0000$notificationKey"
        val fields = notificationFields
            .asSequence()
            .filterNotNull()
            .map {
                Normalizer.normalize(it.toString().lowercase(Locale.ROOT), Normalizer.Form.NFD)
                    .replace(Regex("\\p{Mn}+"), "")
                    .replace(Regex("\\s+"), " ")
                    .trim()
            }
            .toList()

        if (completionPhrases.none { phrase -> fields.any(phrase::containsMatchIn) }) {
            completionNotificationKeys.remove(stateKey)
            return false
        }

        if (!completionNotificationKeys.add(stateKey)) return false
        val previousSignalAt = lastSignalAtElapsedMs
        if (previousSignalAt != null && nowElapsedMs >= previousSignalAt &&
            nowElapsedMs - previousSignalAt < CROSS_NOTIFICATION_DEBOUNCE_MS
        ) return false

        lastSignalAtElapsedMs = nowElapsedMs
        return true
    }

    @Synchronized
    fun clearNotification(packageName: String, notificationKey: String) {
        if (packageName in SUPPORTED_PACKAGES) {
            completionNotificationKeys.remove("$packageName\u0000$notificationKey")
        }
    }
}
