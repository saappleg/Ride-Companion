package com.ridecompanion.app.ui.expressive

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ridecompanion.app.DriverReadiness
import com.ridecompanion.app.R
import com.ridecompanion.app.ReadinessAction
import com.ridecompanion.app.ReadinessItem
import com.ridecompanion.app.ReadinessLevel
import java.text.DateFormat
import java.util.Date

data class PhoneDriverConsoleState(
    val pairingCode: String,
    val accessStatus: String,
    val accessLabel: String,
    val bridgeStatus: String,
    val passengerNotificationStatus: String,
    val passengerNotificationLabel: String,
    val resetStatus: String,
    val automaticResetEnabled: Boolean,
    val weatherStatus: String,
    val currentRiderName: String = "",
    val liveUpdateStatus: String = "",
    val liveUpdateLabel: String = "",
    val crashLogStatus: String = "",
    val updateStatus: String = "",
    val updateActionLabel: String = "",
    val updateActionEnabled: Boolean = true,
    val tabletConnectionStatus: String = "",
    val musicQr: ImageBitmap? = null,
    val musicQrStatus: String = "",
    val karaokeSyncAdjustmentMs: Int = 0,
    val steadlaneRideActive: Boolean = false,
    val steadlaneRideStatus: String = "",
    val steadlaneAccountConnected: Boolean = false,
    val steadlaneAccountEmail: String = "",
    val readinessItems: List<ReadinessItem> = emptyList(),
    val tabletBatteryLevel: Int? = null,
    val tabletBatteryCharging: Boolean? = null,
    val tabletBatteryUpdatedAtMs: Long = 0L,
    val nextPassengerUndoSeconds: Int = 0,
)

data class PhoneDriverConsoleActions(
    val onPreviewTablet: () -> Unit,
    val onNotificationAccess: () -> Unit,
    val onLiveUpdateSettings: () -> Unit,
    val onStartBridge: () -> Unit,
    val onCreatePairingCode: () -> Unit,
    val onRequestNotifications: () -> Unit,
    val onAutomaticResetChanged: (Boolean) -> Unit,
    val onNextPassenger: () -> Unit,
    val onEditProfile: () -> Unit,
    val onEditMusicPicks: () -> Unit,
    val onEditLocalGuide: () -> Unit,
    val onRefreshWeather: () -> Unit,
    val onKaraokeSyncAdjustmentChanged: (Int) -> Unit,
    val onResetKaraokeSyncAdjustment: () -> Unit,
    val onEditSteadlaneRide: () -> Unit = {},
    val onEndSteadlaneRide: () -> Unit = {},
    val onConnectSteadlane: () -> Unit = {},
    val onSyncSteadlaneNow: () -> Unit = {},
    val onSignOutSteadlane: () -> Unit = {},
    val onShareCrashLog: () -> Unit = {},
    val onUpdateAction: () -> Unit = {},
    val onReadinessAction: (ReadinessAction) -> Unit = {},
    val onUndoNextPassenger: () -> Unit = {},
)

fun interface PhoneConsoleCopy {
    fun text(key: String): String
}

private enum class PhoneConsoleSection(
    val labelKey: String,
    @DrawableRes val iconResource: Int,
) {
    OVERVIEW("Overview", R.drawable.ic_tab_home),
    CONNECT("Connect", R.drawable.ic_tab_music),
    RIDE("Ride", R.drawable.ic_tab_comfort),
    PROFILE("Profile", R.drawable.ic_tab_info),
}

@Composable
fun PhoneDriverConsole(
    state: PhoneDriverConsoleState,
    copy: PhoneConsoleCopy,
    actions: PhoneDriverConsoleActions,
    modifier: Modifier = Modifier,
    initialSection: String = "OVERVIEW",
) {
    var selectedSection by rememberSaveable(initialSection) {
        mutableStateOf(PhoneConsoleSection.entries.firstOrNull { it.name == initialSection.uppercase() } ?: PhoneConsoleSection.OVERVIEW)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                NextPassengerAction(
                    status = statusOrFallback(
                        state.resetStatus,
                        "Tap Next passenger after the rider exits to reset the tablet.",
                    ),
                    undoSeconds = state.nextPassengerUndoSeconds,
                    copy = copy,
                    onClick = actions.onNextPassenger,
                    onUndo = actions.onUndoNextPassenger,
                )
                FrostedGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tint = MaterialTheme.colorScheme.surface,
                ) {
                    NavigationBar(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        windowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    ) {
                        PhoneConsoleSection.entries.forEach { section ->
                            NavigationBarItem(
                                selected = selectedSection == section,
                                onClick = { selectedSection = section },
                                icon = {
                                    Icon(
                                        painter = painterResource(section.iconResource),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                },
                                label = { Text(copy.text(section.labelKey)) },
                                alwaysShowLabel = true,
                            )
                        }
                    }
                }
            }
        },
    ) { contentPadding ->
        // A deep scroll on one destination must not hide the next page's status and actions.
        val sectionScroll = key(selectedSection) { rememberScrollState() }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .verticalScroll(sectionScroll)
                .padding(horizontal = 22.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            when (selectedSection) {
                PhoneConsoleSection.OVERVIEW -> OverviewPage(state, copy, actions)
                PhoneConsoleSection.CONNECT -> ConnectPage(state, copy, actions)
                PhoneConsoleSection.RIDE -> RidePage(state, copy, actions)
                PhoneConsoleSection.PROFILE -> ProfilePage(state, copy, actions)
            }
        }
    }
}

@Composable
private fun ColumnScope.OverviewPage(
    state: PhoneDriverConsoleState,
    copy: PhoneConsoleCopy,
    actions: PhoneDriverConsoleActions,
) {
    PageHeading(
        title = copy.text("Driver setup"),
        description = copy.text("Check the tablet connection and passenger alerts before each ride."),
    )

    if (state.readinessItems.isNotEmpty()) {
        ReadinessSection(state.readinessItems, copy, actions)
    }

    StatusWell(
        label = copy.text("Phone bridge"),
        message = statusOrFallback(state.bridgeStatus, "The phone bridge has not been started yet."),
        copy = copy,
    )
    StatusWell(
        label = copy.text("Tablet connection"),
        message = statusOrFallback(state.tabletConnectionStatus, "Tablet connection has not been checked yet."),
        copy = copy,
    )
    TabletBatteryWell(state, copy)
    RequestAlerts(state, copy, actions)

    ConsoleSection(
        title = copy.text("App updates"),
        description = copy.text("Ride Companion checks for updates in the background and downloads new versions automatically. Android asks you to confirm the install."),
    ) {
        StatusWell(
            label = copy.text("Update status"),
            message = statusOrFallback(
                state.updateStatus,
                "Tap Check for update to look for a new version.",
            ),
            copy = copy,
        )
        OutlinedButton(
            onClick = actions.onUpdateAction,
            enabled = state.updateActionEnabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text(state.updateActionLabel.ifBlank { "Check for update" }))
        }
    }

    ConsoleSection(
        title = copy.text("Current passenger"),
        description = copy.text("Use Set name or Change name in the Ride Companion notification to update the tablet welcome screen."),
    ) {
        StatusWell(
            label = copy.text("Current passenger"),
            message = state.currentRiderName.ifBlank {
                "No passenger name has been entered. The tablet will show the generic welcome."
            },
            copy = copy,
        )
    }

    ConsoleSection(
        title = copy.text("Tablet pairing"),
        description = copy.text("Enter this code on the passenger tablet."),
    ) {
        if (state.pairingCode.isBlank()) {
            StatusWell(
                label = copy.text("Pairing code"),
                message = "A pairing code is not available yet.",
                copy = copy,
            )
        } else {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        copy.text("Pairing code"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        state.pairingCode,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Button(
            onClick = actions.onStartBridge,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Start / retry phone bridge"))
        }
    }

    var showGuide by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { showGuide = !showGuide }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(copy.text("First-time setup") + if (showGuide) "  −" else "  +")
    }
    if (showGuide) {
        ConsoleSection(
            title = copy.text("First-time setup"),
            description = copy.text("Tablet search requires the separate BitChord for Ride Companion app."),
        ) {
            SetupStep(number = "1", text = copy.text("Open BitChord for Ride Companion, connect Android Auto, and start playback."))
            SetupStep(number = "2", text = copy.text("Start the phone bridge and allow Nearby devices."))
            SetupStep(number = "3", text = copy.text("Enter the pairing code on the tablet."))
            SetupStep(number = "4", text = copy.text("Allow request notifications to receive comfort requests."))
            StatusWell(
                label = copy.text("Notification access"),
                message = statusOrFallback(state.accessStatus, "Optional for BitChord artwork, playback status and ride-end reset."),
                copy = copy,
            )
        }

    }
    OutlinedButton(
        onClick = actions.onPreviewTablet,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Text(copy.text("Preview tablet"))
    }
}

@Composable
private fun ColumnScope.ConnectPage(
    state: PhoneDriverConsoleState,
    copy: PhoneConsoleCopy,
    actions: PhoneDriverConsoleActions,
) {
    var confirmReplacement by rememberSaveable { mutableStateOf(false) }
    if (confirmReplacement) {
        AlertDialog(
            onDismissRequest = { confirmReplacement = false },
            title = { Text(copy.text("Disconnect the tablet and replace the code?")) },
            text = {
                Text(copy.text("This stops the phone bridge and clears all tablet pairings. Restart the bridge and enter the new code on each tablet to reconnect."))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReplacement = false
                    actions.onCreatePairingCode()
                }) { Text(copy.text("Disconnect and replace")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplacement = false }) { Text(copy.text("Cancel")) }
            },
        )
    }
    PageHeading(
        title = copy.text("Connect"),
        description = copy.text("Set up playback, notification access, and tablet pairing."),
    )

    ConsoleSection(
        title = copy.text("Phone bridge"),
        description = copy.text("Start the Bluetooth bridge before pairing the tablet."),
    ) {
        StatusWell(
            label = copy.text("Bridge status"),
            message = statusOrFallback(state.bridgeStatus, "The phone bridge has not been started yet."),
            copy = copy,
        )
        Button(
            onClick = actions.onStartBridge,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Start / retry phone bridge"))
        }
    }

    ConsoleSection(
        title = copy.text("Karaoke lyric timing"),
        description = copy.text("Adjust when tablet lyrics appear to match the audio heard through the head unit."),
    ) {
        Text(
            copy.text("For timed lyrics, enable synced lyrics in BitChord on the OnePlus 13. Audio continues through Android Auto."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val adjustment = state.karaokeSyncAdjustmentMs.coerceIn(-1_500, 1_500)
        val amount = when {
            adjustment > 0 -> "+${adjustment} ms · ${copy.text("Later")}"
            adjustment < 0 -> "${adjustment} ms · ${copy.text("Earlier")}"
            else -> "0 ms · ${copy.text("Default")}"
        }
        Text(amount, style = MaterialTheme.typography.titleMedium)
        val timingSlider = rememberSliderState(
            value = adjustment.toFloat(),
            steps = 29,
            trackRange = -1_500f..1_500f,
        )
        timingSlider.value = adjustment.toFloat()
        Slider(
            state = timingSlider,
            onValueChange = { actions.onKaraokeSyncAdjustmentChanged(it.toInt()) },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = copy.text("Karaoke lyric timing")
            },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(
                onClick = { actions.onKaraokeSyncAdjustmentChanged((adjustment - 100).coerceAtLeast(-1500)) },
                enabled = adjustment > -1500,
                modifier = Modifier.weight(1f),
            ) { Text("−  " + copy.text("Earlier")) }
            TextButton(
                onClick = { actions.onKaraokeSyncAdjustmentChanged((adjustment + 100).coerceAtMost(1500)) },
                enabled = adjustment < 1500,
                modifier = Modifier.weight(1f),
            ) { Text(copy.text("Later") + "  +") }
        }
        TextButton(
            onClick = actions.onResetKaraokeSyncAdjustment,
            enabled = adjustment != 0,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(copy.text("Reset timing"))
        }
    }

    ConsoleSection(
        title = copy.text("Pairing status"),
        description = copy.text("Enter this code on the passenger tablet."),
    ) {
        if (state.pairingCode.isBlank()) {
            StatusWell(
                label = copy.text("Pairing code"),
                message = "A pairing code is not available yet.",
                copy = copy,
            )
        } else {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(copy.text("Pairing code"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(state.pairingCode, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        OutlinedButton(
            onClick = { confirmReplacement = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Replace pairing code"))
        }
    }

    ConsoleSection(
        title = copy.text("Notification access"),
        description = copy.text("Android confirms this protected permission in its own settings screen."),
    ) {
        StatusWell(
            label = copy.text("Playback status and artwork"),
            message = statusOrFallback(
                state.accessStatus,
                "Optional: enable notification access for BitChord artwork/status sync and ride-end reset. Search and song playback work without it.",
            ),
            copy = copy,
        )
        Button(
            onClick = actions.onNotificationAccess,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text(state.accessLabel.ifBlank { "Enable notification access" }))
        }
    }

    ConsoleSection(
        title = copy.text("Live Updates"),
        description = copy.text("Shows the ride at the top of Android so you can set the passenger name anytime."),
    ) {
        StatusWell(
            label = "Live Update status",
            message = statusOrFallback(state.liveUpdateStatus, "Live Update availability has not been checked yet."),
            copy = copy,
        )
        OutlinedButton(
            onClick = actions.onLiveUpdateSettings,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text(state.liveUpdateLabel.ifBlank { "Open notification settings" }))
        }
    }

    ConsoleSection(
        title = copy.text("Music control QR"),
        description = copy.text("Let passengers scan this code to open the same Jam session as the tablet."),
    ) {
        state.musicQr?.let { qr ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .size(220.dp)
                        .semantics { contentDescription = copy.text("Music control QR code") },
                    shape = MaterialTheme.shapes.medium,
                    color = QrCodeSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Image(
                        bitmap = qr,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                    )
                }
            }
        }
        Text(
            copy.text(state.musicQrStatus.ifBlank { "The music QR appears here when the tablet's music remote is ready." }),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    ConsoleSection(
        title = copy.text("Crash log"),
        description = copy.text("If Ride Companion closes by itself, it saves the last error on this phone or the tablet so you can share it."),
    ) {
        StatusWell(
            label = copy.text("Saved error report"),
            message = statusOrFallback(state.crashLogStatus, "No saved app errors."),
            copy = copy,
        )
        OutlinedButton(
            onClick = actions.onShareCrashLog,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Share crash log"))
        }
    }

    RequestAlerts(state, copy, actions)
}

@Composable
private fun RequestAlerts(
    state: PhoneDriverConsoleState,
    copy: PhoneConsoleCopy,
    actions: PhoneDriverConsoleActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusWell(
            label = copy.text("Comfort requests"),
            message = statusOrFallback(
                state.passengerNotificationStatus,
                "Allow request notifications to receive comfort requests.",
            ),
            copy = copy,
        )
        OutlinedButton(
            onClick = actions.onRequestNotifications,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text(state.passengerNotificationLabel.ifBlank { "Allow request notifications" }))
        }
    }
}

@Composable
private fun ColumnScope.RidePage(
    state: PhoneDriverConsoleState,
    copy: PhoneConsoleCopy,
    actions: PhoneDriverConsoleActions,
) {
    PageHeading(
        title = copy.text("Ride"),
        description = copy.text("Clear rider choices between trips without stopping BitChord."),
    )

    ConsoleSection(
        title = copy.text("Automatic ride-end reset"),
        description = copy.text("Ride-end notices may not appear on every trip, so this option is best-effort."),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).toggleable(
                value = state.automaticResetEnabled,
                role = Role.Switch,
                onValueChange = actions.onAutomaticResetChanged,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(copy.text("Reset on a ride-end notice"), style = MaterialTheme.typography.titleMedium)
                Text(
                    copy.text("Requires notification access and Nearby devices permission."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = state.automaticResetEnabled,
                onCheckedChange = null,
            )
        }
    }

    ConsoleSection(
        title = copy.text("Steadlane · Follow your ride"),
        description = copy.text("Show the ride path panel on the passenger tablet during a Steadlane trip."),
    ) {
        StatusWell(
            label = copy.text("Ride tracking"),
            message = statusOrFallback(
                state.steadlaneRideStatus,
                "No Steadlane ride is active right now.",
            ),
            copy = copy,
        )
        Button(
            onClick = if (state.steadlaneAccountConnected) actions.onSyncSteadlaneNow else actions.onConnectSteadlane,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(
                copy.text(
                    if (state.steadlaneAccountConnected) "Sync active ride from Steadlane"
                    else "Connect Steadlane account",
                ),
            )
        }
        if (state.steadlaneAccountConnected) {
            Text(
                copy.text("Connected:") + " ${state.steadlaneAccountEmail}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = actions.onSignOutSteadlane,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(copy.text("Disconnect Steadlane"))
            }
        }
        OutlinedButton(
            onClick = actions.onEditSteadlaneRide,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text(if (state.steadlaneRideActive) "Update ride details manually" else "Set ride details manually"))
        }
        if (state.steadlaneRideActive) {
            OutlinedButton(
                onClick = actions.onEndSteadlaneRide,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(copy.text("End Steadlane ride"))
            }
        }
    }

    ConsoleSection(
        title = copy.text("Reset status"),
        description = copy.text("Use Next passenger after the rider leaves."),
    ) {
        StatusWell(
            label = copy.text("Next passenger"),
            message = statusOrFallback(state.resetStatus, "Tap Next passenger after the rider exits to reset the tablet."),
            copy = copy,
        )
    }
}

@Composable
private fun ColumnScope.ProfilePage(
    state: PhoneDriverConsoleState,
    copy: PhoneConsoleCopy,
    actions: PhoneDriverConsoleActions,
) {
    PageHeading(
        title = copy.text("Profile"),
        description = copy.text("Update the details, music picks, and local information riders see."),
    )

    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column {
            EditorRow(R.drawable.ic_tab_info, copy.text("Edit passenger-facing profile"), actions.onEditProfile)
            EditorRow(R.drawable.ic_tab_music, copy.text("Set quick BitChord picks"), actions.onEditMusicPicks)
            EditorRow(R.drawable.ic_tab_home, copy.text("Edit local recommendations"), actions.onEditLocalGuide)
        }
    }

    ConsoleSection(
        title = copy.text("Local weather"),
        description = copy.text("Weather uses this phone's location automatically while the bridge is on. Refresh checks for new weather after the update window."),
    ) {
        StatusWell(
            label = copy.text("Weather status"),
            message = statusOrFallback(state.weatherStatus, "Weather has not been set up yet."),
            copy = copy,
        )
        FilledTonalButton(
            onClick = actions.onRefreshWeather,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Refresh local weather"))
        }
        Text(
            copy.text("Forecast and current conditions update in the background with MET Norway."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EditorRow(@DrawableRes icon: Int, label: String, edit: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = edit)
            .heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Icon(painterResource(R.drawable.ic_play_arrow), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReadinessSection(
    items: List<ReadinessItem>,
    copy: PhoneConsoleCopy,
    actions: PhoneDriverConsoleActions,
) {
    ConsoleSection(
        title = copy.text("Ready for a ride?"),
        description = copy.text(DriverReadiness.summary(items)),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            copy.text(item.title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            copy.text(item.detail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            copy.text(readinessLevelLabel(item.level)),
                            style = MaterialTheme.typography.labelLarge,
                            color = readinessLevelColor(item.level),
                        )
                        if (item.action != ReadinessAction.NONE && item.actionLabel.isNotBlank()) {
                            OutlinedButton(
                                onClick = { actions.onReadinessAction(item.action) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(copy.text(item.actionLabel))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun readinessLevelColor(level: ReadinessLevel): Color = when (level) {
    ReadinessLevel.READY -> MaterialTheme.colorScheme.primary
    ReadinessLevel.ATTENTION -> MaterialTheme.colorScheme.error
    ReadinessLevel.OPTIONAL -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun readinessLevelLabel(level: ReadinessLevel): String = when (level) {
    ReadinessLevel.READY -> "Ready"
    ReadinessLevel.ATTENTION -> "Needs attention"
    ReadinessLevel.OPTIONAL -> "Optional"
}

@Composable
private fun TabletBatteryWell(
    state: PhoneDriverConsoleState,
    copy: PhoneConsoleCopy,
) {
    val level = state.tabletBatteryLevel?.coerceIn(0, 100)
    val charging = state.tabletBatteryCharging == true
    val message = if (level == null) {
        copy.text("Battery level is not available yet. Connect the tablet.")
    } else {
        buildString {
            append(level)
            append("% · ")
            append(copy.text(if (charging) "Charging" else "Not charging"))
            if (level <= 20 && !charging) {
                append(". ")
                append(copy.text("Plug in the tablet before it runs out."))
            }
            if (state.tabletBatteryUpdatedAtMs > 0L) {
                append(" · ")
                append(copy.text("Checked at"))
                append(' ')
                append(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(state.tabletBatteryUpdatedAtMs)))
            }
        }
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                copy.text("Tablet battery"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun NextPassengerAction(
    status: String,
    undoSeconds: Int,
    copy: PhoneConsoleCopy,
    onClick: () -> Unit,
    onUndo: () -> Unit,
) {
    val showUndo = undoSeconds > 0
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                copy.text(status),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Button(
                onClick = if (showUndo) onUndo else onClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            ) {
                Text(
                    if (showUndo) copy.text("Undo reset") + " (${undoSeconds}s)"
                    else copy.text("Next passenger · reset tablet"),
                )
            }
        }
    }
}

@Composable
private fun PageHeading(
    title: String,
    description: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeading(
    title: String,
    description: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConsoleSection(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeading(title, description)
        content()
    }
}

@Composable
private fun StatusWell(
    label: String,
    message: String,
    copy: PhoneConsoleCopy,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(copy.text(message), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun SetupStep(
    number: String,
    text: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(number, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun statusOrFallback(value: String, fallbackKey: String): String =
    value.ifBlank { fallbackKey }
