package com.ridecompanion.app

import org.junit.Assert.*
import org.junit.Test

class CarJamRelayCapabilityTest {
    @Test fun legacyWorkerAndMalformedOrPartialCapabilitiesFailClosed() {
        val invalid = listOf(
            """{"status":"ok"}""", // current old Worker response
            """{"status":"ok","capabilities":{}}""",
            """{"status":"ok","capabilities":{"carJamVersion":"1","carJamMaxGuests":5}}""",
            """{"status":"ok","capabilities":{"carJamVersion":1,"carJamMaxGuests":1}}""",
            """{"status":"ok","capabilities":{"carJamVersion":2,"carJamMaxGuests":5}}""",
            """{"status":"error","capabilities":{"carJamVersion":1,"carJamMaxGuests":5}}""",
            "not JSON",
        )
        invalid.forEach { assertFalse(CarJamRelayCapability.supportsHealth(200, it)) }
        assertFalse(CarJamRelayCapability.supportsUpgrade(null))
        assertFalse(CarJamRelayCapability.supportsUpgrade("2"))
    }

    @Test fun compatibleWorkerRequiresBothHealthyCapabilityAndRoomUpgradeVersion() {
        val current = """{"status":"ok","capabilities":{"carJamVersion":1,"carJamMaxGuests":5}}"""
        assertTrue(CarJamRelayCapability.supportsHealth(200, current))
        assertFalse(CarJamRelayCapability.supportsHealth(503, current))
        assertTrue(CarJamRelayCapability.supportsUpgrade("1"))
    }
}
