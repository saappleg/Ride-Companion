package com.ridecompanion.app

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

internal enum class TipMethod(
    val prefKey: String,
    val label: String,
    val hint: String,
) {
    VENMO("driver_tip_venmo", "Venmo", "Add your @handle or venmo.com link."),
    CASHAPP("driver_tip_cashapp", "Cash App", "Add your \$cashtag or cash.app link."),
    ZELLE("driver_tip_zelle", "Zelle", "Add your Zelle email address or phone number."),
    PAYPAL("driver_tip_paypal", "PayPal", "Add your paypal.me/yourname link or handle."),
    OTHER("driver_tip_other", "Other tipping option", "Add Apple Cash, Chime, or any tipping link or note."),
}

internal data class TipOption(
    val method: TipMethod,
    val value: String,
    val qrPayload: String,
)

internal object TippingSupport {
    val allPrefKeys: List<String> = TipMethod.entries.map { it.prefKey }

    fun normalizeQrPayload(method: TipMethod, rawValue: String): String {
        val value = rawValue.trim()
        if (value.isBlank()) return ""
        val lower = value.lowercase()
        if (lower.startsWith("https://") || lower.startsWith("http://")) return value
        return when (method) {
            TipMethod.VENMO -> {
                val handle = value.removePrefix("@").trim()
                if (handle.isNotBlank() && !handle.contains(' ')) "https://venmo.com/u/$handle" else value
            }
            TipMethod.CASHAPP -> {
                val tag = value.removePrefix("\$").trim()
                if (tag.isNotBlank() && !tag.contains(' ')) "https://cash.app/\$$tag" else value
            }
            TipMethod.PAYPAL -> {
                val clean = value.removePrefix("@").trim()
                when {
                    lower.startsWith("paypal.me/") -> "https://$value"
                    clean.isNotBlank() && !clean.contains(' ') && !clean.contains('@') -> "https://paypal.me/$clean"
                    else -> value
                }
            }
            TipMethod.ZELLE, TipMethod.OTHER -> value
        }
    }

    fun configuredOptions(values: Map<String, String>): List<TipOption> =
        TipMethod.entries.mapNotNull { method ->
            val raw = values[method.prefKey].orEmpty().trim()
            if (raw.isBlank()) null
            else TipOption(method, raw, normalizeQrPayload(method, raw))
        }
}

internal data class SteadlaneRoutePoint(val lat: Double, val lng: Double)

internal data class SteadlaneRideState(
    val active: Boolean = false,
    val trackingUrl: String = "",
    val destination: String = "",
    val etaMinutes: Int = 0,
    val startedAtMs: Long = 0L,
    val lastUpdatedAtMs: Long = 0L,
    val routePoints: List<SteadlaneRoutePoint> = emptyList(),
)

internal object SteadlaneRideSupport {
    const val PREF_STEADLANE_RIDE = "steadlane_ride_state_json"
    const val MAX_ROUTE_POINTS = 120
    const val MAX_DESTINATION_CHARS = 80
    const val MAX_TRACKING_URL_CHARS = 320

    fun normalizeTrackingUrl(raw: String): String? {
        val trimmed = raw.trim().take(MAX_TRACKING_URL_CHARS)
        if (trimmed.isBlank()) return null
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (scheme != "https" || host.isBlank() || !host.contains('.')) return null
        return uri.toASCIIString()
    }

    fun isValidTrackingUrl(raw: String): Boolean = normalizeTrackingUrl(raw) != null

    fun formatElapsed(startedAtMs: Long, nowMs: Long): String {
        if (startedAtMs <= 0L || nowMs <= startedAtMs) return "0 min"
        val minutes = ((nowMs - startedAtMs) / 60_000L).coerceAtLeast(1L)
        return "$minutes min"
    }

    fun computeProgress(startedAtMs: Long, etaMinutes: Int, nowMs: Long): Float {
        if (startedAtMs <= 0L || etaMinutes <= 0 || nowMs <= startedAtMs) return 0.1f
        val elapsedMs = (nowMs - startedAtMs).toFloat()
        val totalMs = etaMinutes.coerceIn(1, 360) * 60_000f
        return (elapsedMs / totalMs).coerceIn(0.08f, 0.96f)
    }

    fun appendPoint(state: SteadlaneRideState, lat: Double, lng: Double, nowMs: Long): SteadlaneRideState {
        if (!state.active || !lat.isFinite() || !lng.isFinite()) return state
        if (lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) return state
        val next = (state.routePoints + SteadlaneRoutePoint(lat, lng)).takeLast(MAX_ROUTE_POINTS)
        return state.copy(routePoints = next, lastUpdatedAtMs = nowMs)
    }

    fun encodeJson(state: SteadlaneRideState): String {
        val points = JSONArray()
        state.routePoints.takeLast(MAX_ROUTE_POINTS).forEach { point ->
            points.put(JSONArray().put(point.lat).put(point.lng))
        }
        return JSONObject()
            .put("active", state.active)
            .put("trackingUrl", state.trackingUrl.take(MAX_TRACKING_URL_CHARS))
            .put("destination", state.destination.take(MAX_DESTINATION_CHARS))
            .put("etaMinutes", state.etaMinutes.coerceIn(0, 360))
            .put("startedAtMs", state.startedAtMs.coerceAtLeast(0L))
            .put("lastUpdatedAtMs", state.lastUpdatedAtMs.coerceAtLeast(0L))
            .put("routePoints", points)
            .toString()
    }

    fun decodeJson(raw: String): SteadlaneRideState {
        if (raw.isBlank()) return SteadlaneRideState()
        return runCatching {
            val json = JSONObject(raw)
            if (!json.optBoolean("active", false)) return SteadlaneRideState()
            val url = json.optString("trackingUrl").takeIf { it.isNotBlank() && isValidTrackingUrl(it) }.orEmpty()
            val pointsArray = json.optJSONArray("routePoints")
            val points = buildList {
                if (pointsArray != null) {
                    for (index in 0 until minOf(pointsArray.length(), MAX_ROUTE_POINTS)) {
                        val pair = pointsArray.optJSONArray(index) ?: continue
                        val lat = pair.optDouble(0, Double.NaN)
                        val lng = pair.optDouble(1, Double.NaN)
                        if (lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0) {
                            add(SteadlaneRoutePoint(lat, lng))
                        }
                    }
                }
            }
            SteadlaneRideState(
                active = true,
                trackingUrl = url,
                destination = json.optString("destination").trim().take(MAX_DESTINATION_CHARS),
                etaMinutes = json.optInt("etaMinutes", 0).coerceIn(0, 360),
                startedAtMs = json.optLong("startedAtMs", 0L).coerceAtLeast(0L),
                lastUpdatedAtMs = json.optLong("lastUpdatedAtMs", 0L).coerceAtLeast(0L),
                routePoints = points,
            )
        }.getOrDefault(SteadlaneRideState())
    }
}
