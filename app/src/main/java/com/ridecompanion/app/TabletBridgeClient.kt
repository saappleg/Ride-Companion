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
        AutoLog.log("bridge", "pair requested")
        stopInternet(clearReady = true)
        internetCredentials = null
        activeLink = Link.BLUETOOTH
        bleReady = false
        ble.pair(pin)
    }

    fun connectSaved(forceReconnect: Boolean = false) {
        if (closed) return
        AutoLog.log("bridge", "connect saved (force=$forceReconnect)")
        ble.connectSaved(forceReconnect)
        ensureInternetStarted()
    }

    /** Nudges both links right away when the passenger app comes back to the foreground. */
    fun reconnectNow() {
        if (closed) return
        AutoLog.log("bridge", "reconnect now")
        ble.connectSaved(forceReconnect = false)
        ensureInternetStarted()
        internet?.reconnectNow()
    }

    /** Sends the tablet's saved crash log to the phone: complete over internet, shortened over Bluetooth. */
    fun sendCrashLog(text: String): Boolean = sendReport("crashLog", text, CRASH_LOG_SYNC_MAX_CHARS, newestEntryOnly = true)

    /** Sends the tablet's background activity log: complete over internet, last lines over Bluetooth. */
    fun sendAutoLog(text: String): Boolean = sendReport("autoLog", text, AUTO_LOG_SYNC_MAX_CHARS, newestEntryOnly = false)

    private fun sendReport(action: String, text: String, maxChars: Int, newestEntryOnly: Boolean): Boolean {
        if (closed) return false
        val clipped = text.trim().takeLast(maxChars)
        if (clipped.isEmpty()) return false
        if (activeLink == Link.INTERNET && internetReady) {
            val payload = JSONObject()
                .put("action", action)
                .put("text", clipped)
                .put("complete", true)
                .toString()
                .toByteArray(Charsets.UTF_8)
            if (internet?.sendCommand(payload) == true) return true
            handleInternetLost()
        }
        if (!bleReady) return false
        val marker = clipped.lastIndexOf("\n--- ")
        val notice = if (newestEntryOnly && marker >= 0) clipped.substring(marker) else clipped.takeLast(CRASH_LOG_BLE_NOTICE_CHARS)
        val compact = JSONObject()
            .put("action", action)
            .put("text", notice.take(CRASH_LOG_BLE_NOTICE_CHARS))
            .put("complete", false)
            .toString()
            .toByteArray(Charsets.UTF_8)
        return ble.send(compact)
    }

    fun send(bytes: ByteArray): Boolean {
        if (closed) return false
        val action = runCatching { JSONObject(String(bytes, Charsets.UTF_8)).optString("action") }.getOrDefault("")
            .ifBlank { "command" }
        if (activeLink == Link.INTERNET && internetReady) {
            if (internet?.sendCommand(bytes) == true) {
                AutoLog.log("bridge", "send $action via internet")
                return true
            }
            handleInternetLost()
        }
        val sent = ble.send(bytes)
        AutoLog.log("bridge", "send $action via bluetooth -> $sent")
        return sent
    }

    override fun close() {
        AutoLog.log("bridge", "close")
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
        AutoLog.log("bridge", "handshake received (changed=${credentials != internetCredentials})")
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
        AutoLog.log("bridge", "internet up (active=${activeLink == Link.INTERNET} bleReady=$bleReady)")
        if (activeLink == Link.INTERNET) return
        activeLink = Link.INTERNET
        linkGeneration++
        AutoLog.log("bridge", "active link internet gen=$linkGeneration")
        Log.d(TAG, "Internet bridge is active; Bluetooth stays paired as backup.")
        emitSyntheticPlayer(
            connected = true,
            message = "Phone connected over the internet. Bluetooth stays ready as backup.",
        )
        // Ask for a fresh playback snapshot on the new link so a dropped first
        // payload at the switch cannot leave the tablet without song state.
        if (send(BridgeProtocol.command("refreshPlayback"))) {
            AutoLog.log("bridge", "refresh requested after switching to internet")
        }
    }

    private fun handleInternetLost() {
        if (closed) return
        internetReady = false
        if (activeLink != Link.INTERNET) {
            AutoLog.log("bridge", "internet closed while bluetooth is active")
            return
        }
        activeLink = Link.BLUETOOTH
        linkGeneration++
        AutoLog.log("bridge", "internet lost; bleReady=$bleReady gen=$linkGeneration")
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
        AutoLog.log("bridge", "synthetic player connected=$connected \"$message\"")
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
        const val AUTO_LOG_SYNC_MAX_CHARS = 24_000
    }
}
