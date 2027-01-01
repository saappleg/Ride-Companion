package com.ridecompanion.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import java.io.Closeable

/**
 * Tablet-side bridge that prefers the internet link when it is up and keeps
 * Bluetooth paired as a warm standby. It replaces TabletBleClient directly:
 * callers still pair, reconnect, send, and receive the same bridge payloads.
 * Every forwarded payload is tagged with one monotonic bleGeneration so the
 * UI resets playback tracking whenever the active transport changes.
 */
class TabletBridgeClient(
    private val context: Context,
    private val onState: (String) -> Unit,
) : Closeable {
    private enum class Link { BLUETOOTH, INTERNET }

    private val handler = Handler(Looper.getMainLooper())
    private val ble = TabletBleClient(context) { payload -> handleBlePayload(payload) }
    private var internet: TabletInternetLink? = null
    private var internetCredentials: InternetBridgeCredentials? = null
    private var activeLink = Link.BLUETOOTH
    private var internetReady = false
    private var bleReady = false
    private var lastBleRawGeneration = 0L
    private var linkGeneration = 0L
    private var closed = false

    fun pair(pin: String) {
        if (closed) return
        stopInternet(clearReady = true)
        internetCredentials = null
        activeLink = Link.BLUETOOTH
        bleReady = false
        ble.pair(pin)
    }

    fun connectSaved(forceReconnect: Boolean = false) {
        if (closed) return
        ble.connectSaved(forceReconnect)
        ensureInternetStarted()
    }

    /** Nudges both links right away when the passenger app comes back to the foreground. */
    fun reconnectNow() {
        if (closed) return
        ble.connectSaved(forceReconnect = false)
        ensureInternetStarted()
        internet?.reconnectNow()
    }

    /** Sends the tablet's saved crash log to the phone: complete over internet, shortened over Bluetooth. */
    fun sendCrashLog(text: String): Boolean {
        if (closed) return false
        val clipped = text.trim().takeLast(CRASH_LOG_SYNC_MAX_CHARS)
        if (clipped.isEmpty()) return false
        if (activeLink == Link.INTERNET && internetReady) {
            val payload = JSONObject()
                .put("action", "crashLog")
                .put("text", clipped)
                .put("complete", true)
                .toString()
                .toByteArray(Charsets.UTF_8)
            if (internet?.sendCommand(payload) == true) return true
            handleInternetLost()
        }
        if (!bleReady) return false
        val marker = clipped.lastIndexOf("\n--- ")
        val newestEntry = if (marker >= 0) clipped.substring(marker) else clipped
        val compact = JSONObject()
            .put("action", "crashLog")
            .put("text", newestEntry.take(CRASH_LOG_BLE_NOTICE_CHARS))
            .put("complete", false)
            .toString()
            .toByteArray(Charsets.UTF_8)
        return ble.send(compact)
    }

    fun send(bytes: ByteArray): Boolean {
        if (closed) return false
        if (activeLink == Link.INTERNET && internetReady) {
            if (internet?.sendCommand(bytes) == true) return true
            handleInternetLost()
        }
        return ble.send(bytes)
    }

    override fun close() {
        closed = true
        stopInternet(clearReady = true)
        ble.close()
    }

    private fun ensureInternetStarted() {
        val credentials = InternetBridgeCredentialsStore.load(context) ?: return
        if (internet != null && internetCredentials == credentials) return
        stopInternet(clearReady = true)
        internetCredentials = credentials
        val link = TabletInternetLink(
            credentials,
            onPayload = { payload -> handleInternetPayload(payload) },
            onLinkUp = { handleInternetUp() },
            onLinkLost = { handleInternetLost() },
        )
        internet = link
        link.start()
    }

    private fun stopInternet(clearReady: Boolean) {
        internet?.close()
        internet = null
        if (clearReady) internetReady = false
    }

    private fun handleBlePayload(raw: String) {
        if (closed) return
        val packet = runCatching { JSONObject(raw) }.getOrNull()
        if (packet == null) {
            if (activeLink == Link.BLUETOOTH) forward(raw)
            return
        }
        val kind = packet.optString("kind")
        if (kind == InternetBridgeProtocol.HANDSHAKE_KIND) {
            handleHandshake(packet)
            return
        }
        val rawGeneration = packet.optLong("bleGeneration", lastBleRawGeneration)
        val newBleConnection = rawGeneration > lastBleRawGeneration
        if (newBleConnection) lastBleRawGeneration = rawGeneration
        if (kind == "player" && !packet.optBoolean("statusOnly")) {
            bleReady = packet.optBoolean("connected")
        }
        // While the internet link owns the session, Bluetooth only warms up.
        if (activeLink != Link.BLUETOOTH) return
        if (newBleConnection) linkGeneration++
        forward(raw, packet)
    }

    private fun handleHandshake(packet: JSONObject) {
        val credentials = InternetBridgeProtocol.parseHandshake(packet) ?: return
        if (credentials == internetCredentials && internet != null) return
        InternetBridgeCredentialsStore.save(context, credentials)
        val wasInternet = activeLink == Link.INTERNET
        stopInternet(clearReady = true)
        internetCredentials = credentials
        if (wasInternet) {
            // New room credentials arrived over Bluetooth; keep the UI connected and resync.
            activeLink = Link.BLUETOOTH
            linkGeneration++
            emitSyntheticPlayer(connected = true, message = "Phone connected. Refreshing the ride.")
            ble.send(BridgeProtocol.command("refreshPlayback"))
        }
        ensureInternetStarted()
    }

    private fun handleInternetPayload(payload: String) {
        if (closed || activeLink != Link.INTERNET) return
        forward(payload, null)
    }

    private fun handleInternetUp() {
        if (closed) return
        internetReady = true
        if (activeLink == Link.INTERNET) return
        activeLink = Link.INTERNET
        linkGeneration++
        Log.d(TAG, "Internet bridge is active; Bluetooth stays paired as backup.")
        emitSyntheticPlayer(
            connected = true,
            message = "Phone connected over the internet. Bluetooth stays ready as backup.",
        )
    }

    private fun handleInternetLost() {
        if (closed) return
        internetReady = false
        if (activeLink != Link.INTERNET) return
        activeLink = Link.BLUETOOTH
        linkGeneration++
        if (bleReady) {
            Log.d(TAG, "Internet bridge dropped; falling back to Bluetooth.")
            emitSyntheticPlayer(connected = true, message = "Phone connected. Bluetooth is active as the backup.")
            ble.send(BridgeProtocol.command("refreshPlayback"))
        } else {
            Log.d(TAG, "Internet bridge dropped and Bluetooth is not ready yet.")
            emitSyntheticPlayer(connected = false, message = "Phone connection lost. Bluetooth will reconnect automatically.")
        }
    }

    private fun forward(raw: String, parsed: JSONObject? = null) {
        val tagged = runCatching {
            (parsed ?: JSONObject(raw)).put("bleGeneration", linkGeneration).toString()
        }.getOrNull() ?: raw
        onState(tagged)
    }

    private fun emitSyntheticPlayer(connected: Boolean, message: String) {
        val json = JSONObject()
            .put("kind", "player")
            .put("connected", connected)
            .put("message", message)
            .put("bleGeneration", linkGeneration)
        handler.post { if (!closed) onState(json.toString()) }
    }

    private companion object {
        const val TAG = "RideCompanionTabletBridge"
        const val CRASH_LOG_SYNC_MAX_CHARS = 6_000
        const val CRASH_LOG_BLE_NOTICE_CHARS = 180
    }
}
