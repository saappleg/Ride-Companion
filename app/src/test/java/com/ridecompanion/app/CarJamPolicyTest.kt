package com.ridecompanion.app

import org.junit.Assert.*
import org.junit.Test

class CarJamPolicyTest {
    @Test fun jamGuestsCannotControlPlayback() {
        val policy = CarJamPolicy { 0L }
        listOf("state", "search", "category", "browse", "browseback", "more", "queue", "vote", "unvote", "avatar").forEach { assertTrue(policy.allows(it)) }
        listOf("play", "previous", "toggle", "next", "seek", "volume", "remove", "unknown").forEach { assertFalse(policy.allows(it)) }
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

    @Test fun rideVotesPicksAndProfilesExpireTogether() {
        val policy = CarJamPolicy { 10000L }
        val guest = "0123456789abcdef"
        val song = CarJamPolicy.Request("a", "A", "Artist", guest)
        assertTrue(policy.join(guest))
        assertFalse(policy.react(guest, "avatar", "0"))
        assertTrue(policy.react(guest, "avatar", "3"))
        assertNull(policy.beginRequest(song))
        assertFalse(policy.react(guest, "vote", "a"))
        policy.finishRequest("a", true)
        repeat(2) { assertTrue(policy.react(guest, "vote", "a")) }
        assertTrue(policy.react("tablet", "vote", "a"))
        assertEquals(2, policy.voters("a").size)
        assertTrue(policy.react(guest, "unvote", "a"))
        assertEquals(setOf("tablet"), policy.voters("a"))
        policy.suggest(song, listOf(song, song.copy(id="b"), song.copy(id="c", subtitle="Other")))
        assertEquals(listOf("b"), policy.picks().map { it.id })
        policy.reset()
        assertTrue(policy.picks().isEmpty())
        assertTrue(policy.voters("a").isEmpty())
        assertEquals(setOf("tablet"), policy.profiles().keys)
    }
}
