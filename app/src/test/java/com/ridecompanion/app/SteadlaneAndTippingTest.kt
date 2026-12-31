package com.ridecompanion.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SteadlaneAndTippingTest {
    @Test fun readsSteadlaneBookingAndTrackingResponseFields() {
        val booking = JSONObject("""{"id":"ride-a","status":"assigned","destination_label":"Airport","passenger_name":null}""")
        assertEquals("Airport", SteadlaneApiClient.text(booking, "dropoff_label", "destination_label"))
        assertEquals("", SteadlaneApiClient.text(booking, "passenger_name"))
        val response = JSONObject("""{"tracking":{"driverName":"Steven","etaSeconds":125,"location":{"latitude":39.1,"longitude":-84.5}}}""")
        val tracking = SteadlaneApiClient.trackingObject(response)
        assertEquals("Steven", SteadlaneApiClient.text(tracking, "driverName"))
        assertEquals(125, tracking.optInt("etaSeconds"))
        assertEquals(39.1, tracking.getJSONObject("location").getDouble("latitude"), 0.001)
    }

    @Test fun ignoresSuppressedAndFinishedBookings() {
        val rows = listOf(
            JSONObject("""{"id":"old","status":"in_progress","assigned_driver_id":"driver"}"""),
            JSONObject("""{"id":"done","status":"completed","assigned_driver_id":"driver"}"""),
            JSONObject("""{"id":"other","status":"in_progress","assigned_driver_id":"another"}"""),
            JSONObject("""{"id":"new","status":"assigned","assigned_driver_id":"driver"}"""),
        )
        assertEquals("new", SteadlaneApiClient.selectActiveBooking(rows, setOf("old"), "driver")?.optString("id"))
        assertNull(SteadlaneApiClient.selectActiveBooking(rows, setOf("old", "new"), "driver"))
    }

    @Test fun rejectsResultsFromBeforeResetOrNewerPoll() {
        assertTrue(SteadlaneApiClient.acceptsResult(3, 3, 8, 8))
        assertFalse(SteadlaneApiClient.acceptsResult(2, 3, 8, 8))
        assertFalse(SteadlaneApiClient.acceptsResult(3, 3, 7, 8))
    }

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
}
