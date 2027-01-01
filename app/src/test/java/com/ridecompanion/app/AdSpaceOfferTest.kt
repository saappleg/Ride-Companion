package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdSpaceOfferTest {
    @Test fun twoMonthlyPlansMatchTheOffer() {
        assertEquals(2, AdSpaceOffer.plans.size)
        val youProvide = AdSpaceOffer.plans[0]
        assertEquals("$10", youProvide.price)
        assertEquals("/month", youProvide.period)
        assertEquals("You provide the ad", youProvide.title)
        val weCreate = AdSpaceOffer.plans[1]
        assertEquals("$20", weCreate.price)
        assertEquals("/month", weCreate.period)
        assertEquals("We create the ad", weCreate.title)
    }

    @Test fun advertiseUrlUsesTheConfiguredHttpsRelay() {
        assertEquals(
            "https://relay.example.workers.dev/advertise",
            AdSpaceOffer.advertiseUrl("https://relay.example.workers.dev/"),
        )
        assertEquals(
            "https://relay.example.workers.dev/advertise",
            AdSpaceOffer.advertiseUrl("  https://relay.example.workers.dev  "),
        )
    }

    @Test fun advertiseUrlFallsBackToThePublishedRelay() {
        for (value in listOf("", "   ", "http://relay.example.workers.dev", "https://relay.example.workers.dev/path", "https://bad host")) {
            assertEquals(
                AdSpaceOffer.DEFAULT_RELAY_ORIGIN + "/advertise",
                AdSpaceOffer.advertiseUrl(value),
            )
        }
        assertTrue(AdSpaceOffer.DEFAULT_RELAY_ORIGIN.startsWith("https://"))
    }

    @Test fun displayAddressFitsCardWithoutScheme() {
        assertEquals(
            "relay.example.workers.dev/advertise",
            AdSpaceOffer.displayAddress("https://relay.example.workers.dev/advertise"),
        )
        assertFalse(AdSpaceOffer.displayAddress("https://relay.example.workers.dev/advertise").contains("://"))
    }
}
