package com.ridecompanion.app

enum class ReadinessLevel { READY, ATTENTION, OPTIONAL }

enum class ReadinessAction {
    NONE,
    START_BRIDGE,
    FIX_BLUETOOTH,
    REQUEST_NOTIFICATIONS,
    NOTIFICATION_ACCESS,
    LIVE_UPDATES,
    BATTERY_SETTINGS,
    CHECK_UPDATE,
}

internal data class ReadinessInputs(
    val bridgeRunning: Boolean,
    val tabletConnected: Boolean,
    val bluetoothAllowed: Boolean,
    val requestAlertsAllowed: Boolean,
    val notificationAccessAllowed: Boolean,
    val liveUpdatesAllowed: Boolean,
    val batteryUnrestricted: Boolean,
    val localVersionName: String,
    val localVersionCode: Int,
    val remoteVersionName: String,
    val remoteVersionCode: Int,
    val updateReadyVersion: String = "",
    val tabletBatteryLevel: Int? = null,
    val tabletBatteryCharging: Boolean? = null,
)

data class ReadinessItem(
    val key: String,
    val title: String,
    val detail: String,
    val level: ReadinessLevel,
    val action: ReadinessAction = ReadinessAction.NONE,
    val actionLabel: String = "",
)

/** Builds the driver's pre-ride checklist from phone and tablet state. */
internal object DriverReadiness {
    fun items(input: ReadinessInputs): List<ReadinessItem> = buildList {
        add(
            if (input.bridgeRunning) {
                ReadinessItem(
                    key = "bridge",
                    title = "Phone bridge",
                    detail = "The phone bridge is running.",
                    level = ReadinessLevel.READY,
                )
            } else {
                ReadinessItem(
                    key = "bridge",
                    title = "Phone bridge",
                    detail = "The phone bridge is off. Start it before pickup.",
                    level = ReadinessLevel.ATTENTION,
                    action = ReadinessAction.START_BRIDGE,
                    actionLabel = "Start bridge",
                )
            },
        )

        add(
            if (input.bluetoothAllowed) {
                ReadinessItem(
                    key = "nearby_devices",
                    title = "Nearby devices",
                    detail = "Bluetooth access is allowed.",
                    level = ReadinessLevel.READY,
                )
            } else {
                ReadinessItem(
                    key = "nearby_devices",
                    title = "Nearby devices",
                    detail = "Allow Nearby devices so the phone can find the tablet.",
                    level = ReadinessLevel.ATTENTION,
                    action = ReadinessAction.FIX_BLUETOOTH,
                    actionLabel = "Allow access",
                )
            },
        )

        add(
            if (input.requestAlertsAllowed) {
                ReadinessItem(
                    key = "request_alerts",
                    title = "Request alerts",
                    detail = "Comfort requests can reach this phone.",
                    level = ReadinessLevel.READY,
                )
            } else {
                ReadinessItem(
                    key = "request_alerts",
                    title = "Request alerts",
                    detail = "Allow request notifications so passenger requests reach you.",
                    level = ReadinessLevel.ATTENTION,
                    action = ReadinessAction.REQUEST_NOTIFICATIONS,
                    actionLabel = "Allow alerts",
                )
            },
        )

        add(
            if (input.tabletConnected) {
                ReadinessItem(
                    key = "tablet_connection",
                    title = "Tablet connection",
                    detail = "The tablet is connected to this phone.",
                    level = ReadinessLevel.READY,
                )
            } else {
                ReadinessItem(
                    key = "tablet_connection",
                    title = "Tablet connection",
                    detail = "The tablet is not connected. Keep both apps open and retry the connection.",
                    level = ReadinessLevel.ATTENTION,
                    action = ReadinessAction.START_BRIDGE,
                    actionLabel = "Retry connection",
                )
            },
        )

        val relation = AppVersionHandshake.relation(
            localIsPhone = true,
            localName = input.localVersionName,
            localCode = input.localVersionCode,
            remoteName = input.remoteVersionName,
            remoteCode = input.remoteVersionCode,
        )
        add(
            when (relation) {
                AppVersionRelation.MATCH -> ReadinessItem(
                    key = "app_versions",
                    title = "App versions",
                    detail = "Phone and tablet match on ${input.localVersionName} (build ${input.localVersionCode}).",
                    level = ReadinessLevel.READY,
                )
                AppVersionRelation.UNKNOWN -> ReadinessItem(
                    key = "app_versions",
                    title = "App versions",
                    detail = "Connect the tablet to compare app versions.",
                    level = ReadinessLevel.OPTIONAL,
                )
                else -> ReadinessItem(
                    key = "app_versions",
                    title = "App versions",
                    detail = AppVersionHandshake.mismatchMessage(
                        localIsPhone = true,
                        localName = input.localVersionName,
                        localCode = input.localVersionCode,
                        remoteName = input.remoteVersionName,
                        remoteCode = input.remoteVersionCode,
                    ),
                    level = ReadinessLevel.ATTENTION,
                    action = ReadinessAction.CHECK_UPDATE,
                    actionLabel = "Check for updates",
                )
            },
        )

        add(
            if (input.batteryUnrestricted) {
                ReadinessItem(
                    key = "background_battery",
                    title = "Background battery",
                    detail = "Android allows the bridge to run in the background.",
                    level = ReadinessLevel.READY,
                )
            } else {
                ReadinessItem(
                    key = "background_battery",
                    title = "Background battery",
                    detail = "Android may pause the bridge in the background. Set Battery usage to Unrestricted.",
                    level = ReadinessLevel.ATTENTION,
                    action = ReadinessAction.BATTERY_SETTINGS,
                    actionLabel = "Open battery settings",
                )
            },
        )

        add(
            if (input.notificationAccessAllowed) {
                ReadinessItem(
                    key = "notification_access",
                    title = "Notification access",
                    detail = "On. Adds artwork sync and optional ride-end reset.",
                    level = ReadinessLevel.READY,
                )
            } else {
                ReadinessItem(
                    key = "notification_access",
                    title = "Notification access",
                    detail = "Off. Optional for artwork sync and ride-end reset.",
                    level = ReadinessLevel.OPTIONAL,
                    action = ReadinessAction.NOTIFICATION_ACCESS,
                    actionLabel = "Enable access",
                )
            },
        )

        add(
            if (input.liveUpdatesAllowed) {
                ReadinessItem(
                    key = "live_updates",
                    title = "Live Updates",
                    detail = "On. The passenger name and ride controls stay at the top of Android.",
                    level = ReadinessLevel.READY,
                )
            } else {
                ReadinessItem(
                    key = "live_updates",
                    title = "Live Updates",
                    detail = "Off. The regular ongoing notification still works.",
                    level = ReadinessLevel.OPTIONAL,
                    action = ReadinessAction.LIVE_UPDATES,
                    actionLabel = "Open settings",
                )
            },
        )

        input.tabletBatteryLevel?.let { rawLevel ->
            val level = rawLevel.coerceIn(0, 100)
            val charging = input.tabletBatteryCharging == true
            val low = level <= 20 && !charging
            add(
                ReadinessItem(
                    key = "tablet_battery",
                    title = "Tablet battery",
                    detail = when {
                        low -> "Tablet battery is $level% and not charging. Plug it in before it runs out."
                        charging -> "Tablet battery is $level% and charging."
                        else -> "Tablet battery is $level% and not charging."
                    },
                    level = if (low) ReadinessLevel.ATTENTION else ReadinessLevel.READY,
                ),
            )
        }

        val updateVersion = input.updateReadyVersion.trim()
        if (updateVersion.isNotBlank()) {
            add(
                ReadinessItem(
                    key = "app_update",
                    title = "App update",
                    detail = "Version $updateVersion is ready. Install it after the ride.",
                    level = ReadinessLevel.OPTIONAL,
                    action = ReadinessAction.CHECK_UPDATE,
                    actionLabel = "Install update",
                ),
            )
        }
    }

    fun attentionCount(items: List<ReadinessItem>): Int = items.count { it.level == ReadinessLevel.ATTENTION }

    fun summary(items: List<ReadinessItem>): String {
        if (items.isEmpty()) return "No readiness checks are available yet."
        return when (val attention = attentionCount(items)) {
            0 -> "All required checks pass. Ready for pickup."
            1 -> "1 item needs attention before pickup."
            else -> "$attention items need attention before pickup."
        }
    }
}
