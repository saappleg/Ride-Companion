package com.ridecompanion.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessAndVersionTest {
    @Test
    fun rideSessionIsActiveForNamedRiderOrSteadlaneOrPendingReset() {
        assertFalse(RideSessionGuard.isRideSessionActive("", false, false))
        assertFalse(RideSessionGuard.isRideSessionActive("   ", false, false))
        assertFalse(RideSessionGuard.isRideSessionActive("passenger", false, false))
        assertTrue(RideSessionGuard.isRideSessionActive("Sam", false, false))
        assertTrue(RideSessionGuard.isRideSessionActive("", true, false))
        assertTrue(RideSessionGuard.isRideSessionActive("", false, true))
    }

    @Test
    fun versionRelationComparesBuildCodesFromEitherSide() {
        assertEquals(
            AppVersionRelation.MATCH,
            AppVersionHandshake.relation(true, "1.0.0-beta.5", 110, "1.0.0-beta.5", 110),
        )
        assertEquals(
            AppVersionRelation.PHONE_NEWER,
            AppVersionHandshake.relation(true, "1.0.0-beta.5", 110, "1.0.0-beta.4", 109),
        )
        assertEquals(
            AppVersionRelation.PHONE_NEWER,
            AppVersionHandshake.relation(false, "1.0.0-beta.4", 109, "1.0.0-beta.5", 110),
        )
        assertEquals(
            AppVersionRelation.TABLET_NEWER,
            AppVersionHandshake.relation(true, "1.0.0-beta.4", 109, "1.0.0-beta.5", 110),
        )
        assertEquals(
            AppVersionRelation.TABLET_NEWER,
            AppVersionHandshake.relation(false, "1.0.0-beta.5", 110, "1.0.0-beta.4", 109),
        )
        assertEquals(
            AppVersionRelation.VERSION_NAME_DIFFERS,
            AppVersionHandshake.relation(true, "1.0.0-beta.5", 110, "1.0.0-beta.5-debug", 110),
        )
        assertEquals(
            AppVersionRelation.UNKNOWN,
            AppVersionHandshake.relation(true, "1.0.0-beta.5", 110, "", 0),
        )
        assertEquals(
            AppVersionRelation.UNKNOWN,
            AppVersionHandshake.relation(true, "1.0.0-beta.5", 110, "1.0.0-beta.4", 0),
        )
    }

    @Test
    fun versionMessagesNameTheDeviceToUpdate() {
        assertEquals(
            "Update the tablet to 1.0.0-beta.5 (build 110). It is running 1.0.0-beta.4 (build 109).",
            AppVersionHandshake.mismatchMessage(true, "1.0.0-beta.5", 110, "1.0.0-beta.4", 109),
        )
        assertEquals(
            "Update the phone to 1.0.0-beta.5 (build 110). It is running 1.0.0-beta.4 (build 109).",
            AppVersionHandshake.mismatchMessage(true, "1.0.0-beta.4", 109, "1.0.0-beta.5", 110),
        )
        assertEquals(
            "Update the phone to 1.0.0-beta.5 (build 110). It is running 1.0.0-beta.4 (build 109).",
            AppVersionHandshake.mismatchMessage(false, "1.0.0-beta.5", 110, "1.0.0-beta.4", 109),
        )
        assertTrue(
            AppVersionHandshake.mismatchMessage(true, "1.0.0-beta.5", 110, "1.0.0-beta.5-debug", 110)
                .contains("Update both devices"),
        )
        assertEquals(
            "Connect the tablet to compare app versions.",
            AppVersionHandshake.mismatchMessage(true, "1.0.0-beta.5", 110, "", 0),
        )
    }

    @Test
    fun readinessPassesWhenRequiredChecksPass() {
        val items = DriverReadiness.items(readyInputs())
        assertEquals(0, DriverReadiness.attentionCount(items))
        assertEquals("All required checks pass. Ready for pickup.", DriverReadiness.summary(items))
        assertTrue(items.all { it.level == ReadinessLevel.READY })
    }

    @Test
    fun readinessFlagsRequiredProblemsAndOffersFixes() {
        val items = DriverReadiness.items(
            readyInputs().copy(
                bridgeRunning = false,
                tabletConnected = false,
                bluetoothAllowed = false,
                requestAlertsAllowed = false,
                batteryUnrestricted = false,
                remoteVersionName = "1.0.0-beta.4",
                remoteVersionCode = 109,
            ),
        )
        assertEquals(6, DriverReadiness.attentionCount(items))
        assertEquals("6 items need attention before pickup.", DriverReadiness.summary(items))
        assertEquals(ReadinessAction.START_BRIDGE, item(items, "bridge").action)
        assertEquals(ReadinessAction.FIX_BLUETOOTH, item(items, "nearby_devices").action)
        assertEquals(ReadinessAction.REQUEST_NOTIFICATIONS, item(items, "request_alerts").action)
        assertEquals(ReadinessAction.START_BRIDGE, item(items, "tablet_connection").action)
        assertEquals(ReadinessAction.BATTERY_SETTINGS, item(items, "background_battery").action)
        assertEquals(ReadinessAction.CHECK_UPDATE, item(items, "app_versions").action)
        assertTrue(item(items, "app_versions").detail.startsWith("Update the tablet to 1.0.0-beta.5 (build 110)."))
    }

    @Test
    fun optionalChecksDoNotBlockReadiness() {
        val items = DriverReadiness.items(
            readyInputs().copy(
                notificationAccessAllowed = false,
                liveUpdatesAllowed = false,
                remoteVersionName = "",
                remoteVersionCode = 0,
            ),
        )
        assertEquals(0, DriverReadiness.attentionCount(items))
        assertEquals("All required checks pass. Ready for pickup.", DriverReadiness.summary(items))
        assertEquals(ReadinessLevel.OPTIONAL, item(items, "notification_access").level)
        assertEquals(ReadinessLevel.OPTIONAL, item(items, "live_updates").level)
        assertEquals(ReadinessLevel.OPTIONAL, item(items, "app_versions").level)
        assertEquals(ReadinessAction.NOTIFICATION_ACCESS, item(items, "notification_access").action)
        assertEquals(ReadinessAction.LIVE_UPDATES, item(items, "live_updates").action)
    }

    @Test
    fun lowTabletBatteryNeedsAttentionUnlessCharging() {
        val low = DriverReadiness.items(
            readyInputs().copy(tabletBatteryLevel = 15, tabletBatteryCharging = false),
        )
        val lowBattery = item(low, "tablet_battery")
        assertEquals(ReadinessLevel.ATTENTION, lowBattery.level)
        assertEquals(1, DriverReadiness.attentionCount(low))
        assertEquals(ReadinessAction.NONE, lowBattery.action)
        assertTrue(lowBattery.detail.contains("15%"))
        assertTrue(lowBattery.detail.contains("not charging"))

        val charging = DriverReadiness.items(
            readyInputs().copy(tabletBatteryLevel = 15, tabletBatteryCharging = true),
        )
        assertEquals(ReadinessLevel.READY, item(charging, "tablet_battery").level)
        assertEquals(0, DriverReadiness.attentionCount(charging))

        val unknown = DriverReadiness.items(
            readyInputs().copy(tabletBatteryLevel = null, tabletBatteryCharging = null),
        )
        assertTrue(unknown.none { it.key == "tablet_battery" })
    }

    @Test
    fun readyUpdateIsOptionalAndInstallsAfterRide() {
        val items = DriverReadiness.items(readyInputs().copy(updateReadyVersion = "1.0.0-beta.6"))
        val update = item(items, "app_update")
        assertEquals(ReadinessLevel.OPTIONAL, update.level)
        assertEquals(ReadinessAction.CHECK_UPDATE, update.action)
        assertEquals("Install update", update.actionLabel)
        assertTrue(update.detail.contains("after the ride"))
        assertEquals(0, DriverReadiness.attentionCount(items))
    }

    private fun readyInputs() = ReadinessInputs(
        bridgeRunning = true,
        tabletConnected = true,
        bluetoothAllowed = true,
        requestAlertsAllowed = true,
        notificationAccessAllowed = true,
        liveUpdatesAllowed = true,
        batteryUnrestricted = true,
        localVersionName = "1.0.0-beta.5",
        localVersionCode = 110,
        remoteVersionName = "1.0.0-beta.5",
        remoteVersionCode = 110,
    )

    private fun item(items: List<ReadinessItem>, key: String): ReadinessItem =
        items.first { it.key == key }
}
