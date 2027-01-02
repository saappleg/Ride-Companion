package com.ridecompanion.app

/** Decides when the tablet shows the full-screen welcome for a new passenger name. */
internal object PassengerWelcome {
    const val PREF_SHOWN_NAME = "rider_welcome_name"
    const val PREF_SHOWN_REVISION = "rider_welcome_revision"

    fun shouldShow(
        riderName: String,
        revision: Long,
        shownName: String,
        shownRevision: Long,
    ): Boolean {
        if (riderName.isBlank()) return false
        // The phone increments this revision for every name entry, including the
        // same name entered again. Older payloads have no revision, so compare names.
        return if (revision >= 0L) revision != shownRevision else riderName != shownName
    }
}
