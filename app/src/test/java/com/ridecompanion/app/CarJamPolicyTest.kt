package com.ridecompanion.app

import org.junit.Assert.*
import org.junit.Test

class CarJamPolicyTest {
    @Test fun jamGuestsCannotControlPlayback() {
        val policy = CarJamPolicy { 0L }
        listOf("state", "search", "category", "browse", "browseback", "more", "queue").forEach { assertTrue(policy.allows(it)) }
        listOf("play", "previous", "toggle", "next", "seek", "volume", "remove", "vote", "unknown").forEach { assertFalse(policy.allows(it)) }
    }

    @Test fun requestsCountOnlyWhenConfirmedAndUnknownDeliveryCannotDuplicate() {
        var now = 0L
        val policy = CarJamPolicy { now }
        val first = CarJamPolicy.Request("a", "Fictional song", "Test artist")
        assertNull(policy.beginRequest(first))
        assertTrue(policy.requests().isEmpty())
        policy.finishRequest(first.id, null)
        now += 2_000
        assertNotNull(policy.beginRequest(first))
        assertTrue(policy.requests().isEmpty())
        val second = first.copy(id = "b")
        assertNull(policy.beginRequest(second))
        policy.finishRequest(second.id, true)
        assertEquals(listOf(second), policy.requests())
        policy.reset()
        assertTrue(policy.requests().isEmpty())
        assertNull(policy.beginRequest(first))
    }

    @Test fun failedDeliveryCanRetryAndRequestsAreBounded() {
        var now = 0L
        val policy = CarJamPolicy { now }
        val request = CarJamPolicy.Request("a", "Fictional song", "Test artist")
        assertNull(policy.beginRequest(request))
        policy.finishRequest(request.id, false)
        assertNotNull(policy.beginRequest(request)) // throttle, not a permanent duplicate
        now += 2_000
        assertNull(policy.beginRequest(request))
        policy.finishRequest(request.id, false)
        repeat(CarJamPolicy.MAX_REQUESTS) { i ->
            now += 2_000
            val next = request.copy(id = "test-$i")
            assertNull(policy.beginRequest(next))
            policy.finishRequest(next.id, true)
        }
        now += 2_000
        assertEquals(CarJamPolicy.MAX_REQUESTS, policy.requests().size)
        assertNotNull(policy.beginRequest(request))
        assertTrue(policy.allowSearch())
        assertFalse(policy.allowSearch())
        now += 2_000
        assertTrue(policy.allowSearch())
    }
}
