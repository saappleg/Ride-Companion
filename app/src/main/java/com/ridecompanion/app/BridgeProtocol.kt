package com.ridecompanion.app

import org.json.JSONObject
import java.util.UUID

object BridgeProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("8d6b9c00-6f4b-4b2e-9d52-4b9e5d4a1000")
    val AUTH_UUID: UUID = UUID.fromString("8d6b9c01-6f4b-4b2e-9d52-4b9e5d4a1000")
    val COMMAND_UUID: UUID = UUID.fromString("8d6b9c02-6f4b-4b2e-9d52-4b9e5d4a1000")
    val STATE_UUID: UUID = UUID.fromString("8d6b9c03-6f4b-4b2e-9d52-4b9e5d4a1000")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    const val PREFS = "ride_companion"
    const val KARAOKE_SYNC_ADJUSTMENT_MS = "karaoke_sync_adjustment_ms"
    const val BITCHORD_PACKAGE = "com.ridecompanion.bitchord"
    val BITCHORD_PACKAGES = setOf(BITCHORD_PACKAGE)
    const val ACTION_BITCHORD_GET_RIDE_COMPANION_LYRICS = "com.music.bitchord.action.RIDE_COMPANION_GET_LYRICS"
    const val EXTRA_BITCHORD_MEDIA_ID = "mediaId"
    const val EXTRA_BITCHORD_LYRICS_JSON = "lyricsJson"
    const val ACTION_RESET_TABLET = "com.ridecompanion.app.action.RESET_TABLET"
    const val ACTION_UNDO_RESET_TABLET = "com.ridecompanion.app.action.UNDO_RESET_TABLET"
    const val ACTION_STEADLANE_RESET_TABLET = "com.ridecompanion.app.action.STEADLANE_RESET_TABLET"
    const val ACTION_RESET_STATUS = "com.ridecompanion.app.action.RESET_STATUS"
    const val ACTION_RIDE_END_DETECTED = "com.ridecompanion.app.action.RIDE_END_DETECTED"
    const val ACTION_RETURN_TO_LAUNCHER = "com.ridecompanion.app.action.RETURN_TO_LAUNCHER"
    const val EXTRA_RESET_STATUS = "reset_status"
    const val EXTRA_UNDO_SECONDS = "undo_seconds"

    private const val BINARY_TRANSFER_START_VERSION: Byte = 0x02

    /** Small additive metadata frame for v1 binary transfers; legacy clients ignore it. */
    internal fun binaryTransferStart(id: Int, kind: String): ByteArray? {
        val type = when (kind) {
            "playerArtwork" -> 1
            "karaoke" -> 2
            else -> return null
        }
        return byteArrayOf(
            0x52,
            0x43,
            BINARY_TRANSFER_START_VERSION,
            (id ushr 8).toByte(),
            id.toByte(),
            type.toByte(),
        )
    }

    internal fun parseBinaryTransferStart(bytes: ByteArray): Pair<Int, String>? {
        if (bytes.size != 6 || bytes[0] != 0x52.toByte() || bytes[1] != 0x43.toByte() ||
            bytes[2] != BINARY_TRANSFER_START_VERSION
        ) return null
        val kind = when (bytes[5].toInt() and 0xff) {
            1 -> "playerArtwork"
            2 -> "karaoke"
            else -> return null
        }
        val id = ((bytes[3].toInt() and 0xff) shl 8) or (bytes[4].toInt() and 0xff)
        return id to kind
    }

    fun command(action: String, value: String? = null, offset: Int = 0, requestId: String? = null): ByteArray {
        val json = JSONObject().put("action", action)
        if (value != null) json.put(if (action == "search") "query" else "id", value)
        if (action == "browse" || action == "search") json.put("offset", offset)
        if (requestId != null) json.put("requestId", requestId.take(48))
        return json.toString().toByteArray(Charsets.UTF_8)
    }

    fun riderRequest(requestId: String, message: String): ByteArray = JSONObject()
        .put("action", "riderRequest")
        .put("requestId", requestId.take(48))
        .put("id", message.take(90))
        .toString()
        .toByteArray(Charsets.UTF_8)

    fun karaokeSubscription(enabled: Boolean): ByteArray = JSONObject()
        .put("action", "karaokeSubscribe")
        .put("enabled", enabled)
        .toString()
        .toByteArray(Charsets.UTF_8)

    fun resetTablet(commandId: String): ByteArray = JSONObject()
        .put("kind", "driverCommand")
        .put("action", "resetForNextPassenger")
        .put("commandId", commandId.take(48))
        .toString()
        .toByteArray(Charsets.UTF_8)

    fun driverCommandResult(commandId: String, succeeded: Boolean): ByteArray = JSONObject()
        .put("action", "driverCommandResult")
        .put("commandId", commandId.take(48))
        .put("succeeded", succeeded)
        .toString()
        .toByteArray(Charsets.UTF_8)
}
