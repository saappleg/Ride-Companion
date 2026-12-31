package com.ridecompanion.app.ui.expressive

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ridecompanion.app.R
import java.text.DateFormat
import java.util.Date

/** Passenger sections shown in the persistent Android Auto style rail. */
enum class PassengerDockTab(@DrawableRes val iconResource: Int) {
    HOME(R.drawable.ic_tab_home),
    MUSIC(R.drawable.ic_tab_music),
    COMFORT(R.drawable.ic_tab_comfort),
    FUN(R.drawable.ic_tab_fun),
    INFO(R.drawable.ic_tab_info),
}

/** Driver-enabled websites shown in the rail's app launcher. */
enum class PassengerWebApp(@DrawableRes val iconResource: Int) {
    YOUTUBE(R.drawable.ic_tab_youtube),
    WEATHER(R.drawable.ic_app_weather),
}

/** The visible playback details supplied by the existing media-session bridge. */
data class PassengerDockMediaState(
    val title: String,
    val artist: String,
    val artwork: ImageBitmap? = null,
    val isPlaying: Boolean = false,
    val controlsEnabled: Boolean = false,
)

/** Current playback and display-control state. */
data class PassengerDockState(
    val media: PassengerDockMediaState,
    val isNightMode: Boolean,
    val languageCode: String,
    val compact: Boolean = false,
    val remoteQr: ImageBitmap? = null,
    val remoteStatus: String = "",
    val remoteHint: String = "",
    val phoneConnected: Boolean = true,
    val jam: TabletJam? = null,
)

/** Current state for the always-visible passenger section rail. */
data class PassengerSideRailState(
    val selectedTab: PassengerDockTab,
    val phoneConnected: Boolean,
    val driverSettingsEnabled: Boolean = true,
)

/** Visible rail text is provided by the host's existing translation layer. */
data class PassengerSideRailCopy(
    val tabLabels: Map<PassengerDockTab, String>,
    val navigationDescription: String,
    val bluetoothLabel: String,
    val connectedLabel: String,
    val disconnectedLabel: String,
    val currentTimeLabel: String,
    val appLauncherDescription: String,
    val driverSettingsLabel: String,
    val emptyAppLauncherMessage: String,
    val appLabels: Map<PassengerWebApp, String>,
)

/** All visible dock copy is provided by the host's existing translation layer. */
data class PassengerDockCopy(
    val nowPlayingDescription: String,
    val openMediaControlsDescription: String,
    val previousTrackDescription: String,
    val playDescription: String,
    val pauseDescription: String,
    val nextTrackDescription: String,
    val brightnessNightDescription: String,
    val brightnessShortLabel: String,
    val textSizeDescription: String,
    val textSizeShortLabel: String,
    val languageDescription: String,
    val languageShortLabel: String,
    val restModeDescription: String,
    val restModeShortLabel: String,
    val moreControlsDescription: String,
    val emptyTrackTitle: String,
    val emptyTrackArtist: String,
    val karaokeLabel: String,
    val karaokeHint: String,
    val remoteTitle: String = "",
    val remotePrompt: String = "",
    val remoteOfflineHint: String = "",
    val musicOfflineLabel: String = "Music is temporarily unavailable",
    val offlineHint: String = "Try games or rest while we reconnect.",
)

/** Actions are relayed to the existing Activity and do not own playback or display settings. */
data class PassengerDockActions(
    val onOpenMediaControls: () -> Unit,
    val onOpenKaraoke: () -> Unit,
    val onPrevious: () -> Unit,
    val onTogglePlayback: () -> Unit,
    val onNext: () -> Unit,
    val onBrightnessNight: () -> Unit,
    val onTextSize: () -> Unit,
    val onLanguage: () -> Unit,
    val onRestMode: () -> Unit,
)

/**
 * The left navigation rail keeps connection state, time, and every passenger section in reach.
 * It stays inside Ride Companion so the tablet remains on its own passenger launcher.
 */
@Composable
fun PassengerSideRail(
    state: PassengerSideRailState,
    copy: PassengerSideRailCopy,
    enabledWebApps: Set<PassengerWebApp>,
    onTabSelected: (PassengerDockTab) -> Unit,
    onWebAppSelected: (PassengerWebApp) -> Unit,
    onDriverSettingsSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentTime by remember {
        mutableStateOf(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()))
    }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            currentTime = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(now))
            delay(60_000L - now % 60_000L)
        }
    }

    val connectionLabel = if (state.phoneConnected) copy.connectedLabel else copy.disconnectedLabel
    var launcherExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(enabledWebApps.isEmpty()) {
        if (enabledWebApps.isEmpty()) launcherExpanded = false
    }
    Surface(
        modifier = modifier.width(104.dp).fillMaxHeight(),
        shape = RoundedCornerShape(18.dp),
        color = DockColors.Bar,
        contentColor = DockColors.Text,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    contentDescription = "${copy.bluetoothLabel}. $connectionLabel. ${copy.currentTimeLabel} $currentTime"
                }.padding(top = 2.dp, bottom = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                shadowElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "BT",
                            color = DockColors.Text,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                        Text(
                            text = if (state.phoneConnected) "✓" else "×",
                            color = if (state.phoneConnected) DockColors.Connected else DockColors.Disconnected,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = currentTime,
                        color = DockColors.Text,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false,
                        fontSize = 14.sp,
                    )

                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PassengerDockTab.values().forEach { tab ->
                    DockTabButton(
                        tab = tab,
                        label = copy.tabLabels[tab].orEmpty(),
                        selected = state.selectedTab == tab,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                        onClick = { onTabSelected(tab) },
                    )
                }
            }

            if (enabledWebApps.isNotEmpty()) {
                Box {
                    Surface(
                        onClick = { launcherExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = copy.appLauncherDescription
                                role = Role.Button
                            },
                        shape = CircleShape,
                        color = if (launcherExpanded) DockColors.Selected else Color.Transparent,
                        contentColor = DockColors.Text,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Canvas(Modifier.size(20.dp)) {
                                val gap = 3.dp.toPx()
                                val cell = (size.minDimension - gap * 2f) / 3f
                                for (row in 0..2) for (column in 0..2) {
                                    drawRoundRect(
                                        color = if (launcherExpanded) DockColors.Accent else DockColors.Text,
                                        topLeft = Offset(column * (cell + gap), row * (cell + gap)),
                                        size = Size(cell, cell),
                                        cornerRadius = CornerRadius(cell * .18f),
                                    )
                                }
                            }
                        }
                    }
                    DropdownMenu(
                        expanded = launcherExpanded,
                        onDismissRequest = { launcherExpanded = false },
                    ) {
                        PassengerWebApp.values().filter { it in enabledWebApps }.forEach { app ->
                            DropdownMenuItem(
                                text = { Text(copy.appLabels[app].orEmpty()) },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(app.iconResource),
                                        contentDescription = null,
                                        tint = DockColors.Text,
                                    )
                                },
                                onClick = {
                                    launcherExpanded = false
                                    onWebAppSelected(app)
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            DriverSettingsRailButton(
                label = copy.driverSettingsLabel,
                enabled = state.driverSettingsEnabled,
                onClick = onDriverSettingsSelected,
            )
        }
    }
}

@Composable
private fun DriverSettingsRailButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
            },
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        contentColor = if (enabled) DockColors.Muted else DockColors.Border,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(19.dp)) {
                val stroke = 2.dp.toPx()
                drawArc(
                    color = if (enabled) DockColors.Text else DockColors.Border,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(size.width * .25f, size.height * .08f),
                    size = Size(size.width * .5f, size.height * .65f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                )
                drawRoundRect(
                    color = if (enabled) DockColors.Text else DockColors.Border,
                    topLeft = Offset(size.width * .16f, size.height * .42f),
                    size = Size(size.width * .68f, size.height * .5f),
                    cornerRadius = CornerRadius(size.width * .1f),
                )
            }
            Text(
                text = label,
                color = if (enabled) DockColors.Muted else DockColors.Border,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/**
 * Labeled destination bar for compact passenger windows and layouts that need the IME.
 * Each destination exposes its visible label and selected state to accessibility services.
 */
@Composable
fun PassengerCompactNavigationBar(
    state: PassengerSideRailState,
    copy: PassengerSideRailCopy,
    onTabSelected: (PassengerDockTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            PassengerDockTab.values().forEach { tab ->
                val label = copy.tabLabels[tab].orEmpty()
                val selected = state.selectedTab == tab
                Surface(
                    onClick = { onTabSelected(tab) },
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(min = 48.dp)
                        .heightIn(min = 56.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = label
                            this.selected = selected
                            role = Role.Tab
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painter = painterResource(tab.iconResource),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = label,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact playback surface for layouts where the permanent side panel is too costly.
 * The song summary opens the detailed player; all playback actions retain 48dp targets.
 */
@Composable
fun PassengerCompactNowPlayingBar(
    state: PassengerDockState,
    copy: PassengerDockCopy,
    actions: PassengerDockActions,
    modifier: Modifier = Modifier,
) {
    val title = if (state.phoneConnected) state.media.title.ifBlank { copy.emptyTrackTitle } else copy.musicOfflineLabel
    val artist = if (state.phoneConnected) state.media.artist.ifBlank { copy.emptyTrackArtist } else copy.offlineHint
    val artwork = state.media.artwork.takeIf { state.phoneConnected }
    val jam = state.jam
    var showJam by remember(jam?.generation) { mutableStateOf(false) }
    var showRemote by remember { mutableStateOf(false) }
    val showLegacyRemote = jam == null && state.phoneConnected && copy.remoteTitle.isNotBlank()
    LaunchedEffect(showLegacyRemote) {
        if (!showLegacyRemote) showRemote = false
    }
    val openRemote: (() -> Unit)? = when {
        jam != null -> ({ showJam = true })
        showLegacyRemote -> ({ showRemote = true })
        else -> null
    }
    val remoteLabel = if (jam != null) "Car Jam" else copy.remoteTitle

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Landscape tablets have enough horizontal room for the compact controls even when
        // passenger text is enlarged. Stacking them here steals the vertical space needed by
        // the Home dashboard; only narrow portrait windows need the taller arrangement.
        val stacked = maxWidth < 480.dp
        val separateRemoteButton = maxWidth < 360.dp ||
            (LocalDensity.current.fontScale > 1.25f && maxWidth < 560.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (stacked) {
                    CompactNowPlayingSummary(
                        title = title,
                        artist = artist,
                        artwork = artwork,
                        copy = copy,
                        onClick = actions.onOpenMediaControls,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CompactNowPlayingControls(
                        state, copy, actions,
                        remoteLabel = remoteLabel,
                        onOpenRemote = openRemote.takeUnless { separateRemoteButton },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CompactNowPlayingSummary(
                            title = title,
                            artist = artist,
                            artwork = artwork,
                            copy = copy,
                            onClick = actions.onOpenMediaControls,
                            modifier = Modifier.weight(1f),
                        )
                        CompactNowPlayingControls(
                            state, copy, actions, remoteLabel = remoteLabel,
                            onOpenRemote = openRemote.takeUnless { separateRemoteButton },
                        )
                    }
                }
                if (separateRemoteButton && openRemote != null) {
                    CompactRemoteButton(remoteLabel, openRemote, Modifier.fillMaxWidth())
                }
                if (jam != null && state.remoteQr == null && state.remoteStatus.isNotBlank()) {
                    Text(
                        text = state.remoteStatus,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
    if (showJam && jam != null) {
        TabletJamDialog(jam, state.remoteQr, state.languageCode, state.phoneConnected) { showJam = false }
    }
    if (showRemote && showLegacyRemote) {
        Dialog(onDismissRequest = { showRemote = false }) {
            Surface(shape = RoundedCornerShape(20.dp), color = DockColors.Bar) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RemoteMusicControlSection(state, copy)
                    TextButton(
                        onClick = { showRemote = false },
                        modifier = Modifier.align(Alignment.End),
                        colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = DockColors.Accent),
                    ) {
                        Text(if (state.languageCode.startsWith("es")) "Cerrar" else "Done")
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRemoteButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CompactNowPlayingSummary(
    title: String,
    artist: String,
    artwork: ImageBitmap?,
    copy: PassengerDockCopy,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title. $artist. ${copy.openMediaControlsDescription}"
                role = Role.Button
            },
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NowPlayingArtwork(artwork = artwork, size = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompactNowPlayingControls(
    state: PassengerDockState,
    copy: PassengerDockCopy,
    actions: PassengerDockActions,
    remoteLabel: String,
    onOpenRemote: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        PlaybackButton(
            painter = painterResource(R.drawable.ic_skip_previous),
            description = copy.previousTrackDescription,
            enabled = state.media.controlsEnabled,
            onClick = actions.onPrevious,
            iconTint = MaterialTheme.colorScheme.onSurface,
        )
        PlaybackButton(
            painter = painterResource(if (state.media.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
            description = if (state.media.isPlaying) copy.pauseDescription else copy.playDescription,
            enabled = state.media.controlsEnabled,
            onClick = actions.onTogglePlayback,
            prominent = true,
        )
        PlaybackButton(
            painter = painterResource(R.drawable.ic_skip_next),
            description = copy.nextTrackDescription,
            enabled = state.media.controlsEnabled,
            onClick = actions.onNext,
            iconTint = MaterialTheme.colorScheme.onSurface,
        )
        if (onOpenRemote != null) {
            CompactRemoteButton(remoteLabel, onOpenRemote)
        }
        Surface(
            onClick = actions.onOpenKaraoke,
            enabled = state.phoneConnected,
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${copy.karaokeLabel}. ${copy.karaokeHint}"
                    role = Role.Button
                },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("♫", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        text = copy.karaokeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Compact Android Auto inspired media card with remote-search and display controls. */
@Composable
fun PassengerMediaSidePanel(
    state: PassengerDockState,
    copy: PassengerDockCopy,
    actions: PassengerDockActions,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterEnd,
    ) {
        val panelMaxHeight = (maxHeight - 16.dp).coerceAtLeast(0.dp)
        val narrowPanel = maxWidth < 252.dp
        FrostedGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = panelMaxHeight),
            cornerRadius = 24.dp,
            tint = DockColors.Bar,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = panelMaxHeight).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Only the music area scrolls. Language and Rest stay within reach at larger text sizes.
                Column(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!state.phoneConnected) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(copy.musicOfflineLabel, color = DockColors.Text, style = MaterialTheme.typography.titleSmall)
                            Text(copy.offlineHint, color = DockColors.Muted, style = MaterialTheme.typography.bodySmall)
                        }
                    } else {
                        val title = state.media.title.ifBlank { copy.emptyTrackTitle }
                        val artist = state.media.artist.ifBlank { copy.emptyTrackArtist }
                        Surface(
                            onClick = actions.onOpenMediaControls,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "$title. $artist. ${copy.openMediaControlsDescription}"
                                    role = Role.Button
                                },
                            shape = RoundedCornerShape(20.dp),
                            color = DockColors.Widget,
                            contentColor = DockColors.Text,
                            border = BorderStroke(1.dp, DockColors.Border),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = copy.nowPlayingDescription,
                                    modifier = Modifier.fillMaxWidth(),
                                    color = DockColors.Muted,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (state.compact || narrowPanel || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        state.media.artwork?.let { cover ->
                                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                                NowPlayingArtwork(artwork = cover, size = 84.dp)
                                            }
                                        }
                                        NowPlayingDetails(
                                            title = title,
                                            artist = artist,
                                            titleMaxLines = 2,
                                            artistMaxLines = 2,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        NowPlayingArtwork(artwork = state.media.artwork, size = 76.dp)
                                        NowPlayingDetails(
                                            title = title,
                                            artist = artist,
                                            titleMaxLines = 2,
                                            artistMaxLines = 2,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    PlaybackButton(
                                        painter = painterResource(R.drawable.ic_skip_previous),
                                        description = copy.previousTrackDescription,
                                        enabled = state.media.controlsEnabled,
                                        onClick = actions.onPrevious,
                                    )
                                    PlaybackButton(
                                        painter = painterResource(if (state.media.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                                        description = if (state.media.isPlaying) copy.pauseDescription else copy.playDescription,
                                        enabled = state.media.controlsEnabled,
                                        onClick = actions.onTogglePlayback,
                                        prominent = true,
                                    )
                                    PlaybackButton(
                                        painter = painterResource(R.drawable.ic_skip_next),
                                        description = copy.nextTrackDescription,
                                        enabled = state.media.controlsEnabled,
                                        onClick = actions.onNext,
                                    )
                                }
                                Surface(
                                    onClick = actions.onOpenKaraoke,
                                    enabled = state.phoneConnected,
                                    modifier = Modifier.fillMaxWidth()
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = "${copy.karaokeLabel}. ${copy.karaokeHint}"
                                            role = Role.Button
                                        },
                                    shape = RoundedCornerShape(16.dp),
                                    color = DockColors.Selected,
                                    contentColor = DockColors.Text,
                                    border = BorderStroke(1.dp, DockColors.Border),
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("♫", color = DockColors.Accent, style = MaterialTheme.typography.titleLarge)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(copy.karaokeLabel, color = DockColors.Text, style = MaterialTheme.typography.titleSmall)
                                            Text(copy.karaokeHint, color = DockColors.Muted, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    state.jam?.let { jam ->
                        var show by remember(jam.generation) { mutableStateOf(false) }
                        androidx.compose.material3.Button(
                            onClick = { show = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("Car Jam  ·  ♥ " + jam.requests.sumOf { it.votes }) }
                        if (show) TabletJamDialog(jam, state.remoteQr, state.languageCode, state.phoneConnected) { show = false }
                    }
                    if (state.phoneConnected || state.jam != null) RemoteMusicControlSection(state = state, copy = copy)
                }
                Spacer(Modifier.fillMaxWidth().height(1.dp).background(DockColors.Border))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SidePanelControlButton(
                            glyph = if (state.isNightMode) "☾" else "☼",
                            label = copy.brightnessShortLabel,
                            description = copy.brightnessNightDescription,
                            onClick = actions.onBrightnessNight,
                            modifier = Modifier.weight(1f),
                        )
                        SidePanelControlButton(
                            glyph = "Aa",
                            label = copy.textSizeShortLabel,
                            description = copy.textSizeDescription,
                            onClick = actions.onTextSize,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SidePanelControlButton(
                            glyph = state.languageCode.ifBlank { copy.languageShortLabel }.uppercase(),
                            label = copy.languageShortLabel,
                            description = copy.languageDescription,
                            onClick = actions.onLanguage,
                            modifier = Modifier.weight(1f),
                        )
                        SidePanelControlButton(
                            glyph = "Z",
                            label = copy.restModeShortLabel,
                            description = copy.restModeDescription,
                            onClick = actions.onRestMode,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NowPlayingArtwork(artwork: ImageBitmap?, size: Dp) {
    if (artwork != null) {
        androidx.compose.foundation.Image(
            bitmap = artwork,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(DockColors.ArtworkPlaceholder),
            contentAlignment = Alignment.Center,
        ) {
            Text("♫", color = DockColors.Accent, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun NowPlayingDetails(
    title: String,
    artist: String,
    titleMaxLines: Int,
    artistMaxLines: Int,
    modifier: Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            color = DockColors.Text,
            style = MaterialTheme.typography.titleSmall,
            maxLines = titleMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = artist,
            modifier = Modifier.fillMaxWidth(),
            color = DockColors.Muted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = artistMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RemoteMusicControlSection(
    state: PassengerDockState,
    copy: PassengerDockCopy,
) {
    val hint = state.remoteHint.ifBlank { copy.remoteOfflineHint }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = listOf(
                    copy.remoteTitle,
                    copy.remotePrompt,
                    state.remoteStatus,
                    hint,
                ).filter(String::isNotBlank).joinToString(". ")
            },
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (copy.remoteTitle.isNotBlank()) {
            Text(
                text = copy.remoteTitle,
                modifier = Modifier.fillMaxWidth(),
                color = DockColors.Text,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            state.remoteQr?.let { qr ->
                Surface(
                    modifier = Modifier
                        .size(128.dp)
                        .semantics { contentDescription = copy.remotePrompt },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    contentColor = DockColors.Bar,
                    border = BorderStroke(1.dp, DockColors.Border),
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = qr,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (copy.remotePrompt.isNotBlank()) {
                    Text(
                        text = copy.remotePrompt,
                        modifier = Modifier.fillMaxWidth(),
                        color = DockColors.Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (state.remoteStatus.isNotBlank()) {
                    Text(
                        text = state.remoteStatus,
                        modifier = Modifier.fillMaxWidth(),
                        color = DockColors.Muted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
                if (hint.isNotBlank()) {
                    Text(
                        text = hint,
                        modifier = Modifier.fillMaxWidth(),
                        color = DockColors.Muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SidePanelControlButton(
    glyph: String,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
            },
        shape = MaterialTheme.shapes.small,
        color = Color.Transparent,
        contentColor = DockColors.Text,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(DockColors.Widget),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = glyph,
                    color = DockColors.Text,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = label,
                color = DockColors.Text,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DockTabButton(
    tab: PassengerDockTab,
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val textColor = if (selected) DockColors.Accent else DockColors.Muted
    Surface(
        onClick = onClick,
        modifier = Modifier
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                this.selected = selected
                role = Role.Tab
            },
        enabled = true,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) DockColors.Selected else Color.Transparent,
        contentColor = textColor,
        tonalElevation = if (selected) 1.dp else 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(tab.iconResource),
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = textColor,
            )
            Text(
                text = label,
                color = textColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PlaybackButton(
    painter: Painter,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    prominent: Boolean = false,
    iconTint: Color? = null,
) {
    val enabledTint = iconTint ?: DockColors.Text
    val disabledTint = iconTint?.copy(alpha = 0.38f) ?: DockColors.Muted
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .semantics {
                contentDescription = description
                role = Role.Button
            },
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        color = when {
            prominent && enabled -> DockColors.PlayButton
            prominent -> DockColors.DisabledPlayButton
            else -> Color.Transparent
        },
        contentColor = if (enabled) enabledTint else disabledTint,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(if (prominent) 23.dp else 20.dp),
                tint = if (enabled) enabledTint else disabledTint,
            )
        }
    }
}

private object DockColors {
    val Bar = Color(0xFF090B0C)
    val Widget = Color(0xFF202426)
    val ArtworkPlaceholder = Color(0xFF39464B)
    val Border = Color(0xFF3D494E)
    val Text = Color(0xFFF4F7F8)
    val Muted = Color(0xFFB7C1C4)
    val Accent = Color(0xFFB5E2BE)
    val Selected = Color(0xFF294133)
    val Connected = Color(0xFFB5E2BE)
    val Disconnected = Color(0xFFFFB4A9)
    val PlayButton = Color(0xFF3B4244)
    val DisabledPlayButton = Color(0xFF303638)
}
