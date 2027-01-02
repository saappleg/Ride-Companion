package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SteadlaneAndTippingTest {
    @Test fun normalizesTipQrPayloads() {
        assertEquals("https://venmo.com/u/steven-driver", TippingSupport.normalizeQrPayload(TipMethod.VENMO, "@steven-driver"))
        assertEquals("https://venmo.com/custom", TippingSupport.normalizeQrPayload(TipMethod.VENMO, "https://venmo.com/custom"))
        assertEquals("https://cash.app/\$stevenrides", TippingSupport.normalizeQrPayload(TipMethod.CASHAPP, "\$stevenrides"))
        assertEquals("https://paypal.me/stevenrides", TippingSupport.normalizeQrPayload(TipMethod.PAYPAL, "paypal.me/stevenrides"))
        assertEquals("steven@example.com", TippingSupport.normalizeQrPayload(TipMethod.ZELLE, "steven@example.com"))
    }

    @Test fun filtersBlankTipOptions() {
        val options = TippingSupport.configuredOptions(
            mapOf(
                "driver_tip_venmo" to "@steven",
                "driver_tip_cashapp" to "   ",
                "driver_tip_zelle" to "555-0100",
            ),
        )
        assertEquals(listOf(TipMethod.VENMO, TipMethod.ZELLE), options.map { it.method })
    }

    @Test fun validatesOnlyHttpsTrackingUrls() {
        assertEquals("https://steadlane.now/track/abc123", SteadlaneRideSupport.normalizeTrackingUrl("steadlane.now/track/abc123"))
        assertEquals("https://steadlane.now/track/abc123", SteadlaneRideSupport.normalizeTrackingUrl("https://steadlane.now/track/abc123"))
        assertNull(SteadlaneRideSupport.normalizeTrackingUrl("http://steadlane.now/track/abc123"))
        assertNull(SteadlaneRideSupport.normalizeTrackingUrl("javascript:alert(1)"))
        assertFalse(SteadlaneRideSupport.isValidTrackingUrl(""))
    }

    @Test fun roundTripsSteadlaneStateAndCapsPoints() {
        var state = SteadlaneRideState(
            active = true,
            trackingUrl = "https://steadlane.now/track/trip42",
            destination = "CVG Airport",
            etaMinutes = 25,
            startedAtMs = 1_000_000L,
            lastUpdatedAtMs = 1_120_000L,
        )
        repeat(150) { i ->
            state = SteadlaneRideSupport.appendPoint(state, 39.1 + i * 0.001, -84.5 - i * 0.001, 1_120_000L + i)
        }
        val decoded = SteadlaneRideSupport.decodeJson(SteadlaneRideSupport.encodeJson(state))
        assertTrue(decoded.active)
        assertEquals("CVG Airport", decoded.destination)
        assertEquals(25, decoded.etaMinutes)
        assertEquals("https://steadlane.now/track/trip42", decoded.trackingUrl)
        assertEquals(SteadlaneRideSupport.MAX_ROUTE_POINTS, decoded.routePoints.size)
    }

    @Test fun computesBoundedProgressAndElapsedTime() {
        assertEquals("10 min", SteadlaneRideSupport.formatElapsed(0L + 1000L, 601_000L))
        assertEquals(0.5f, SteadlaneRideSupport.computeProgress(1000L, 20, 601_000L), 0.01f)
        assertEquals(0.96f, SteadlaneRideSupport.computeProgress(1000L, 10, 1_200_000L), 0.01f)
    }

    @Test fun resetsPassengerSessionWhenBookingEnds() {
        assertTrue(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = false,
            previousActive = true,
            previousBookingId = "ride-a",
            newBookingId = "",
            lastResetBookingId = "",
        ))
    }

    @Test fun resetsPassengerSessionWhenActiveBookingChanges() {
        assertTrue(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = true,
            previousActive = true,
            previousBookingId = "ride-a",
            newBookingId = "ride-b",
            lastResetBookingId = "",
        ))
    }

    @Test fun keepsPassengerSessionForSameOrFirstBooking() {
        assertFalse(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = true,
            previousActive = true,
            previousBookingId = "ride-a",
            newBookingId = "ride-a",
            lastResetBookingId = "",
        ))
        assertFalse(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = true,
            previousActive = false,
            previousBookingId = "",
            newBookingId = "ride-a",
            lastResetBookingId = "",
        ))
    }

    @Test fun doesNotResetPassengerSessionTwiceForSameBooking() {
        assertFalse(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = false,
            previousActive = true,
            previousBookingId = "ride-a",
            newBookingId = "",
            lastResetBookingId = "ride-a",
        ))
        assertFalse(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = true,
            previousActive = true,
            previousBookingId = "ride-a",
            newBookingId = "ride-b",
            lastResetBookingId = " ride-a ",
        ))
    }

    @Test fun ignoresBlankBookingIdsForPassengerReset() {
        assertFalse(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = false,
            previousActive = true,
            previousBookingId = "",
            newBookingId = "",
            lastResetBookingId = "",
        ))
        assertFalse(shouldResetPassengerSessionForSteadlaneSync(
            resultActive = true,
            previousActive = true,
            previousBookingId = "ride-a",
            newBookingId = "  ",
            lastResetBookingId = "",
        ))
    }
}
