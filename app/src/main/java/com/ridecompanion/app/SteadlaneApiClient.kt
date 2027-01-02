package com.ridecompanion.app

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import kotlin.math.ceil

/**
 * Connects directly to Steadlane (https://steadlane.now) from the driver's phone only.
 * Credentials and tokens stay on the phone and are never sent to the passenger tablet.
 */
internal object SteadlaneApiClient {
    const val STEADLANE_ORIGIN = "https://steadlane.now"
    const val PREF_ACCESS_TOKEN = "steadlane_access_token"
    const val PREF_REFRESH_TOKEN = "steadlane_refresh_token"
    const val PREF_TOKEN_EXPIRES_AT_MS = "steadlane_token_expires_at_ms"
    const val PREF_USER_EMAIL = "steadlane_user_email"
    const val PREF_SUPABASE_URL = "steadlane_supabase_url"
    const val PREF_SUPABASE_KEY = "steadlane_supabase_key"
    const val PREF_LAST_SYNC_STATUS = "steadlane_last_sync_status"
    const val PREF_SHARE_ROOM_ID = "steadlane_share_room_id"
    const val PREF_SHARE_WRITE_TOKEN = "steadlane_share_write_token"
    const val PREF_SHARE_BOOKING_ID = "steadlane_share_booking_id"
    const val PREF_ACTIVE_BOOKING_ID = "steadlane_active_booking_id"
    const val PREF_LAST_RESET_BOOKING_ID = "steadlane_last_reset_booking_id"

    private val SECURE_PREF_KEYS = listOf(
        PREF_ACCESS_TOKEN,
        PREF_REFRESH_TOKEN,
        PREF_SHARE_WRITE_TOKEN,
        PREF_SUPABASE_KEY,
    )
    private val ACTIVE_STATUSES = setOf("assigned", "driver_en_route", "arrived", "in_progress")
    private val random = SecureRandom()

    data class SignInResult(val ok: Boolean, val message: String)

    data class SyncResult(
        val state: SteadlaneRideState,
        val bookingId: String = "",
        val status: String = "",
        val driverName: String = "",
        val riderName: String = "",
        val message: String = "",
    )

    data class SyncApplyResult(val changed: Boolean, val resetForNewSession: Boolean)

    private data class PublicConfig(val supabaseUrl: String, val supabasePublishableKey: String)

    fun isSignedIn(context: Context): Boolean =
        SecureSecretStore.get(context, PREF_REFRESH_TOKEN).orEmpty().isNotBlank()

    fun signedInEmail(context: Context): String {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        return prefs.getString(PREF_USER_EMAIL, "").orEmpty()
    }

    fun signOut(context: Context) {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        revokeShareLinkAsync(context)
        SECURE_PREF_KEYS.forEach { key -> SecureSecretStore.remove(context, key) }
        prefs.edit()
            .remove(PREF_TOKEN_EXPIRES_AT_MS)
            .remove(PREF_USER_EMAIL)
            .remove(PREF_SUPABASE_URL)
            .remove(PREF_LAST_SYNC_STATUS)
            .remove(PREF_SHARE_ROOM_ID)
            .remove(PREF_SHARE_BOOKING_ID)
            .remove(PREF_ACTIVE_BOOKING_ID)
            .remove(PREF_LAST_RESET_BOOKING_ID)
            .apply()
    }

    fun signIn(context: Context, email: String, password: String): SignInResult {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return SignInResult(false, "Enter your Steadlane email and password.")
        }
        val config = fetchPublicConfig(context)
            ?: return SignInResult(false, "Could not reach Steadlane right now. Check your connection.")
        val body = JSONObject()
            .put("email", cleanEmail)
            .put("password", password)
            .toString()
        val response = httpJson(
            url = "${config.supabaseUrl.trimEnd('/')}/auth/v1/token?grant_type=password",
            method = "POST",
            headers = mapOf("apikey" to config.supabasePublishableKey),
            body = body,
        ) ?: return SignInResult(false, "Could not connect to Steadlane sign-in.")
        if (response.first !in 200..299) {
            val detail = runCatching {
                val json = JSONObject(response.second)
                json.optString("error_description").ifBlank { json.optString("msg") }
            }.getOrDefault("")
            return SignInResult(false, detail.ifBlank { "Sign-in failed. Check your Steadlane email and password." })
        }
        return saveAuthResponse(context, cleanEmail, config, response.second)
    }

    fun fetchActiveRide(context: Context, previous: SteadlaneRideState): SyncResult? {
        val token = validAccessToken(context) ?: return null
        val bookingsRes = httpJson(
            url = "$STEADLANE_ORIGIN/api/bookings?limit=20",
            method = "GET",
            headers = mapOf("Authorization" to "Bearer $token"),
        ) ?: return null
        if (bookingsRes.first == 401) {
            return SyncResult(SteadlaneRideState(), message = "Steadlane session expired. Sign in again on your phone.")
        }
        if (bookingsRes.first !in 200..299) return null

        val bookings = runCatching {
            JSONObject(bookingsRes.second).optJSONArray("bookings") ?: JSONArray()
        }.getOrNull() ?: return null

        var activeBooking: JSONObject? = null
        for (i in 0 until bookings.length()) {
            val item = bookings.optJSONObject(i) ?: continue
            val status = item.optString("status")
            if (status in ACTIVE_STATUSES) {
                activeBooking = item
                break
            }
        }
        if (activeBooking == null) {
            return SyncResult(SteadlaneRideState(), message = "No active Steadlane ride right now.")
        }

        val bookingId = activeBooking.optString("id").takeIf(String::isNotBlank) ?: return null
        val status = activeBooking.optString("status").ifBlank { "in_progress" }
        val riderName = PassengerName.normalizeFirstName(
            activeBooking.optString("passenger_name")
                .ifBlank { activeBooking.optString("passengerName") }
                .ifBlank { activeBooking.optString("rider_name") },
        ).orEmpty()
        val destination = activeBooking.optString("dropoff_label")
            .ifBlank { activeBooking.optString("dropoffLabel") }
            .ifBlank { activeBooking.optString("destination") }
            .trim()
            .take(SteadlaneRideSupport.MAX_DESTINATION_CHARS)
        val startedAtMs = parseIsoMillis(activeBooking.optString("pickup_at").ifBlank { activeBooking.optString("pickupAt") })
            .takeIf { it > 0L }
            ?: if (previous.active && previous.startedAtMs > 0L) previous.startedAtMs else System.currentTimeMillis()

        var nextState = SteadlaneRideState(
            active = true,
            trackingUrl = previous.trackingUrl,
            destination = destination.ifBlank { previous.destination },
            etaMinutes = previous.etaMinutes,
            startedAtMs = startedAtMs,
            lastUpdatedAtMs = System.currentTimeMillis(),
            routePoints = if (previous.active) previous.routePoints else emptyList(),
        )
        var driverName = ""

        val trackingRes = httpJson(
            url = "$STEADLANE_ORIGIN/api/bookings/${java.net.URLEncoder.encode(bookingId, "UTF-8")}/tracking",
            method = "GET",
            headers = mapOf("Authorization" to "Bearer $token"),
        )
        if (trackingRes != null && trackingRes.first in 200..299) {
            val tracking = runCatching { JSONObject(trackingRes.second) }.getOrNull()
            if (tracking != null) {
                driverName = tracking.optString("driverName").trim()
                val etaSeconds = tracking.optInt("etaSeconds", -1)
                if (etaSeconds > 0) {
                    nextState = nextState.copy(etaMinutes = ceil(etaSeconds / 60.0).toInt().coerceIn(1, 360))
                }
                val location = tracking.optJSONObject("location")
                if (location != null) {
                    val lat = location.optDouble("latitude", Double.NaN)
                    val lng = location.optDouble("longitude", Double.NaN)
                    if (lat.isFinite() && lng.isFinite()) {
                        nextState = SteadlaneRideSupport.appendPoint(nextState, lat, lng, System.currentTimeMillis())
                    }
                }
            }
        }

        val shareUrl = publishShareLink(context, bookingId, status, driverName, nextState)
        if (!shareUrl.isNullOrBlank()) {
            nextState = nextState.copy(trackingUrl = shareUrl)
        }
        val summary = buildList {
            add("Synced with Steadlane")
            if (riderName.isNotBlank()) add(riderName)
            if (nextState.destination.isNotBlank()) add(nextState.destination)
            if (nextState.etaMinutes > 0) add("ETA ${nextState.etaMinutes} min")
        }.joinToString(" · ")
        return SyncResult(
            state = nextState,
            bookingId = bookingId,
            status = status,
            driverName = driverName,
            riderName = riderName,
            message = summary,
        )
    }

    /** Persists a Steadlane sync result and updates current_rider_name when present. Returns true if tablet state changed. */
    fun applySyncResult(context: Context, result: SyncResult, previousActive: Boolean): Boolean =
        applySyncResultWithEvents(context, result, previousActive).changed

    /**
     * Persists a Steadlane sync result and reports whether the passenger session should be reset.
     * Booking tracking is kept so a finished or replaced booking resets the tablet once.
     */
    fun applySyncResultWithEvents(context: Context, result: SyncResult, previousActive: Boolean): SyncApplyResult {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var changed = false
        val currentName = prefs.getString("current_rider_name", "").orEmpty()
        val nameFromSteadlane = prefs.getBoolean("steadlane_rider_name_active", false)
        val previousBookingId = prefs.getString(PREF_ACTIVE_BOOKING_ID, "").orEmpty().trim()
        val lastResetBookingId = prefs.getString(PREF_LAST_RESET_BOOKING_ID, "").orEmpty().trim()
        val resetForNewSession = shouldResetPassengerSessionForSteadlaneSync(
            resultActive = result.state.active,
            previousActive = previousActive,
            previousBookingId = previousBookingId,
            newBookingId = result.bookingId,
            lastResetBookingId = lastResetBookingId,
        )

        if (result.state.active) {
            val encoded = SteadlaneRideSupport.encodeJson(result.state)
            if (prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "") != encoded) {
                editor.putString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, encoded)
                changed = true
            }
            if (result.riderName.isNotBlank() && result.riderName != currentName) {
                val rev = prefs.getLong("current_rider_name_revision", 0L) + 1L
                editor.putString("current_rider_name", result.riderName)
                    .putLong("current_rider_name_revision", rev)
                    .putBoolean("steadlane_rider_name_active", true)
                changed = true
            }
            val newBookingId = result.bookingId.trim()
            if (newBookingId.isNotBlank()) {
                editor.putString(PREF_ACTIVE_BOOKING_ID, newBookingId)
            }
        } else {
            editor.remove(PREF_ACTIVE_BOOKING_ID)
            if (previousActive) {
                revokeShareLinkAsync(context)
                editor.remove(SteadlaneRideSupport.PREF_STEADLANE_RIDE)
                if (nameFromSteadlane) {
                    val rev = prefs.getLong("current_rider_name_revision", 0L) + 1L
                    editor.putString("current_rider_name", "")
                        .putLong("current_rider_name_revision", rev)
                        .putBoolean("steadlane_rider_name_active", false)
                }
                changed = true
            }
        }
        if (resetForNewSession && previousBookingId.isNotBlank()) {
            editor.putString(PREF_LAST_RESET_BOOKING_ID, previousBookingId)
        }
        if (result.message.isNotBlank()) {
            editor.putString(PREF_LAST_SYNC_STATUS, result.message)
        }
        editor.apply()
        return SyncApplyResult(changed = changed, resetForNewSession = resetForNewSession)
    }

    /** Records that a reset was sent while a Steadlane booking is active, preventing a second reset later. */
    fun markActiveBookingReset(context: Context) {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val activeBookingId = prefs.getString(PREF_ACTIVE_BOOKING_ID, "").orEmpty().trim()
        if (activeBookingId.isNotBlank()) {
            prefs.edit().putString(PREF_LAST_RESET_BOOKING_ID, activeBookingId).apply()
        }
    }

    fun publishShareLink(
        context: Context,
        bookingId: String,
        status: String,
        driverName: String,
        state: SteadlaneRideState,
    ): String? {
        val relayOrigin = BuildConfig.MUSIC_REMOTE_RELAY_URL.trim().trimEnd('/')
        if (relayOrigin.isBlank() || !relayOrigin.startsWith("https://")) return null
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        var roomId = prefs.getString(PREF_SHARE_ROOM_ID, "").orEmpty()
        var writeToken = SecureSecretStore.get(context, PREF_SHARE_WRITE_TOKEN).orEmpty()
        val storedBooking = prefs.getString(PREF_SHARE_BOOKING_ID, "").orEmpty()
        if (roomId.length != 43 || writeToken.length != 43 || (bookingId.isNotBlank() && storedBooking != bookingId)) {
            val newRoomId = randomToken()
            val newWriteToken = randomToken()
            if (!SecureSecretStore.put(context, PREF_SHARE_WRITE_TOKEN, newWriteToken)) return null
            roomId = newRoomId
            writeToken = newWriteToken
            prefs.edit()
                .putString(PREF_SHARE_ROOM_ID, roomId)
                .putString(PREF_SHARE_BOOKING_ID, bookingId)
                .apply()
        }
        val points = JSONArray()
        state.routePoints.takeLast(SteadlaneRideSupport.MAX_ROUTE_POINTS).forEach { pt ->
            points.put(JSONArray().put(pt.lat).put(pt.lng))
        }
        val payload = JSONObject()
            .put("active", state.active)
            .put("status", status.ifBlank { "in_progress" })
            .put("destination", state.destination)
            .put("driverName", driverName)
            .put("etaMinutes", state.etaMinutes)
            .put("startedAtMs", state.startedAtMs)
            .put("routePoints", points)
            .toString()
        val res = httpJson(
            url = "$relayOrigin/share/$roomId",
            method = "PUT",
            headers = mapOf("Authorization" to "Bearer $writeToken"),
            body = payload,
        )
        return if (res != null && res.first in 200..299) "$relayOrigin/follow/$roomId" else null
    }

    fun revokeShareLinkAsync(context: Context) {
        val relayOrigin = BuildConfig.MUSIC_REMOTE_RELAY_URL.trim().trimEnd('/')
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val roomId = prefs.getString(PREF_SHARE_ROOM_ID, "").orEmpty()
        val writeToken = SecureSecretStore.get(context, PREF_SHARE_WRITE_TOKEN).orEmpty()
        SecureSecretStore.remove(context, PREF_SHARE_WRITE_TOKEN)
        prefs.edit()
            .remove(PREF_SHARE_ROOM_ID)
            .remove(PREF_SHARE_BOOKING_ID)
            .apply()
        if (relayOrigin.isBlank() || roomId.length != 43 || writeToken.length != 43) return
        Thread({
            httpJson(
                url = "$relayOrigin/share/$roomId",
                method = "DELETE",
                headers = mapOf("Authorization" to "Bearer $writeToken"),
            )
        }, "steadlane-revoke-share").start()
    }

    private fun validAccessToken(context: Context): String? {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val access = SecureSecretStore.get(context, PREF_ACCESS_TOKEN).orEmpty()
        val expiresAt = prefs.getLong(PREF_TOKEN_EXPIRES_AT_MS, 0L)
        if (access.isNotBlank() && System.currentTimeMillis() + 60_000L < expiresAt) return access
        val refresh = SecureSecretStore.get(context, PREF_REFRESH_TOKEN).orEmpty()
        if (refresh.isBlank()) return null
        val config = fetchPublicConfig(context) ?: return null
        val res = httpJson(
            url = "${config.supabaseUrl.trimEnd('/')}/auth/v1/token?grant_type=refresh_token",
            method = "POST",
            headers = mapOf("apikey" to config.supabasePublishableKey),
            body = JSONObject().put("refresh_token", refresh).toString(),
        ) ?: return null
        if (res.first !in 200..299) return null
        val email = prefs.getString(PREF_USER_EMAIL, "").orEmpty()
        val saved = saveAuthResponse(context, email, config, res.second)
        return if (saved.ok) SecureSecretStore.get(context, PREF_ACCESS_TOKEN).orEmpty().takeIf(String::isNotBlank) else null
    }

    private fun fetchPublicConfig(context: Context): PublicConfig? {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val cachedUrl = prefs.getString(PREF_SUPABASE_URL, "").orEmpty()
        val cachedKey = SecureSecretStore.get(context, PREF_SUPABASE_KEY).orEmpty()
        val res = httpJson("$STEADLANE_ORIGIN/api/config", "GET")
        if (res != null && res.first in 200..299) {
            val json = runCatching { JSONObject(res.second) }.getOrNull()
            val url = json?.optString("supabaseUrl").orEmpty()
            val key = json?.optString("supabasePublishableKey").orEmpty()
            if (url.startsWith("https://") && key.isNotBlank()) {
                prefs.edit().putString(PREF_SUPABASE_URL, url).apply()
                SecureSecretStore.put(context, PREF_SUPABASE_KEY, key)
                return PublicConfig(url, key)
            }
        }
        return if (cachedUrl.startsWith("https://") && cachedKey.isNotBlank()) {
            PublicConfig(cachedUrl, cachedKey)
        } else null
    }

    private fun saveAuthResponse(
        context: Context,
        email: String,
        config: PublicConfig,
        rawJson: String,
    ): SignInResult {
        val json = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return SignInResult(false, "Unexpected response from Steadlane.")
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        val expiresIn = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
        if (access.isBlank() || refresh.isBlank()) {
            return SignInResult(false, "Steadlane did not return a valid session token.")
        }
        val keyStored = SecureSecretStore.put(context, PREF_SUPABASE_KEY, config.supabasePublishableKey)
        val accessStored = keyStored && SecureSecretStore.put(context, PREF_ACCESS_TOKEN, access)
        val refreshStored = accessStored && SecureSecretStore.put(context, PREF_REFRESH_TOKEN, refresh)
        if (!refreshStored) {
            SECURE_PREF_KEYS.forEach { key -> SecureSecretStore.remove(context, key) }
            return SignInResult(false, "Ride Companion couldn't save the Steadlane sign-in securely on this phone.")
        }
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE).edit()
            .putLong(PREF_TOKEN_EXPIRES_AT_MS, System.currentTimeMillis() + expiresIn * 1000L)
            .putString(PREF_USER_EMAIL, email)
            .putString(PREF_SUPABASE_URL, config.supabaseUrl)
            .apply()
        return SignInResult(true, "Connected to Steadlane as $email.")
    }

    private fun randomToken(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun parseIsoMillis(iso: String): Long =
        runCatching { java.time.Instant.parse(iso).toEpochMilli() }.getOrDefault(0L)

    private fun httpJson(
        url: String,
        method: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
    ): Pair<Int, String>? = runCatching {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            headers.forEach { (key, value) -> setRequestProperty(key, value) }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                    writer.write(body)
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to text
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}

/**
 * Decides whether a Steadlane sync should clear the previous passenger session.
 * The last-reset booking id prevents a second reset for the same finished booking.
 */
internal fun shouldResetPassengerSessionForSteadlaneSync(
    resultActive: Boolean,
    previousActive: Boolean,
    previousBookingId: String,
    newBookingId: String,
    lastResetBookingId: String,
): Boolean {
    if (!previousActive) return false
    val previous = previousBookingId.trim()
    if (previous.isBlank()) return false
    if (previous == lastResetBookingId.trim()) return false
    if (!resultActive) return true
    val next = newBookingId.trim()
    return next.isNotBlank() && next != previous
}
