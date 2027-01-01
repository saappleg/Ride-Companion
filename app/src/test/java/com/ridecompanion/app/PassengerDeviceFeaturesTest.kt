package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PassengerDeviceFeaturesTest {
    @Test
    fun wifiPayloadEscapesReservedCharacters() {
        val result = WifiQrCode.validate("Ride;Guest\\5", "Cafe,day\"one")

        assertTrue(result.isValid)
        assertEquals("WIFI:T:WPA;S:Ride\\;Guest\\\\5;P:Cafe\\,day\\\"one;H:false;;", result.payload)
        assertNull(result.error)
    }

    @Test
    fun openWifiPayloadDoesNotIncludePasswordField() {
        val result = WifiQrCode.validate("Guest Network", "")

        assertTrue(result.isValid)
        assertEquals("WIFI:T:nopass;S:Guest Network;H:false;;", result.payload)
    }

    @Test
    fun wifiValidationRejectsUnsupportedNamesAndPasswords() {
        assertEquals(WifiQrError.EMPTY_SSID, WifiQrCode.validate("", "password123").error)
        assertEquals(WifiQrError.SSID_TOO_LONG, WifiQrCode.validate("a".repeat(33), "password123").error)
        assertEquals(WifiQrError.PASSWORD_LENGTH, WifiQrCode.validate("Guest", "short").error)
        assertEquals(WifiQrError.PASSWORD_CONTROL_CHARACTER, WifiQrCode.validate("Guest", "password\n123").error)
        assertTrue(WifiQrCode.validate("Guest", "a".repeat(64)).isValid)
    }

    @Test
    fun websitePolicyAcceptsOnlyEachSitesApprovedHttpsHosts() {
        assertTrue(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "https://m.youtube.com/"))
        assertTrue(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "https://youtu.be/video-id"))
        assertTrue(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "https://www.youtube-nocookie.com/embed/video-id"))
        assertTrue(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com/"))
        assertTrue(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com/weather/today"))
        assertTrue(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://m.weather.com/"))

        assertFalse(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "http://youtube.com/"))
        assertFalse(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "https://youtube.com.evil.example/"))
        assertFalse(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "https://youtube.com:444/"))
        assertFalse(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "https://youtube.com@evil.example/"))
        assertFalse(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://evilweather.com/"))
        assertFalse(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com.evil.example/"))
        assertFalse(PassengerWebsiteUrlPolicy.allows(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com:444/"))
        assertFalse(PassengerWebsiteUrlPolicy.allows("other", "https://weather.com/"))
    }

    @Test
    fun onlyWeatherOriginCanRequestGeolocation() {
        assertTrue(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com"))
        assertTrue(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://m.weather.com/"))

        assertFalse(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_YOUTUBE, "https://youtube.com"))
        assertFalse(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_WEATHER, "http://weather.com"))
        assertFalse(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com.evil.example"))
        assertFalse(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com:444"))
        assertFalse(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com/path"))
        assertFalse(PassengerWebsiteUrlPolicy.allowsGeolocation(PassengerYoutubeActivity.SITE_ID_WEATHER, "https://weather.com/?q=local"))
    }

    @Test
    fun topLevelWebsiteNavigationsAllowOnlyGetRequests() {
        assertTrue(PassengerWebsiteUrlPolicy.permitsTopLevelMethod("GET"))
        assertTrue(PassengerWebsiteUrlPolicy.permitsTopLevelMethod("get"))
        assertFalse(PassengerWebsiteUrlPolicy.permitsTopLevelMethod("POST"))
        assertFalse(PassengerWebsiteUrlPolicy.permitsTopLevelMethod("PUT"))
        assertFalse(PassengerWebsiteUrlPolicy.permitsTopLevelMethod("DELETE"))
    }

    @Test
    fun resetCommandWithPhoneExpiryIsNotRejectedByTabletClock() {
        // A tablet clock that runs ahead of the phone must not reject a valid reset.
        assertTrue(
            passengerResetCommandIsFresh(
                hasExpiry = true,
                commandId = "1767260000000",
                nowMs = 1_767_260_060_000,
            ),
        )
        // Older phone builds without an expiry keep the short request-time window.
        assertTrue(
            passengerResetCommandIsFresh(
                hasExpiry = false,
                commandId = "1767260000000",
                nowMs = 1_767_260_004_000,
            ),
        )
        assertFalse(
            passengerResetCommandIsFresh(
                hasExpiry = false,
                commandId = "1767260000000",
                nowMs = 1_767_260_010_000,
            ),
        )
    }

    @Test
    fun resetCommandRetriesDistinguishPendingFromCompletedResets() {
        assertEquals(
            PassengerResetCommandDisposition.COMPLETED,
            passengerResetCommandDisposition(
                "reset-1",
                completedCommandId = "reset-1",
                pendingCommandId = null,
                appliedCommandId = null,
            ),
        )
        assertEquals(
            PassengerResetCommandDisposition.PENDING,
            passengerResetCommandDisposition(
                "reset-2",
                completedCommandId = "reset-1",
                pendingCommandId = "reset-2",
                appliedCommandId = null,
            ),
        )
        assertEquals(
            PassengerResetCommandDisposition.PENDING,
            passengerResetCommandDisposition(
                "reset-3",
                completedCommandId = "reset-1",
                pendingCommandId = null,
                appliedCommandId = "reset-3",
            ),
        )
        assertEquals(
            PassengerResetCommandDisposition.NEW,
            passengerResetCommandDisposition(
                "reset-4",
                completedCommandId = "reset-1",
                pendingCommandId = "reset-2",
                appliedCommandId = "reset-3",
            ),
        )
    }

    @Test
    fun resetCommandHistoryRecognizesOlderCompletedCommandsAndStaysBounded() {
        assertEquals(
            PassengerResetCommandDisposition.COMPLETED,
            passengerResetCommandDisposition(
                commandId = "1710000000001",
                completedCommandId = "1710000000002",
                pendingCommandId = null,
                appliedCommandId = null,
                completedCommandIds = setOf("1710000000001", "1710000000002"),
            ),
        )
        assertEquals(
            setOf("3", "4", "5"),
            boundedPassengerResetCommandHistory(setOf("1", "2", "3", "4"), "5", maxEntries = 3),
        )
    }
}
