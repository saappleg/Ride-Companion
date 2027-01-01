package com.ridecompanion.app

import org.json.JSONObject
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal data class InternetBridgeCredentials(
    val roomId: String,
    val relayToken: String,
    val encryptionKey: String,
    val relayUrl: String,
)

/**
 * Wire format for the optional internet bridge between the paired phone and
 * tablet. Both sides share one random room id, relay token, and AES-256 key
 * that the phone hands to the tablet once over the paired Bluetooth link.
 * The relay only sees the room id, token hash, and opaque encrypted envelopes.
 */
internal object InternetBridgeProtocol {
    const val PREF_ROOM_ID = "internet_bridge_room_id"
    const val PREF_RELAY_TOKEN = "internet_bridge_token"
    const val PREF_ENCRYPTION_KEY = "internet_bridge_key"
    const val PREF_RELAY_URL = "internet_bridge_relay_url"
    const val HANDSHAKE_KIND = "internetBridge"
    const val SUBSCRIBER_ID = "internet"
    const val PRESENCE_PREFIX = "{\"rc\":\"presence\""
    const val CONTROL_PREFIX = "{\"rc\":"
    const val CONTROL_PHONE_OFFLINE = "phoneOffline"
    const val ROLE_PHONE = "phone"
    const val ROLE_TABLET = "tablet"
    const val MAX_ENVELOPE_CHARACTERS = 500 * 1024

    private const val TOKEN_BYTES = 32
    private const val ENVELOPE_VERSION = 1
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val MIN_CIPHERTEXT_BYTES = TAG_BITS / 8
    private val TOKEN_PATTERN = Regex("^[A-Za-z0-9_-]{43}$")

    /** Accepts only a bare HTTPS origin. Returns the normalized origin or null. */
    fun validRelayUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host.orEmpty().lowercase()
        if (host.isEmpty() || !host.contains('.') || host.any { it.isWhitespace() || it.isISOControl() }) return null
        if (!uri.userInfo.isNullOrEmpty() || uri.port != -1) return null
        if (!uri.rawPath.isNullOrEmpty() && uri.rawPath != "/") return null
        if (uri.rawQuery != null || uri.rawFragment != null) return null
        return "https://$host"
    }

    fun newCredentials(relayUrlRaw: String, random: SecureRandom = SecureRandom()): InternetBridgeCredentials? {
        val relayUrl = validRelayUrl(relayUrlRaw) ?: return null
        return InternetBridgeCredentials(
            roomId = randomToken(random),
            relayToken = randomToken(random),
            encryptionKey = randomToken(random),
            relayUrl = relayUrl,
        )
    }

    fun isValidCredentials(credentials: InternetBridgeCredentials): Boolean =
        decodeKey(credentials.roomId) != null &&
            decodeKey(credentials.relayToken) != null &&
            decodeKey(credentials.encryptionKey) != null &&
            validRelayUrl(credentials.relayUrl) != null

    fun encodeHandshake(credentials: InternetBridgeCredentials): JSONObject = JSONObject()
        .put("kind", HANDSHAKE_KIND)
        .put("roomId", credentials.roomId)
        .put("token", credentials.relayToken)
        .put("key", credentials.encryptionKey)
        .put("relayUrl", credentials.relayUrl)

    fun parseHandshake(packet: JSONObject): InternetBridgeCredentials? {
        if (packet.optString("kind") != HANDSHAKE_KIND) return null
        val relayUrl = validRelayUrl(packet.optString("relayUrl")) ?: return null
        val credentials = InternetBridgeCredentials(
            roomId = packet.optString("roomId"),
            relayToken = packet.optString("token"),
            encryptionKey = packet.optString("key"),
            relayUrl = relayUrl,
        )
        return credentials.takeIf(::isValidCredentials)
    }

    fun encrypt(plaintext: String, encryptionKey: String, random: SecureRandom = SecureRandom()): String? = runCatching {
        val key = decodeKey(encryptionKey) ?: return null
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val envelope = JSONObject()
            .put("v", ENVELOPE_VERSION)
            .put("n", encodeToken(nonce))
            .put("c", encodeToken(ciphertext))
            .toString()
        envelope.takeIf { it.length <= MAX_ENVELOPE_CHARACTERS }
    }.getOrNull()

    fun decrypt(envelope: String, encryptionKey: String): String? = runCatching {
        if (envelope.length > MAX_ENVELOPE_CHARACTERS) return null
        val key = decodeKey(encryptionKey) ?: return null
        val json = JSONObject(envelope)
        if (json.optInt("v") != ENVELOPE_VERSION) return null
        val nonce = decodeToken(json.optString("n")) ?: return null
        val ciphertext = decodeToken(json.optString("c")) ?: return null
        if (nonce.size != NONCE_BYTES) return null
        if (ciphertext.size < MIN_CIPHERTEXT_BYTES || ciphertext.size > MAX_ENVELOPE_CHARACTERS) return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }.getOrNull()

    private fun randomToken(random: SecureRandom): String =
        encodeToken(ByteArray(TOKEN_BYTES).also(random::nextBytes))

    private fun decodeKey(token: String): ByteArray? {
        if (!TOKEN_PATTERN.matches(token)) return null
        return decodeToken(token)?.takeIf { it.size == TOKEN_BYTES }
    }

    private fun encodeToken(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun decodeToken(value: String): ByteArray? {
        if (value.isEmpty() || !value.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return null
        return runCatching { Base64.getUrlDecoder().decode(value) }.getOrNull()
    }
}
