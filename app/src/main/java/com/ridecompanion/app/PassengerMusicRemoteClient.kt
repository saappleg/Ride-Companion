package com.ridecompanion.app

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.Base64
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.io.Closeable
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Returns the link only when it is an HTTPS music-room link that can be shown as a QR code on the phone. */
internal fun validMusicQrLink(raw: String): String {
    val link = raw.trim()
    if (link.length !in 1..600) return ""
    if (!link.startsWith("https://")) return ""
    return link
}

internal enum class PassengerMusicRemoteStatus {
    DISABLED,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    SESSION_ENDED,
    JAM_UNAVAILABLE,
}

/**
 * Outbound-only encrypted link from the tablet to a short-lived music room.
 * The relay sees the random room id and routing metadata, never the music payload or key.
 */
internal class PassengerMusicRemoteClient(
    relayBaseUrl: String,
    private val onStatusChanged: (PassengerMusicRemoteStatus) -> Unit,
    private val jamMode: Boolean = false,
    private val onPayload: (JSONObject) -> Unit,
) : Closeable {
    private val baseUrl = validateRelayBaseUrl(relayBaseUrl)
    private val handler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val random = SecureRandom()
    private val client = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .pingInterval(WEBSOCKET_PING_SECONDS, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private var roomId: String? = null
    private var sessionKey: ByteArray? = null
    private var ownerCapability: String? = null
    private var sessionExpiresAtSeconds: Long? = null
    private var socket: WebSocket? = null
    private var capabilityCheck: okhttp3.Call? = null
    private var reconnectRunnable: Runnable? = null
    private var reconnectDelayMs = INITIAL_RECONNECT_DELAY_MS
    private var generation = 0
    private var closed = false
    @Volatile private var remoteStatus = if (baseUrl == null) {
        PassengerMusicRemoteStatus.DISABLED
    } else {
        PassengerMusicRemoteStatus.DISCONNECTED
    }

    private val heartbeatRunnable = object : Runnable {
        override fun run() {
            if (remoteStatus != PassengerMusicRemoteStatus.CONNECTED) return
            send(JSONObject().put("v", PROTOCOL_VERSION).put("type", "ping"))
            handler.postDelayed(this, HEARTBEAT_INTERVAL_MS)
        }
    }

    /** Creates a new per-ride QR link and starts the tablet's outbound relay connection. */
    fun startNewSession(): String? {
        AutoLog.log("remote", "start new session")
        val endpoint = baseUrl ?: run {
            setStatus(PassengerMusicRemoteStatus.DISABLED)
            return null
        }
        val newRoomId = randomToken(ROOM_ID_BYTES)
        val newKey = randomBytes(SESSION_KEY_BYTES)
        val newOwnerCapability = randomToken(OWNER_CAPABILITY_BYTES)
        val newExpiresAtSeconds = System.currentTimeMillis() / 1_000L + SESSION_TTL_SECONDS
        val newGeneration: Int
        val oldSocket: WebSocket?
        synchronized(lock) {
            oldSocket = socket
            capabilityCheck?.cancel()
            capabilityCheck = null
            socket = null
            reconnectRunnable?.let(handler::removeCallbacks)
            reconnectRunnable = null
            handler.removeCallbacks(heartbeatRunnable)
            generation += 1
            newGeneration = generation
            roomId = newRoomId
            sessionKey = newKey
            ownerCapability = newOwnerCapability
            sessionExpiresAtSeconds = newExpiresAtSeconds
            reconnectDelayMs = INITIAL_RECONNECT_DELAY_MS
            closed = false
        }
        oldSocket?.close(NORMAL_CLOSE_CODE, "New passenger session")
        setStatus(PassengerMusicRemoteStatus.CONNECTING)
        connect(endpoint, newRoomId, newOwnerCapability, newExpiresAtSeconds, newGeneration)

        return endpoint.newBuilder()
            .addPathSegment("r")
            .addPathSegment(newRoomId)
            .apply { if (jamMode) addQueryParameter("mode", "jam") }
            .fragment("key=${encodeToken(newKey)}")
            .build()
            .toString()
    }

    fun isConnected(): Boolean = remoteStatus == PassengerMusicRemoteStatus.CONNECTED

    /** Expiry time of the current QR session in epoch seconds, or null when no session is open. */
    fun currentSessionExpiresAtSeconds(): Long? = synchronized(lock) { sessionExpiresAtSeconds }

    /** Sends an encrypted state update or command. No payload is written to disk. */
    private val stateBudget = JamStateBudget(android.os.SystemClock::elapsedRealtime)

    fun send(payload: JSONObject): Boolean {
        val activeSocket: WebSocket
        val activeKey: ByteArray
        synchronized(lock) {
            activeSocket = socket ?: return false
            activeKey = sessionKey?.clone() ?: return false
        }
        val encoded = encrypt(payload, activeKey) ?: return false
        if (encoded.length > MAX_ENVELOPE_CHARACTERS) {
            AutoLog.log("remote", "send refused: envelope too large (${encoded.length})")
            return false
        }
        if (jamMode && payload.optString("type") == "state" && !stateBudget.reserve(encoded.length)) {
            AutoLog.log("remote", "send refused: state budget reached (${encoded.length} chars)")
            return false
        }
        return activeSocket.send(encoded)
    }

    /** Revokes the current QR session remotely, then forgets its secrets in memory. */
    fun revokeSession() {
        AutoLog.log("remote", "revoke session")
        val room: String?
        val owner: String?
        val oldSocket: WebSocket?
        val oldCapabilityCheck: okhttp3.Call?
        val endpoint = baseUrl
        synchronized(lock) {
            room = roomId
            owner = ownerCapability
            oldSocket = socket
            oldCapabilityCheck = capabilityCheck
            capabilityCheck = null
            generation += 1
            socket = null
            roomId = null
            sessionKey?.fill(0)
            sessionKey = null
            ownerCapability = null
            sessionExpiresAtSeconds = null
            reconnectRunnable?.let(handler::removeCallbacks)
            reconnectRunnable = null
            handler.removeCallbacks(heartbeatRunnable)
            closed = true
        }
        oldSocket?.close(NORMAL_CLOSE_CODE, "Next passenger")
        oldCapabilityCheck?.let { check -> runSocketCleanup { check.cancel() } }
        if (endpoint != null && !room.isNullOrBlank() && !owner.isNullOrBlank()) {
            val revokeUrl = endpoint.newBuilder()
                .addPathSegment("revoke")
                .addPathSegment(room)
                .build()
            val request = Request.Builder()
                .url(revokeUrl)
                .header("Authorization", "Bearer $owner")
                .delete()
                .build()
            client.newCall(request).enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                    // The relay expires idle sessions automatically if the network is unavailable.
                }

                override fun onResponse(call: okhttp3.Call, response: Response) {
                    response.close()
                }
            })
        }
        setStatus(if (endpoint == null) PassengerMusicRemoteStatus.DISABLED else PassengerMusicRemoteStatus.DISCONNECTED)
    }

    private fun connect(
        endpoint: HttpUrl,
        room: String,
        owner: String,
        expiresAtSeconds: Long,
        expectedGeneration: Int,
    ) {
        synchronized(lock) {
            if (closed || generation != expectedGeneration) return
        }
        if (!jamMode) {
            connectSocket(endpoint, room, owner, expiresAtSeconds, expectedGeneration)
            return
        }
        // Do not present a multi-guest QR until the configured relay supports
        // the protocol. This GET contains no room ID, bearer, or AES key.
        val healthClient = client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .callTimeout(CAPABILITY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(CAPABILITY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(endpoint.newBuilder().addPathSegment("health").build())
            .header("Cache-Control", "no-cache, no-store")
            .get()
            .build()
        val candidate = healthClient.newCall(request)
        synchronized(lock) {
            if (closed || generation != expectedGeneration) return
            capabilityCheck?.cancel()
            capabilityCheck = candidate
        }
        fun complete(supported: Boolean, retryable: Boolean = false) {
            handler.post {
                val current = synchronized(lock) {
                    if (closed || generation != expectedGeneration || capabilityCheck !== candidate) false
                    else { capabilityCheck = null; true }
                }
                if (!current) return@post
                if (supported) connectSocket(endpoint, room, owner, expiresAtSeconds, expectedGeneration)
                else if (retryable) handleSocketEnded(null, expectedGeneration)
                else setStatus(PassengerMusicRemoteStatus.JAM_UNAVAILABLE)
            }
        }
        candidate.enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) = complete(false, retryable = true)
            override fun onResponse(call: okhttp3.Call, response: Response) {
                val supported = response.use { result ->
                    runCatching {
                        CarJamRelayCapability.supportsHealth(result.code, result.peekBody(4_096).string())
                    }.getOrDefault(false)
                }
                complete(supported, retryable = response.code in 500..599 || response.code == 408 || response.code == 429)
            }
        })
    }

    private fun connectSocket(
        endpoint: HttpUrl,
        room: String,
        owner: String,
        expiresAtSeconds: Long,
        expectedGeneration: Int,
    ) {
        synchronized(lock) {
            if (closed || generation != expectedGeneration) return
        }
        Log.d(TAG, "Opening outbound tablet music relay socket.")
        AutoLog.log("remote", "socket connecting (${if (jamMode) "jam" else "legacy"})")
        val socketUrl = endpoint.newBuilder()
            // OkHttp accepts HTTPS URLs and performs the secure WebSocket upgrade itself.
            .scheme("https")
            .addPathSegment("ws")
            .addPathSegment(room)
            .addQueryParameter("role", "tablet")
            .apply { if (jamMode) addQueryParameter("mode", "jam") }
            .addQueryParameter("exp", expiresAtSeconds.toString())
            .build()
        val request = Request.Builder()
            .url(socketUrl)
            .header("Authorization", "Bearer $owner")
            .build()
        val createdSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (jamMode && !CarJamRelayCapability.supportsUpgrade(response.header(CarJamRelayCapability.UPGRADE_HEADER))) {
                    // A rolled-back or incompatible Worker must not unlock a QR.
                    val current = synchronized(lock) {
                        if (closed || generation != expectedGeneration) false
                        else { socket = null; closed = true; true }
                    }
                    webSocket.close(NORMAL_CLOSE_CODE, "Car Jam mode unavailable")
                    if (current) setStatus(PassengerMusicRemoteStatus.JAM_UNAVAILABLE)
                    return
                }
                val accepted = synchronized(lock) {
                    if (closed || generation != expectedGeneration) false
                    else {
                        socket = webSocket
                        reconnectDelayMs = INITIAL_RECONNECT_DELAY_MS
                        true
                    }
                }
                if (!accepted) {
                    webSocket.close(NORMAL_CLOSE_CODE, "Session replaced")
                    return
                }
                Log.d(TAG, "Tablet music relay socket opened.")
                AutoLog.log("remote", "socket open")
                setStatus(PassengerMusicRemoteStatus.CONNECTED)
                handler.removeCallbacks(heartbeatRunnable)
                handler.postDelayed(heartbeatRunnable, HEARTBEAT_INTERVAL_MS)
                onPayload(JSONObject().put("v", PROTOCOL_VERSION).put("type", "connected"))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncoming(webSocket, text, expectedGeneration)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (bytes.size <= MAX_ENVELOPE_BYTES) {
                    handleIncoming(webSocket, bytes.utf8(), expectedGeneration)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, reason.take(120))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                val terminal = code == SESSION_ENDED_CLOSE_CODE || code == 4001
                Log.d(TAG, "Tablet music relay socket closed ($code).")
                AutoLog.log("remote", "socket closed code=$code reason=${reason.take(60)} terminal=$terminal")
                handleSocketEnded(webSocket, expectedGeneration, terminal = terminal)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val status = response?.code
                Log.w(TAG, "Music relay socket failed (${t.javaClass.simpleName}; HTTP ${status ?: "no response"}).")
                AutoLog.log("remote", "socket failure ${t.javaClass.simpleName} http=${status ?: "none"}")
                handleSocketEnded(
                    webSocket,
                    expectedGeneration,
                    terminal = status in TERMINAL_HTTP_STATUS_CODES,
                )
            }
        })
        synchronized(lock) {
            if (closed || generation != expectedGeneration) createdSocket.cancel()
            else if (socket == null) socket = createdSocket
        }
    }

    private fun handleIncoming(webSocket: WebSocket, envelope: String, expectedGeneration: Int) {
        if (envelope.length > MAX_ENVELOPE_CHARACTERS) return
        val key = synchronized(lock) {
            if (closed || generation != expectedGeneration || socket !== webSocket) return
            sessionKey?.clone() ?: return
        }
        val payload = decrypt(envelope, key) ?: return
        if (payload.optInt("v") != PROTOCOL_VERSION) return
        if (payload.optString("type") == "ping") return
        onPayload(payload)
    }

    private fun handleSocketEnded(webSocket: WebSocket?, expectedGeneration: Int, terminal: Boolean = false) {
        val delay = synchronized(lock) {
            if (closed || generation != expectedGeneration || socket !== webSocket) return
            socket = null
            if (terminal || (sessionExpiresAtSeconds ?: 0L) <= System.currentTimeMillis() / 1000L) {
                closed = true
                roomId = null
                sessionKey?.fill(0)
                sessionKey = null
                ownerCapability = null
                sessionExpiresAtSeconds = null
                reconnectRunnable?.let(handler::removeCallbacks)
                reconnectRunnable = null
                handler.removeCallbacks(heartbeatRunnable)
                return@synchronized null
            }
            val current = reconnectDelayMs
            reconnectDelayMs = (reconnectDelayMs * 2).coerceAtMost(MAX_RECONNECT_DELAY_MS)
            current as Long?
        }
        handler.removeCallbacks(heartbeatRunnable)
        if (delay == null) {
            AutoLog.log("remote", "session ended (terminal=$terminal)")
            setStatus(PassengerMusicRemoteStatus.SESSION_ENDED)
            return
        }
        AutoLog.log("remote", "socket ended; retry in ${delay}ms (terminal=$terminal)")
        setStatus(PassengerMusicRemoteStatus.DISCONNECTED)
        val retry = Runnable {
            val currentRoom: String
            val currentOwner: String
            val currentExpiry: Long
            synchronized(lock) {
                if (closed || generation != expectedGeneration) return@Runnable
                currentRoom = roomId ?: return@Runnable
                currentOwner = ownerCapability ?: return@Runnable
                currentExpiry = sessionExpiresAtSeconds ?: return@Runnable
                reconnectRunnable = null
            }
            setStatus(PassengerMusicRemoteStatus.CONNECTING)
            baseUrl?.let { connect(it, currentRoom, currentOwner, currentExpiry, expectedGeneration) }
        }
        synchronized(lock) {
            if (!closed && generation == expectedGeneration) {
                reconnectRunnable = retry
                handler.postDelayed(retry, delay)
            }
        }
    }

    private fun setStatus(status: PassengerMusicRemoteStatus) {
        if (remoteStatus == status) return
        remoteStatus = status
        AutoLog.log("remote", "status $status")
        if (Looper.myLooper() == Looper.getMainLooper()) onStatusChanged(status)
        else handler.post { onStatusChanged(status) }
    }

    override fun close() {
        AutoLog.log("remote", "close")
        revokeSession()
        val pool = client.connectionPool
        runSocketCleanup { pool.evictAll() }
    }

    /**
     * Closing or cancelling pooled TLS sockets can write a close alert. Android
     * throws NetworkOnMainThreadException when that write happens on the main
     * thread, so socket cleanup runs on a worker thread instead.
     */
    private fun runSocketCleanup(block: () -> Unit) {
        socketCleanupExecutor.execute { runCatching(block) }
    }

    private fun encrypt(payload: JSONObject, key: ByteArray): String? = runCatching {
        val nonce = randomBytes(GCM_NONCE_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, nonce),
        )
        val ciphertext = cipher.doFinal(payload.toString().toByteArray(StandardCharsets.UTF_8))
        JSONObject()
            .put("v", PROTOCOL_VERSION)
            .put("n", encodeToken(nonce))
            .put("c", encodeToken(ciphertext))
            .toString()
    }.getOrNull()

    private fun decrypt(envelope: String, key: ByteArray): JSONObject? = runCatching {
        val json = JSONObject(envelope)
        val nonce = decodeToken(json.getString("n"))
        val ciphertext = decodeToken(json.getString("c"))
        require(nonce.size == GCM_NONCE_BYTES)
        require(ciphertext.size in GCM_TAG_BYTES..MAX_CIPHERTEXT_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, nonce),
        )
        JSONObject(cipher.doFinal(ciphertext).toString(StandardCharsets.UTF_8))
    }.getOrNull()

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also(random::nextBytes)

    private fun randomToken(size: Int): String = encodeToken(randomBytes(size))

    private fun encodeToken(bytes: ByteArray): String = Base64.encodeToString(
        bytes,
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
    )

    private fun decodeToken(value: String): ByteArray = Base64.decode(
        value,
        Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP,
    )

    private companion object {
        const val TAG = "RideCompanionRemote"
        const val PROTOCOL_VERSION = 1
        const val ROOM_ID_BYTES = 32
        const val SESSION_KEY_BYTES = 32
        const val OWNER_CAPABILITY_BYTES = 32
        const val SESSION_TTL_SECONDS = 6 * 60 * 60L
        const val GCM_NONCE_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
        const val MAX_ENVELOPE_BYTES = 128 * 1024
        const val MAX_ENVELOPE_CHARACTERS = 128 * 1024
        const val MAX_CIPHERTEXT_BYTES = MAX_ENVELOPE_BYTES
        const val CONNECT_TIMEOUT_SECONDS = 12L
        const val CAPABILITY_TIMEOUT_SECONDS = 8L
        const val WRITE_TIMEOUT_SECONDS = 12L
        const val WEBSOCKET_PING_SECONDS = 30L
        const val HEARTBEAT_INTERVAL_MS = 25_000L
        const val INITIAL_RECONNECT_DELAY_MS = 1_000L
        const val MAX_RECONNECT_DELAY_MS = 12_000L
        const val NORMAL_CLOSE_CODE = 1000
        const val SESSION_ENDED_CLOSE_CODE = 4003
        val TERMINAL_HTTP_STATUS_CODES = setOf(400, 401, 403, 404, 410)
        val socketCleanupExecutor: java.util.concurrent.ExecutorService =
            java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "RideCompanionMusicRemoteCleanup").apply { isDaemon = true }
            }

        fun validateRelayBaseUrl(rawValue: String): HttpUrl? {
            val candidate = rawValue.trim().toHttpUrlOrNull() ?: return null
            if (candidate.scheme != "https" || candidate.host.isBlank()) return null
            if (candidate.username.isNotEmpty() || candidate.password.isNotEmpty()) return null
            if (candidate.encodedPath != "/" || candidate.query != null || candidate.fragment != null) return null
            return candidate
        }
    }
}
