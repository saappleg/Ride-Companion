package com.ridecompanion.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

class InternetBridgeProtocolTest {
    @Test fun credentialsUseRandomUnpredictableTokensAndHttpsRelay() {
        val first = InternetBridgeProtocol.newCredentials("https://relay.example.workers.dev/")
        val second = InternetBridgeProtocol.newCredentials("https://relay.example.workers.dev/")
        assertNotNull(first)
        assertNotNull(second)
        assertEquals("https://relay.example.workers.dev", first!!.relayUrl)
        assertTrue(InternetBridgeProtocol.isValidCredentials(first))
        for (value in listOf(first.roomId, first.relayToken, first.encryptionKey)) {
            assertEquals(43, value.length)
        }
        assertFalse(first.roomId == second!!.roomId)
        assertFalse(first.relayToken == second.relayToken)
        assertFalse(first.encryptionKey == second.encryptionKey)
    }

    @Test fun relayUrlMustBeABareHttpsOrigin() {
        assertEquals("https://relay.example.workers.dev", InternetBridgeProtocol.validRelayUrl(" https://Relay.Example.Workers.Dev/ "))
        for (bad in listOf(
            "",
            "http://relay.example.workers.dev",
            "https://relay.example.workers.dev/path",
            "https://relay.example.workers.dev?x=1",
            "https://user:pass@relay.example.workers.dev",
            "https://relay.example.workers.dev:8443",
            "https://localhost",
            "wss://relay.example.workers.dev",
        )) {
            assertNull(bad, InternetBridgeProtocol.validRelayUrl(bad))
        }
        assertNull(InternetBridgeProtocol.newCredentials("http://relay.example.workers.dev"))
    }

    @Test fun handshakeRoundTripsAndRejectsMalformedPayloads() {
        val credentials = InternetBridgeProtocol.newCredentials("https://relay.example.workers.dev")!!
        val handshake = InternetBridgeProtocol.encodeHandshake(credentials)
        assertEquals(InternetBridgeProtocol.HANDSHAKE_KIND, handshake.optString("kind"))
        assertEquals(credentials, InternetBridgeProtocol.parseHandshake(handshake))

        assertNull(InternetBridgeProtocol.parseHandshake(JSONObject(handshake.toString()).put("kind", "player")))
        assertNull(InternetBridgeProtocol.parseHandshake(JSONObject(handshake.toString()).put("roomId", "short")))
        assertNull(InternetBridgeProtocol.parseHandshake(JSONObject(handshake.toString()).put("token", "")))
        assertNull(InternetBridgeProtocol.parseHandshake(JSONObject(handshake.toString()).put("key", "x".repeat(42))))
        assertNull(InternetBridgeProtocol.parseHandshake(JSONObject(handshake.toString()).put("key", "!".repeat(43))))
        assertNull(InternetBridgeProtocol.parseHandshake(JSONObject(handshake.toString()).put("relayUrl", "http://relay.example.workers.dev")))
    }

    @Test fun encryptedEnvelopeRoundTripsAndRejectsTampering() {
        val credentials = InternetBridgeProtocol.newCredentials("https://relay.example.workers.dev")!!
        val command = JSONObject().put("action", "search").put("query", "fictional song").toString()
        val envelope = InternetBridgeProtocol.encrypt(command, credentials.encryptionKey)
        assertNotNull(envelope)
        assertTrue(envelope!!.length <= InternetBridgeProtocol.MAX_ENVELOPE_CHARACTERS)
        assertEquals(command, InternetBridgeProtocol.decrypt(envelope, credentials.encryptionKey))

        val parsed = JSONObject(envelope)
        assertEquals(1, parsed.getInt("v"))
        assertTrue(parsed.getString("n").isNotEmpty())
        assertTrue(parsed.getString("c").isNotEmpty())

        val tampered = JSONObject(envelope).put("c", parsed.getString("c").dropLast(2) + "AA").toString()
        assertNull(InternetBridgeProtocol.decrypt(tampered, credentials.encryptionKey))
        val otherKey = InternetBridgeProtocol.newCredentials("https://relay.example.workers.dev")!!.encryptionKey
        assertNull(InternetBridgeProtocol.decrypt(envelope, otherKey))
        assertNull(InternetBridgeProtocol.decrypt("not json", credentials.encryptionKey))
        assertNull(InternetBridgeProtocol.decrypt(JSONObject(envelope).put("v", 2).toString(), credentials.encryptionKey))
        assertNull(InternetBridgeProtocol.encrypt(command, "not-a-key"))
    }

    @Test fun oversizedPayloadsAreNotEncrypted() {
        val credentials = InternetBridgeProtocol.newCredentials("https://relay.example.workers.dev")!!
        val huge = "x".repeat(InternetBridgeProtocol.MAX_ENVELOPE_CHARACTERS + 1)
        assertNull(InternetBridgeProtocol.encrypt(huge, credentials.encryptionKey))
    }

    @Test fun encryptUsesAFreshNonceEveryTime() {
        val credentials = InternetBridgeProtocol.newCredentials("https://relay.example.workers.dev")!!
        val first = InternetBridgeProtocol.encrypt("same", credentials.encryptionKey, SecureRandom())!!
        val second = InternetBridgeProtocol.encrypt("same", credentials.encryptionKey, SecureRandom())!!
        assertFalse(first == second)
    }
}
