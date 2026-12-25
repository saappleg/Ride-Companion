package com.ridecompanion.app

import org.json.JSONObject

/** Fail closed if a legacy relay cannot guarantee multi-guest room semantics. */
internal object CarJamRelayCapability {
    const val UPGRADE_HEADER = "X-Ride-Companion-Car-Jam"
    private const val VERSION = 1
    private const val MAX_GUESTS = 5

    fun supportsHealth(httpStatus: Int, body: String): Boolean = runCatching {
        if (httpStatus != 200) return@runCatching false
        val response = JSONObject(body)
        val capabilities = response.optJSONObject("capabilities") ?: return@runCatching false
        response.opt("status") == "ok" && capabilities.opt("carJamVersion") == VERSION &&
            capabilities.opt("carJamMaxGuests") == MAX_GUESTS
    }.getOrDefault(false)

    fun supportsUpgrade(header: String?): Boolean = header == VERSION.toString()
}
