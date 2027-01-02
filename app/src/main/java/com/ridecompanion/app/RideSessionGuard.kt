package com.ridecompanion.app

import android.content.Context

/** Keeps automatic update prompts from interrupting an active passenger ride. */
internal object RideSessionGuard {
    fun isRideSessionActive(
        riderName: String,
        steadlaneActive: Boolean,
        autoResetPending: Boolean,
    ): Boolean = !PassengerName.normalizeFirstName(riderName).isNullOrBlank() ||
        steadlaneActive ||
        autoResetPending

    fun isRideActive(context: Context): Boolean {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val steadlaneActive = SteadlaneRideSupport.decodeJson(
            prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty(),
        ).active
        return isRideSessionActive(
            riderName = prefs.getString("current_rider_name", "").orEmpty(),
            steadlaneActive = steadlaneActive,
            autoResetPending = prefs.getBoolean("auto_reset_pending", false),
        )
    }
}
