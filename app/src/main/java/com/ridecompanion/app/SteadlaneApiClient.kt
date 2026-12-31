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
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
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

    private const val PREF_GENERATION = "steadlane_sync_generation"
    private const val PREF_ACTIVE_BOOKING = "steadlane_active_booking_id"
    private const val PREF_OBSERVED_BOOKING = "steadlane_observed_booking_id"
    private const val PREF_SUPPRESSED = "steadlane_suppressed_bookings"
    private const val PREF_SUPPRESS_NEXT = "steadlane_suppress_next_snapshot"
    private const val PREF_MANUAL_RIDE = "steadlane_manual_ride"
    private const val PREF_MANUAL_NAME_BOOKING = "steadlane_manual_name_booking"
    private const val PREF_PENDING_REVOKES = "steadlane_pending_share_revokes"
    private const val SHARE_LIFETIME_MS = 6 * 60 * 60 * 1000L
    private val stateLock = Any()
    private val shareWireLock = Any()
    private val authRefreshLock = Any()
    private val shareExecutor = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "steadlane-share").apply { isDaemon = true }
    }
    private var revokeScheduled = false
    private val fetchSequence = AtomicLong()
    private var lastObservedSequence = 0L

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
        val generation: Long = 0L,
        val suppressed: Boolean = false,
        val sequence: Long = 0L,
    )

    private data class PublicConfig(val supabaseUrl: String, val supabasePublishableKey: String)

    fun isSignedIn(context: Context): Boolean {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        return prefs.getString(PREF_REFRESH_TOKEN, "").orEmpty().isNotBlank()
    }

    fun signedInEmail(context: Context): String {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        return prefs.getString(PREF_USER_EMAIL, "").orEmpty()
    }

    fun signOut(context: Context) = synchronized(stateLock) {
        resetRide(context)
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE).edit()
            .remove(PREF_ACCESS_TOKEN)
            .remove(PREF_REFRESH_TOKEN)
            .remove(PREF_TOKEN_EXPIRES_AT_MS)
            .remove(PREF_USER_EMAIL)
            .remove(PREF_LAST_SYNC_STATUS)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)

    fun isCurrentGeneration(context: Context, generation: Long): Boolean = synchronized(stateLock) {
        prefs(context).getLong(PREF_GENERATION, 0L) == generation
    }

    private fun nextGeneration(context: Context): Long {
        val prefs = prefs(context)
        val generation = prefs.getLong(PREF_GENERATION, 0L) + 1L
        prefs.edit().putLong(PREF_GENERATION, generation).apply()
        return generation
    }

    private fun suppressedBookings(context: Context): MutableSet<String> =
        prefs(context).getStringSet(PREF_SUPPRESSED, emptySet()).orEmpty().toMutableSet()

    private fun suppressCurrentBooking(context: Context, editor: android.content.SharedPreferences.Editor) {
        val prefs = prefs(context)
        val suppressed = suppressedBookings(context)
        val known = listOf(PREF_ACTIVE_BOOKING, PREF_OBSERVED_BOOKING)
            .map { prefs.getString(it, "").orEmpty() }.filter(String::isNotBlank)
        suppressed.addAll(known)
        editor.putStringSet(PREF_SUPPRESSED, suppressed)
            .putBoolean(PREF_SUPPRESS_NEXT, known.isEmpty() && isSignedIn(context))
            .remove(PREF_ACTIVE_BOOKING)
            .remove(PREF_OBSERVED_BOOKING)
            .remove(PREF_MANUAL_NAME_BOOKING)
    }

    /** Invalidate in-flight polls and shares before clearing the passenger's ride. */
    fun resetRide(context: Context, clearManualName: Boolean = false) = synchronized(stateLock) {
        val prefs = prefs(context)
        nextGeneration(context)
        queueCurrentShareRevocation(context)
        val editor = prefs.edit()
        suppressCurrentBooking(context, editor)
        val revision = prefs.getLong("current_rider_name_revision", 0L) + 1L
        editor.remove(SteadlaneRideSupport.PREF_STEADLANE_RIDE)
            .remove(PREF_MANUAL_RIDE)
            .remove(PREF_LAST_SYNC_STATUS)
            .putLong("current_rider_name_revision", revision)
        if (clearManualName || prefs.getBoolean("steadlane_rider_name_active", false)) {
            editor.remove("current_rider_name").remove("current_rider_name_manual")
                .putBoolean("steadlane_rider_name_active", false)
        }
        editor.apply()
    }

    fun setManualRiderName(context: Context, name: String): Long = synchronized(stateLock) {
        val prefs = prefs(context)
        val revision = prefs.getLong("current_rider_name_revision", 0L) + 1L
        val booking = prefs.getString(PREF_ACTIVE_BOOKING, "").orEmpty()
            .ifBlank { prefs.getString(PREF_OBSERVED_BOOKING, "").orEmpty() }
        prefs.edit().putString("current_rider_name", name)
            .putLong("current_rider_name_revision", revision)
            .putBoolean("steadlane_rider_name_active", false)
            .putString(PREF_MANUAL_NAME_BOOKING, booking)
            .remove("current_rider_name_manual").apply()
        revision
    }

    fun startManualRide(context: Context, state: SteadlaneRideState): Long = synchronized(stateLock) {
        val generation = nextGeneration(context)
        queueCurrentShareRevocation(context)
        val editor = prefs(context).edit()
        suppressCurrentBooking(context, editor)
        editor.remove(PREF_SUPPRESS_NEXT).putBoolean(PREF_MANUAL_RIDE, true)
            .putString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, SteadlaneRideSupport.encodeJson(state))
            .apply()
        generation
    }

    fun saveManualShareUrl(context: Context, generation: Long, state: SteadlaneRideState, url: String): Boolean =
        synchronized(stateLock) {
            if (!isCurrentGeneration(context, generation) || !prefs(context).getBoolean(PREF_MANUAL_RIDE, false)) {
                return@synchronized false
            }
            prefs(context).edit().putString(
                SteadlaneRideSupport.PREF_STEADLANE_RIDE,
                SteadlaneRideSupport.encodeJson(state.copy(trackingUrl = url)),
            ).apply()
            true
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

    @Suppress("UNUSED_PARAMETER")
    fun fetchActiveRide(context: Context, previous: SteadlaneRideState): SyncResult? {
        val snapshot = synchronized(stateLock) {
            val prefs = prefs(context)
            schedulePendingRevokes(context)
            if (!isSignedIn(context) || prefs.getBoolean(PREF_MANUAL_RIDE, false)) return null
            prefs.getLong(PREF_GENERATION, 0L) to fetchSequence.incrementAndGet()
        }
        val (generation, sequence) = snapshot
        val token = validAccessToken(context, generation) ?: return null
        val driverId = tokenSubject(token) ?: return null
        val bookingsRes = httpJson(
            url = "$STEADLANE_ORIGIN/api/bookings?limit=20",
            method = "GET",
            headers = mapOf("Authorization" to "Bearer $token"),
        ) ?: return null
        if (bookingsRes.first == 401) {
            synchronized(stateLock) {
                if (!isCurrentGeneration(context, generation) || sequence < lastObservedSequence) return null
                lastObservedSequence = sequence
            }
            return SyncResult(
                SteadlaneRideState(), message = "Steadlane session expired. Sign in again on your phone.",
                generation = generation, sequence = sequence,
            )
        }
        if (bookingsRes.first !in 200..299) return null

        val bookings = runCatching { JSONObject(bookingsRes.second).optJSONArray("bookings") }.getOrNull() ?: return null

        val rows = (0 until bookings.length()).mapNotNull { bookings.optJSONObject(it) }
        val activeBooking = synchronized(stateLock) {
            val prefs = prefs(context)
            if (!isCurrentGeneration(context, generation) || sequence < lastObservedSequence) return null
            lastObservedSequence = sequence
            val suppressed = suppressedBookings(context)
            rows.filter { it.optString("status") in setOf("completed", "cancelled") }
                .forEach { suppressed.remove(it.optString("id")) }
            if (prefs.getBoolean(PREF_SUPPRESS_NEXT, false)) {
                rows.filter { it.optString("status") in ACTIVE_STATUSES }
                    .map { it.optString("id") }.filter(String::isNotBlank).forEach(suppressed::add)
                prefs.edit().putBoolean(PREF_SUPPRESS_NEXT, false).apply()
            }
            prefs.edit().putStringSet(PREF_SUPPRESSED, suppressed).apply()
            val selected = selectActiveBooking(rows, suppressed, driverId)
            prefs.edit().also { editor ->
                if (selected == null) editor.remove(PREF_OBSERVED_BOOKING)
                else editor.putString(PREF_OBSERVED_BOOKING, selected.optString("id"))
            }.apply()
            selected
        }
        if (activeBooking == null) {
            return SyncResult(
                SteadlaneRideState(), message = "No new active Steadlane ride right now.",
                generation = generation, sequence = sequence,
            )
        }

        val bookingId = activeBooking.optString("id").takeIf(String::isNotBlank) ?: return null
        val stored = synchronized(stateLock) {
            val prefs = prefs(context)
            if (!isCurrentGeneration(context, generation) || sequence != lastObservedSequence) return null
            if (prefs.getString(PREF_ACTIVE_BOOKING, "") == bookingId) {
                SteadlaneRideSupport.decodeJson(prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty())
            } else {
                SteadlaneRideState()
            }
        }
        val status = activeBooking.optString("status").ifBlank { "in_progress" }
        val riderName = PassengerName.normalizeFirstName(
            text(activeBooking, "passenger_name", "passengerName", "rider_name"),
        ).orEmpty()
        val destination = text(activeBooking, "dropoff_label", "dropoffLabel", "destination_label", "destination")
            .trim()
            .take(SteadlaneRideSupport.MAX_DESTINATION_CHARS)
        val startedAtMs = parseIsoMillis(activeBooking.optString("pickup_at").ifBlank { activeBooking.optString("pickupAt") })
            .takeIf { it > 0L }
            ?: if (stored.active && stored.startedAtMs > 0L) stored.startedAtMs else System.currentTimeMillis()

        var nextState = SteadlaneRideState(
            active = true,
            trackingUrl = stored.trackingUrl,
            destination = destination.ifBlank { stored.destination },
            etaMinutes = stored.etaMinutes,
            startedAtMs = startedAtMs,
            lastUpdatedAtMs = System.currentTimeMillis(),
            routePoints = stored.routePoints,
        )
        var driverName = ""

        val trackingRes = httpJson(
            url = "$STEADLANE_ORIGIN/api/bookings/${java.net.URLEncoder.encode(bookingId, "UTF-8")}/tracking",
            method = "GET",
            headers = mapOf("Authorization" to "Bearer $token"),
        )
        if (trackingRes != null && trackingRes.first in 200..299) {
            val tracking = runCatching { trackingObject(JSONObject(trackingRes.second)) }.getOrNull()
            if (tracking != null) {
                driverName = text(tracking, "driverName")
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

        val shareUrl = publishShareLink(context, bookingId, status, driverName, nextState, generation, sequence)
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
            generation = generation,
            sequence = sequence,
        )
    }

    /** Apply only results from the current ride generation and latest observed poll. */
    @Suppress("UNUSED_PARAMETER")
    fun applySyncResult(context: Context, result: SyncResult, previousActive: Boolean): Boolean = synchronized(stateLock) {
        if (!acceptsResult(result.generation, prefs(context).getLong(PREF_GENERATION, 0L), result.sequence, lastObservedSequence)) {
            return@synchronized false
        }
        val prefs = prefs(context)
        val editor = prefs.edit()
        var changed = false
        val currentName = prefs.getString("current_rider_name", "").orEmpty()
        val nameFromSteadlane = prefs.getBoolean("steadlane_rider_name_active", false)

        if (result.state.active) {
            editor.putString(PREF_ACTIVE_BOOKING, result.bookingId).remove(PREF_MANUAL_RIDE)
            val manualNameForBooking = prefs.getString(PREF_MANUAL_NAME_BOOKING, "").orEmpty()
            val hasManualName = prefs.contains(PREF_MANUAL_NAME_BOOKING)
            val manualForCurrent = hasManualName && (manualNameForBooking.isBlank() || manualNameForBooking == result.bookingId)
            val staleManualName = hasManualName && !manualForCurrent
            if (manualForCurrent) editor.putString(PREF_MANUAL_NAME_BOOKING, result.bookingId)
            if (staleManualName) {
                editor.remove(PREF_MANUAL_NAME_BOOKING)
            }
            val encoded = SteadlaneRideSupport.encodeJson(result.state)
            if (prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "") != encoded) {
                editor.putString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, encoded)
                changed = true
            }
            if (!manualForCurrent &&
                result.riderName.isNotBlank() && (result.riderName != currentName || !nameFromSteadlane)
            ) {
                val rev = prefs.getLong("current_rider_name_revision", 0L) + 1L
                editor.putString("current_rider_name", result.riderName)
                    .putLong("current_rider_name_revision", rev)
                    .putBoolean("steadlane_rider_name_active", true)
                changed = true
            } else if (staleManualName) {
                editor.remove("current_rider_name")
                    .putLong("current_rider_name_revision", prefs.getLong("current_rider_name_revision", 0L) + 1L)
                changed = true
            } else if (result.riderName.isBlank() && nameFromSteadlane) {
                editor.remove("current_rider_name")
                    .putLong("current_rider_name_revision", prefs.getLong("current_rider_name_revision", 0L) + 1L)
                    .putBoolean("steadlane_rider_name_active", false)
                changed = true
            }
        } else if (prefs.getString(PREF_ACTIVE_BOOKING, "").orEmpty().isNotBlank() ||
            SteadlaneRideSupport.decodeJson(prefs.getString(SteadlaneRideSupport.PREF_STEADLANE_RIDE, "").orEmpty()).active
        ) {
            queueCurrentShareRevocation(context)
            editor.remove(SteadlaneRideSupport.PREF_STEADLANE_RIDE).remove(PREF_ACTIVE_BOOKING)
            val manualNameForBooking = prefs.getString(PREF_MANUAL_NAME_BOOKING, "").orEmpty()
            if (nameFromSteadlane || manualNameForBooking.isNotBlank()) {
                val rev = prefs.getLong("current_rider_name_revision", 0L) + 1L
                editor.putString("current_rider_name", "")
                    .putLong("current_rider_name_revision", rev)
                    .putBoolean("steadlane_rider_name_active", false)
                    .remove(PREF_MANUAL_NAME_BOOKING)
            }
            changed = true
        }
        if (result.message.isNotBlank()) {
            editor.putString(PREF_LAST_SYNC_STATUS, result.message)
        }
        editor.apply()
        changed
    }

    fun publishShareLink(
        context: Context,
        bookingId: String,
        status: String,
        driverName: String,
        state: SteadlaneRideState,
        generation: Long,
        sequence: Long = 0L,
    ): String? {
        return synchronized(shareWireLock) {
        val relayOrigin = BuildConfig.MUSIC_REMOTE_RELAY_URL.trim().trimEnd('/')
        if (!relayOrigin.startsWith("https://")) return@synchronized null
        val (roomId, writeToken) = synchronized(stateLock) {
            val prefs = prefs(context)
            if (!isCurrentGeneration(context, generation) ||
                (sequence > 0 && sequence != lastObservedSequence) ||
                (bookingId.isBlank() && !prefs.getBoolean(PREF_MANUAL_RIDE, false))
            ) return null
            var room = prefs.getString(PREF_SHARE_ROOM_ID, "").orEmpty()
            var token = prefs.getString(PREF_SHARE_WRITE_TOKEN, "").orEmpty()
            val storedBooking = prefs.getString(PREF_SHARE_BOOKING_ID, "").orEmpty()
            if (room.length != 43 || token.length != 43 || storedBooking != bookingId) {
                queueCurrentShareRevocation(context)
                room = randomToken()
                token = randomToken()
                prefs.edit().putString(PREF_SHARE_ROOM_ID, room)
                    .putString(PREF_SHARE_WRITE_TOKEN, token)
                    .putString(PREF_SHARE_BOOKING_ID, bookingId).apply()
            }
            room to token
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
        synchronized(stateLock) {
            if (!isCurrentGeneration(context, generation) ||
                (sequence > 0 && sequence != lastObservedSequence) ||
                prefs(context).getString(PREF_SHARE_ROOM_ID, "") != roomId
            ) return null
        }
            if (res != null && res.first in 200..299) "$relayOrigin/follow/$roomId" else null
        }
    }

    /**
     * Save the credentials before clearing them. A failed DELETE (including 404 after a
     * timed-out first PUT) is retried until the relay's six hour share lifetime passes.
     */
    private fun queueCurrentShareRevocation(context: Context) {
        val prefs = prefs(context)
        val room = prefs.getString(PREF_SHARE_ROOM_ID, "").orEmpty()
        val token = prefs.getString(PREF_SHARE_WRITE_TOKEN, "").orEmpty()
        val pending = runCatching { JSONArray(prefs.getString(PREF_PENDING_REVOKES, "[]") ?: "[]") }.getOrElse { JSONArray() }
        if (room.length == 43 && token.length == 43) {
            var alreadyQueued = false
            for (i in 0 until pending.length()) {
                if (pending.optJSONObject(i)?.optString("room") == room) alreadyQueued = true
            }
            if (!alreadyQueued) pending.put(JSONObject().put("room", room).put("token", token)
                .put("until", System.currentTimeMillis() + SHARE_LIFETIME_MS + 60_000L))
        }
        prefs.edit().putString(PREF_PENDING_REVOKES, pending.toString())
            .remove(PREF_SHARE_ROOM_ID).remove(PREF_SHARE_WRITE_TOKEN).remove(PREF_SHARE_BOOKING_ID).apply()
        schedulePendingRevokes(context)
    }

    private fun schedulePendingRevokes(context: Context) {
        if (revokeScheduled || prefs(context).getString(PREF_PENDING_REVOKES, "[]") == "[]") return
        revokeScheduled = true
        val app = context.applicationContext
        shareExecutor.execute { retryPendingRevokes(app) }
    }

    /** Resume persisted revocations even when the driver has signed out. */
    fun resumePendingRevokes(context: Context) = synchronized(stateLock) {
        schedulePendingRevokes(context)
    }

    private fun retryPendingRevokes(context: Context) {
        val origin = BuildConfig.MUSIC_REMOTE_RELAY_URL.trim().trimEnd('/')
        val snapshot = synchronized(stateLock) {
            val raw = prefs(context).getString(PREF_PENDING_REVOKES, "[]").orEmpty()
            runCatching { JSONArray(raw) }.getOrElse { JSONArray() }
        }
        val finished = mutableSetOf<String>()
        for (i in 0 until snapshot.length()) {
            val entry = snapshot.optJSONObject(i) ?: continue
            val room = entry.optString("room")
            val token = entry.optString("token")
            if (room.length != 43 || token.length != 43 || entry.optLong("until") <= System.currentTimeMillis()) {
                finished.add(room)
                continue
            }
            val response = synchronized(shareWireLock) {
                if (!origin.startsWith("https://")) null else httpJson(
                    "$origin/share/$room", "DELETE", mapOf("Authorization" to "Bearer $token"),
                )
            }
            if (response != null && response.first in 200..299) finished.add(room)
        }
        synchronized(stateLock) {
            val prefs = prefs(context)
            val current = runCatching { JSONArray(prefs.getString(PREF_PENDING_REVOKES, "[]") ?: "[]") }.getOrElse { JSONArray() }
            val remaining = JSONArray()
            for (i in 0 until current.length()) {
                val entry = current.optJSONObject(i) ?: continue
                if (entry.optString("room") !in finished) remaining.put(entry)
            }
            prefs.edit().putString(PREF_PENDING_REVOKES, remaining.toString()).apply()
            revokeScheduled = false
            if (remaining.length() > 0) {
                revokeScheduled = true
                shareExecutor.schedule({ retryPendingRevokes(context) }, 60, TimeUnit.SECONDS)
            }
        }
    }

    fun revokeShareLinkAsync(context: Context) = synchronized(stateLock) {
        queueCurrentShareRevocation(context)
    }

    internal fun trackingObject(response: JSONObject): JSONObject =
        response.optJSONObject("tracking") ?: response

    internal fun text(json: JSONObject, vararg keys: String): String =
        keys.firstNotNullOfOrNull { key -> (json.opt(key) as? String)?.trim()?.takeIf(String::isNotBlank) }.orEmpty()

    // The server validates the bearer token. Its subject filters the mixed
    // passenger/driver booking list to rides assigned to this driver.
    internal fun tokenSubject(token: String): String? = runCatching {
        val payload = token.split('.').takeIf { it.size == 3 }?.get(1) ?: return null
        val decoded = java.util.Base64.getUrlDecoder().decode(payload).toString(StandardCharsets.UTF_8)
        text(JSONObject(decoded), "sub").takeIf(String::isNotBlank)
    }.getOrNull()

    internal fun selectActiveBooking(rows: List<JSONObject>, suppressed: Set<String>, driverId: String): JSONObject? =
        rows.filter {
            it.optString("status") in ACTIVE_STATUSES &&
                text(it, "assigned_driver_id") == driverId &&
                text(it, "id").isNotBlank() && text(it, "id") !in suppressed
        }.minByOrNull { listOf("in_progress", "arrived", "driver_en_route", "assigned").indexOf(it.optString("status")) }

    internal fun acceptsResult(generation: Long, currentGeneration: Long, sequence: Long, latestSequence: Long): Boolean =
        generation == currentGeneration && sequence >= latestSequence

    private fun validAccessToken(context: Context, generation: Long): String? = synchronized(authRefreshLock) {
        val prefs = prefs(context)
        if (!isCurrentGeneration(context, generation) || !isSignedIn(context)) return@synchronized null
        val access = prefs.getString(PREF_ACCESS_TOKEN, "").orEmpty()
        val expiresAt = prefs.getLong(PREF_TOKEN_EXPIRES_AT_MS, 0L)
        if (access.isNotBlank() && System.currentTimeMillis() + 60_000L < expiresAt) return@synchronized access
        val refresh = prefs.getString(PREF_REFRESH_TOKEN, "").orEmpty()
        if (refresh.isBlank()) return@synchronized null
        val config = fetchPublicConfig(context) ?: return@synchronized null
        val res = httpJson(
            url = "${config.supabaseUrl.trimEnd('/')}/auth/v1/token?grant_type=refresh_token",
            method = "POST",
            headers = mapOf("apikey" to config.supabasePublishableKey),
            body = JSONObject().put("refresh_token", refresh).toString(),
        ) ?: return@synchronized null
        if (res.first !in 200..299) return@synchronized null
        val email = prefs.getString(PREF_USER_EMAIL, "").orEmpty()
        synchronized(stateLock) {
            if (!isCurrentGeneration(context, generation) || prefs.getString(PREF_REFRESH_TOKEN, "") != refresh) {
                return@synchronized null
            }
            val saved = saveAuthResponse(context, email, config, res.second)
            if (saved.ok) prefs.getString(PREF_ACCESS_TOKEN, "").orEmpty().takeIf(String::isNotBlank) else null
        }
    }

    private fun fetchPublicConfig(context: Context): PublicConfig? {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val cachedUrl = prefs.getString(PREF_SUPABASE_URL, "").orEmpty()
        val cachedKey = prefs.getString(PREF_SUPABASE_KEY, "").orEmpty()
        val res = httpJson("$STEADLANE_ORIGIN/api/config", "GET")
        if (res != null && res.first in 200..299) {
            val json = runCatching { JSONObject(res.second) }.getOrNull()
            val url = json?.optString("supabaseUrl").orEmpty()
            val key = json?.optString("supabasePublishableKey").orEmpty()
            if (url.startsWith("https://") && key.isNotBlank()) {
                prefs.edit().putString(PREF_SUPABASE_URL, url).putString(PREF_SUPABASE_KEY, key).apply()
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
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE).edit()
            .putString(PREF_ACCESS_TOKEN, access)
            .putString(PREF_REFRESH_TOKEN, refresh)
            .putLong(PREF_TOKEN_EXPIRES_AT_MS, System.currentTimeMillis() + expiresIn * 1000L)
            .putString(PREF_USER_EMAIL, email)
            .putString(PREF_SUPABASE_URL, config.supabaseUrl)
            .putString(PREF_SUPABASE_KEY, config.supabasePublishableKey)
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
