package com.ridecompanion.app.ui.expressive

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ridecompanion.app.R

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
    val riderNameAccessStatus: String = "",
    val riderNameAccessLabel: String = "",
)

data class PhoneDriverConsoleActions(
    val onPreviewTablet: () -> Unit,
    val onNotificationAccess: () -> Unit,
    val onRideNameAccess: () -> Unit,
    val onStartBridge: () -> Unit,
    val onCreatePairingCode: () -> Unit,
    val onRequestNotifications: () -> Unit,
    val onAutomaticResetChanged: (Boolean) -> Unit,
    val onNextPassenger: () -> Unit,
    val onEditProfile: () -> Unit,
    val onEditMusicPicks: () -> Unit,
    val onEditLocalGuide: () -> Unit,
    val onRefreshWeather: () -> Unit,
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
) {
    var selectedSection by rememberSaveable { mutableStateOf(PhoneConsoleSection.OVERVIEW) }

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
                    copy = copy,
                    onClick = actions.onNextPassenger,
                )
                FrostedGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding)
                .verticalScroll(rememberScrollState())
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
        description = copy.text("BitChord for Ride Companion is a separate build from the regular BitChord app. Use it for tablet search; the tablet connects over Bluetooth."),
    )

    ConsoleSection(
        title = copy.text("Current passenger"),
        description = copy.text("This name appears on the tablet welcome screen. Use Next passenger after the rider exits."),
    ) {
        StatusWell(
            label = copy.text("Current passenger"),
            message = state.currentRiderName.ifBlank {
                "No passenger name has been captured. The tablet will show the generic welcome."
            },
            copy = copy,
        )
        Button(
            onClick = actions.onNextPassenger,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Next passenger · reset tablet"))
        }
    }

    ConsoleSection(
        title = copy.text("Passenger name access"),
        description = copy.text("Uber or Lyft must be on screen. If it does not expose a clearly labeled passenger name, the tablet keeps the generic welcome."),
    ) {
        StatusWell(
            label = copy.text("Screen name access"),
            message = statusOrFallback(
                state.riderNameAccessStatus,
                "Screen name access is still off. Turn on Ride Companion in Android Accessibility settings, then return here.",
            ),
            copy = copy,
        )
        OutlinedButton(
            onClick = actions.onRideNameAccess,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text(state.riderNameAccessLabel.ifBlank { "Allow screen name access" }))
        }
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

    ConsoleSection(
        title = copy.text("Connection status"),
        description = copy.text("See what needs attention before a ride."),
    ) {
        StatusWell(
            label = copy.text("Phone bridge"),
            message = statusOrFallback(state.bridgeStatus, "The phone bridge has not been started yet."),
            copy = copy,
        )
        StatusWell(
            label = copy.text("Notification access"),
            message = statusOrFallback(
                state.accessStatus,
                "Optional: enable this for BitChord artwork/status sync and ride-end reset. Tablet search and playback work without it.",
            ),
            copy = copy,
        )
    }

    ConsoleSection(
        title = copy.text("First-time setup"),
        description = copy.text("Open BitChord for Ride Companion, then pair the passenger tablet."),
    ) {
        SetupStep(number = "1", text = copy.text("Open BitChord for Ride Companion, connect Android Auto, and start playback."))
        SetupStep(number = "2", text = copy.text("Optional: enable notification access for BitChord artwork and status sync. Search and song playback work without it."))
        SetupStep(number = "3", text = copy.text("Start the phone bridge and allow Nearby devices."))
        SetupStep(number = "4", text = copy.text("Enter the pairing code on the tablet."))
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
            onClick = actions.onCreatePairingCode,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Create a new pairing code"))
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
        title = copy.text("Request alerts"),
        description = copy.text("Optional phone notifications when a rider sends a comfort request."),
    ) {
        StatusWell(
            label = copy.text("Request notification status"),
            message = statusOrFallback(
                state.passengerNotificationStatus,
                "Request alerts are not set up yet. Bluetooth pairing and BitChord controls work without them.",
            ),
            copy = copy,
        )
        OutlinedButton(
            onClick = actions.onRequestNotifications,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text(state.passengerNotificationLabel.ifBlank { "Allow request notifications (optional)" }))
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
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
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
                onCheckedChange = actions.onAutomaticResetChanged,
                modifier = Modifier.semantics {
                    contentDescription = copy.text("Reset on a ride-end notice")
                },
            )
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

    ConsoleSection(
        title = copy.text("Profile and music"),
        description = copy.text("These details are shown on the passenger tablet."),
    ) {
        OutlinedButton(
            onClick = actions.onEditProfile,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Edit passenger-facing profile"))
        }
        OutlinedButton(
            onClick = actions.onEditMusicPicks,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Set quick BitChord picks"))
        }
        OutlinedButton(
            onClick = actions.onEditLocalGuide,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(copy.text("Edit local recommendations"))
        }
    }

    ConsoleSection(
        title = copy.text("Local weather"),
        description = copy.text("Refresh the weather summary sent to the passenger tablet."),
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
    }
}

@Composable
private fun NextPassengerAction(
    status: String,
    copy: PhoneConsoleCopy,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(copy.text("Next passenger"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(copy.text(status), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            ) {
                Text(copy.text("Next passenger · reset tablet"))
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
