package com.ridecompanion.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.ByteString
import org.json.JSONObject
import java.io.Closeable
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

private const val TAG = "RideCompanionNetBridge"
private const val INITIAL_RETRY_MS = 1_000L
private const val MAX_RETRY_MS = 8_000L
private const val NORMAL_CLOSE_CODE = 1000

internal object InternetBridgeCredentialsStore {
    fun load(context: Context): InternetBridgeCredentials? {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val credentials = InternetBridgeCredentials(
            roomId = prefs.getString(InternetBridgeProtocol.PREF_ROOM_ID, "").orEmpty(),
            relayToken = prefs.getString(InternetBridgeProtocol.PREF_RELAY_TOKEN, "").orEmpty(),
            encryptionKey = prefs.getString(InternetBridgeProtocol.PREF_ENCRYPTION_KEY, "").orEmpty(),
            relayUrl = prefs.getString(InternetBridgeProtocol.PREF_RELAY_URL, "").orEmpty(),
        )
        if (!InternetBridgeProtocol.isValidCredentials(credentials)) return null
        val relayUrl = InternetBridgeProtocol.validRelayUrl(credentials.relayUrl) ?: return null
        return credentials.copy(relayUrl = relayUrl)
    }

    fun save(context: Context, credentials: InternetBridgeCredentials) {
        if (!InternetBridgeProtocol.isValidCredentials(credentials)) return
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE).edit()
            .putString(InternetBridgeProtocol.PREF_ROOM_ID, credentials.roomId)
            .putString(InternetBridgeProtocol.PREF_RELAY_TOKEN, credentials.relayToken)
            .putString(InternetBridgeProtocol.PREF_ENCRYPTION_KEY, credentials.encryptionKey)
            .putString(InternetBridgeProtocol.PREF_RELAY_URL, credentials.relayUrl)
            .apply()
    }

    /** Returns stored credentials, or makes a fresh random set when none exist or the relay changed. */
    fun loadOrCreate(context: Context, relayUrlRaw: String): InternetBridgeCredentials? {
        val relayUrl = InternetBridgeProtocol.validRelayUrl(relayUrlRaw) ?: return null
        val existing = load(context)
        if (existing != null && existing.relayUrl == relayUrl) return existing
        val fresh = InternetBridgeProtocol.newCredentials(relayUrl) ?: return null
        save(context, fresh)
        return fresh
    }
}

/**
 * One authenticated WebSocket to the relay's BridgeRoom. All state changes and
 * callbacks run on the main looper. The socket reconnects with capped backoff
 * until stopped; credentials rejected with 401 stay stopped until replaced.
 */
internal class InternetBridgeSocket(
    private val credentials: InternetBridgeCredentials,
    private val role: String,
    private val onOpen: () -> Unit,
    private val onLinkLost: () -> Unit,
    private val onText: (String) -> Unit,
) {
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var socket: WebSocket? = null
    @Volatile private var open = false
    private var stopped = false
    private var retry: Runnable? = null
    private var retryDelayMs = INITIAL_RETRY_MS

    fun start() {
        handler.post { if (!stopped) connect() }
    }

    fun send(text: String): Boolean {
        val active = socket ?: return false
        if (!open) return false
        if (text.length > InternetBridgeProtocol.MAX_ENVELOPE_CHARACTERS) return false
        val sent = active.send(text)
        if (!sent) {
            AutoLog.log("net", "send failed $role (${text.length} chars)")
            handler.post { handleEnded(active, terminal = false) }
        }
        return sent
    }

    fun stop() {
        handler.post {
            AutoLog.log("net", "stop $role")
            stopped = true
            retry?.let(handler::removeCallbacks)
            retry = null
            val active = socket
            socket = null
            open = false
            active?.close(NORMAL_CLOSE_CODE, "Closed")
        }
    }

    /** Treats the current connection as lost, then reconnects with normal backoff. */
    fun dropConnection() {
        handler.post {
            val active = socket ?: return@post
            AutoLog.log("net", "drop connection $role")
            handleEnded(active, terminal = false)
            active.close(NORMAL_CLOSE_CODE, "Peer offline")
        }
    }

    /** Cancels a pending retry and reconnects immediately after a network or app change. */
    fun reconnectNow() {
        handler.post {
            if (stopped || open) return@post
            AutoLog.log("net", "reconnect now $role")
            retry?.let(handler::removeCallbacks)
            retry = null
            retryDelayMs = INITIAL_RETRY_MS
            val stale = socket
            if (stale != null) {
                socket = null
                open = false
                stale.close(NORMAL_CLOSE_CODE, "Reconnecting")
            }
            connect()
        }
    }

    private fun connect() {
        if (stopped || socket != null) return
        val base = credentials.relayUrl.toHttpUrlOrNull() ?: return
        if (base.scheme != "https") return
        AutoLog.log("net", "connect $role")
        val url = base.newBuilder()
            .addPathSegment("bridge")
            .addPathSegment(credentials.roomId)
            .addQueryParameter("role", role)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${credentials.relayToken}")
            .build()
        val created = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                handler.post {
                    if (stopped || socket !== webSocket) {
                        webSocket.close(NORMAL_CLOSE_CODE, "Closed")
                        return@post
                    }
                    open = true
                    retryDelayMs = INITIAL_RETRY_MS
                    Log.d(TAG, "Internet bridge socket opened ($role).")
                    AutoLog.log("net", "open $role")
                    onOpen()
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handler.post { if (!stopped && socket === webSocket && open) onText(text) }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = Unit

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason.take(120))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handler.post {
                    AutoLog.log("net", "closed $role code=$code reason=${reason.take(60)}")
                    handleEnded(webSocket, terminal = false)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val terminal = response?.code == 401
                handler.post {
                    AutoLog.log("net", "failure $role ${t.javaClass.simpleName} http=${response?.code ?: "none"}")
                    handleEnded(webSocket, terminal = terminal)
                }
            }
        })
        socket = created
    }

    private fun handleEnded(webSocket: WebSocket, terminal: Boolean) {
        if (socket !== webSocket) return
        socket = null
        val wasOpen = open
        open = false
        AutoLog.log("net", "ended $role wasOpen=$wasOpen terminal=$terminal")
        if (wasOpen) onLinkLost()
        if (terminal) {
            Log.w(TAG, "Internet bridge credentials were rejected ($role); waiting for fresh pairing.")
            AutoLog.log("net", "credentials rejected $role")
            stopped = true
            return
        }
        if (stopped) return
        retry?.let(handler::removeCallbacks)
        val delay = retryDelayMs
        retryDelayMs = (retryDelayMs * 2).coerceAtMost(MAX_RETRY_MS)
        AutoLog.log("net", "retry $role in ${delay}ms")
        val next = Runnable {
            retry = null
            connect()
        }
        retry = next
        handler.postDelayed(next, delay)
    }

    private companion object {
        val client: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .pingInterval(20, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }
    }
}

/**
 * Phone side of the internet bridge. The relay sends a plaintext presence
 * frame when the tablet joins or leaves; everything else is an AES-GCM
 * envelope carrying the same JSON payloads used over Bluetooth.
 */
internal class PhoneInternetBridge(
    private val context: Context,
    private val onCommand: (String) -> Unit,
    private val onTabletConnectedChanged: (Boolean) -> Unit,
) : Closeable {
    private val handler = Handler(Looper.getMainLooper())
    private var socket: InternetBridgeSocket? = null
    private var credentials: InternetBridgeCredentials? = null
    @Volatile private var tabletOnline = false
    private var closed = false

    fun start() {
        handler.post {
            if (closed) return@post
            val relayUrl = InternetBridgeProtocol.validRelayUrl(BuildConfig.MUSIC_REMOTE_RELAY_URL) ?: return@post
            val active = InternetBridgeCredentialsStore.loadOrCreate(context, relayUrl) ?: return@post
            if (socket != null && credentials == active) return@post
            socket?.stop()
            tabletOnline = false
            credentials = active
            val created = InternetBridgeSocket(
                active,
                InternetBridgeProtocol.ROLE_PHONE,
                onOpen = { Log.d(TAG, "Phone internet bridge ready.") },
                onLinkLost = {
                    if (tabletOnline) {
                        tabletOnline = false
                        onTabletConnectedChanged(false)
                    }
                },
                onText = ::handleText,
            )
            socket = created
            created.start()
        }
    }

    fun isTabletConnected(): Boolean = tabletOnline

    /** Reconnects an idle or waiting internet bridge socket right away. */
    fun reconnectNow() {
        socket?.reconnectNow()
    }

    fun sendPayload(json: JSONObject): Boolean =
        sendPayloadBytes(json.toString().toByteArray(StandardCharsets.UTF_8))

    fun sendPayloadBytes(bytes: ByteArray): Boolean {
        if (!tabletOnline) return false
        val active = credentials ?: return false
        val activeSocket = socket ?: return false
        val envelope = InternetBridgeProtocol.encrypt(
            String(bytes, StandardCharsets.UTF_8),
            active.encryptionKey,
        ) ?: return false
        return activeSocket.send(envelope)
    }

    override fun close() {
        closed = true
        val activeSocket = socket
        socket = null
        credentials = null
        val wasOnline = tabletOnline
        tabletOnline = false
        activeSocket?.stop()
        if (wasOnline) onTabletConnectedChanged(false)
    }

    private fun handleText(text: String) {
        if (closed) return
        val active = credentials ?: return
        if (text.startsWith(InternetBridgeProtocol.PRESENCE_PREFIX)) {
            val packet = runCatching { JSONObject(text) }.getOrNull() ?: return
            if (packet.optString("rc") != "presence") return
            val online = packet.optBoolean("tablet", false)
            if (online != tabletOnline) {
                tabletOnline = online
                onTabletConnectedChanged(online)
            }
            return
        }
        val command = InternetBridgeProtocol.decrypt(text, active.encryptionKey) ?: return
        onCommand(command)
    }
}

/** Tablet side of the internet bridge. Callbacks run on the main looper. */
internal class TabletInternetLink(
    private val credentials: InternetBridgeCredentials,
    private val onPayload: (String) -> Unit,
    private val onLinkUp: () -> Unit,
    private val onLinkLost: () -> Unit,
) : Closeable {
    private val socket = InternetBridgeSocket(
        credentials,
        InternetBridgeProtocol.ROLE_TABLET,
        onOpen = onLinkUp,
        onLinkLost = onLinkLost,
        onText = ::handleText,
    )

    fun start() = socket.start()

    fun reconnectNow() = socket.reconnectNow()

    fun sendCommand(bytes: ByteArray): Boolean {
        val envelope = InternetBridgeProtocol.encrypt(
            String(bytes, StandardCharsets.UTF_8),
            credentials.encryptionKey,
        ) ?: return false
        return socket.send(envelope)
    }

    override fun close() = socket.stop()

    private fun handleText(text: String) {
        if (text.startsWith(InternetBridgeProtocol.CONTROL_PREFIX)) {
            val packet = runCatching { JSONObject(text) }.getOrNull() ?: return
            // The relay sends this plaintext control frame when the phone leaves.
            if (packet.optString("rc") == InternetBridgeProtocol.CONTROL_PHONE_OFFLINE) {
                AutoLog.log("net", "phone offline control frame")
                socket.dropConnection()
            }
            return
        }
        val payload = InternetBridgeProtocol.decrypt(text, credentials.encryptionKey)
        if (payload == null) {
            AutoLog.log("net", "tablet decrypt failed (${text.length} chars)")
            return
        }
        onPayload(payload)
    }
}
