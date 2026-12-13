package com.ridecompanion.app.ui.expressive

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ridecompanion.app.R

/** The passenger-accessible destinations in the persistent bottom dock. */
enum class PassengerDockTab(@DrawableRes val iconResource: Int) {
    HOME(R.drawable.ic_tab_home),
    MUSIC(R.drawable.ic_tab_music),
    COMFORT(R.drawable.ic_tab_comfort),
    FUN(R.drawable.ic_tab_fun),
    INFO(R.drawable.ic_tab_info),
}

/** The visible playback details supplied by the existing media-session bridge. */
data class PassengerDockMediaState(
    val title: String,
    val artist: String,
    val artwork: ImageBitmap? = null,
    val isPlaying: Boolean = false,
    val controlsEnabled: Boolean = false,
)

/** Current dock state. Text values are supplied by the host so English and Spanish stay aligned. */
data class PassengerDockState(
    val selectedTab: PassengerDockTab,
    val media: PassengerDockMediaState,
    val isNightMode: Boolean,
    val languageCode: String,
    val compact: Boolean = false,
)

/** All visible dock copy is provided by the host's existing translation layer. */
data class PassengerDockCopy(
    val tabLabels: Map<PassengerDockTab, String>,
    val navigationDescription: String,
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
    val appLauncherDescription: String,
    val emptyTrackTitle: String,
    val emptyTrackArtist: String,
)

/** Actions are relayed to the existing Activity and do not own playback or display settings. */
data class PassengerDockActions(
    val onTabSelected: (PassengerDockTab) -> Unit,
    val onOpenMediaControls: () -> Unit,
    val onPrevious: () -> Unit,
    val onTogglePlayback: () -> Unit,
    val onNext: () -> Unit,
    val onBrightnessNight: () -> Unit,
    val onTextSize: () -> Unit,
    val onLanguage: () -> Unit,
    val onRestMode: () -> Unit,
)

/**
 * A responsive Material 3 dock that preserves Ride Companion's Android Auto-inspired layout:
 * navigation, a now-playing widget, and driver-configured display actions stay together. The
 * navigation and media controls wrap into two rows on narrow displays or with larger text.
 */
@Composable
fun PassengerBottomDock(
    state: PassengerDockState,
    copy: PassengerDockCopy,
    actions: PassengerDockActions,
    modifier: Modifier = Modifier,
) {
    var moreControlsExpanded by remember { mutableStateOf(false) }
    var appsExpanded by remember { mutableStateOf(false) }

    FrostedGlassSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        tint = DockColors.Bar,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val compact = state.compact || maxWidth < 960.dp
            val largeText = LocalDensity.current.fontScale >= 1.35f
            val useTwoRows = compact || largeText
            val mediaCompact = maxWidth < 480.dp
            val navItemWidth = if (compact) 56.dp else 68.dp
            val controlWidth = when {
                largeText && maxWidth < 600.dp -> 64.dp
                largeText -> 100.dp
                compact -> 48.dp
                else -> 58.dp
            }

            if (useTwoRows) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = copy.navigationDescription },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        AppsLauncherMenu(
                            copy = copy,
                            expanded = appsExpanded,
                            onOpen = { appsExpanded = true },
                            onDismiss = { appsExpanded = false },
                            onSelect = { tab ->
                                appsExpanded = false
                                actions.onTabSelected(tab)
                            },
                        )
                        PassengerDockTab.values().forEach { tab ->
                            DockTabButton(
                                tab = tab,
                                label = copy.tabLabels[tab].orEmpty(),
                                selected = state.selectedTab == tab,
                                modifier = Modifier.weight(1f),
                                onClick = { actions.onTabSelected(tab) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DockMediaWidget(
                            media = state.media,
                            copy = copy,
                            compact = mediaCompact,
                            modifier = Modifier.weight(1f),
                            onOpenMediaControls = actions.onOpenMediaControls,
                            onPrevious = actions.onPrevious,
                            onTogglePlayback = actions.onTogglePlayback,
                            onNext = actions.onNext,
                        )
                        DockControlButton(
                            glyph = if (state.isNightMode) "☾" else "☼",
                            caption = copy.brightnessShortLabel,
                            description = copy.brightnessNightDescription,
                            compact = compact,
                            width = controlWidth,
                            onClick = actions.onBrightnessNight,
                        )
                        if (!compact) {
                            DockControlButton(
                                glyph = copy.textSizeShortLabel,
                                caption = copy.textSizeShortLabel,
                                description = copy.textSizeDescription,
                                compact = false,
                                width = controlWidth,
                                onClick = actions.onTextSize,
                            )
                            DockControlButton(
                                glyph = state.languageCode.ifBlank { copy.languageShortLabel },
                                caption = copy.languageShortLabel,
                                description = copy.languageDescription,
                                compact = false,
                                width = controlWidth,
                                onClick = actions.onLanguage,
                            )
                        }
                        DockControlButton(
                            glyph = copy.restModeShortLabel,
                            caption = copy.restModeShortLabel,
                            description = copy.restModeDescription,
                            compact = compact,
                            width = controlWidth,
                            onClick = actions.onRestMode,
                        )
                        if (compact) {
                            MoreControlsButton(
                                expanded = moreControlsExpanded,
                                copy = copy,
                                width = controlWidth,
                                onDismiss = { moreControlsExpanded = false },
                                onOpen = { moreControlsExpanded = true },
                                onTextSize = {
                                    moreControlsExpanded = false
                                    actions.onTextSize()
                                },
                                onLanguage = {
                                    moreControlsExpanded = false
                                    actions.onLanguage()
                                },
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 78.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.semantics {
                            contentDescription = copy.navigationDescription
                        },
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppsLauncherMenu(
                            copy = copy,
                            expanded = appsExpanded,
                            onOpen = { appsExpanded = true },
                            onDismiss = { appsExpanded = false },
                            onSelect = { tab ->
                                appsExpanded = false
                                actions.onTabSelected(tab)
                            },
                        )
                        PassengerDockTab.values().forEach { tab ->
                            DockTabButton(
                                tab = tab,
                                label = copy.tabLabels[tab].orEmpty(),
                                selected = state.selectedTab == tab,
                                modifier = Modifier.width(navItemWidth),
                                onClick = { actions.onTabSelected(tab) },
                            )
                        }
                    }

                    DockMediaWidget(
                        media = state.media,
                        copy = copy,
                        compact = false,
                        modifier = Modifier.weight(1f),
                        onOpenMediaControls = actions.onOpenMediaControls,
                        onPrevious = actions.onPrevious,
                        onTogglePlayback = actions.onTogglePlayback,
                        onNext = actions.onNext,
                    )

                    if (compact) {
                        DockControlButton(
                            glyph = if (state.isNightMode) "☾" else "☼",
                            caption = copy.brightnessShortLabel,
                            description = copy.brightnessNightDescription,
                            compact = true,
                            width = controlWidth,
                            onClick = actions.onBrightnessNight,
                        )
                        DockControlButton(
                            glyph = copy.restModeShortLabel,
                            caption = copy.restModeShortLabel,
                            description = copy.restModeDescription,
                            compact = true,
                            width = controlWidth,
                            onClick = actions.onRestMode,
                        )
                        MoreControlsButton(
                            expanded = moreControlsExpanded,
                            copy = copy,
                            width = controlWidth,
                            onDismiss = { moreControlsExpanded = false },
                            onOpen = { moreControlsExpanded = true },
                            onTextSize = {
                                moreControlsExpanded = false
                                actions.onTextSize()
                            },
                            onLanguage = {
                                moreControlsExpanded = false
                                actions.onLanguage()
                            },
                        )
                    } else {
                        DockControlButton(
                            glyph = if (state.isNightMode) "☾" else "☼",
                            caption = copy.brightnessShortLabel,
                            description = copy.brightnessNightDescription,
                            compact = false,
                            width = controlWidth,
                            onClick = actions.onBrightnessNight,
                        )
                        DockControlButton(
                            glyph = copy.textSizeShortLabel,
                            caption = copy.textSizeShortLabel,
                            description = copy.textSizeDescription,
                            compact = false,
                            width = controlWidth,
                            onClick = actions.onTextSize,
                        )
                        DockControlButton(
                            glyph = state.languageCode.ifBlank { copy.languageShortLabel },
                            caption = copy.languageShortLabel,
                            description = copy.languageDescription,
                            compact = false,
                            width = controlWidth,
                            onClick = actions.onLanguage,
                        )
                        DockControlButton(
                            glyph = copy.restModeShortLabel,
                            caption = copy.restModeShortLabel,
                            description = copy.restModeDescription,
                            compact = false,
                            width = controlWidth,
                            onClick = actions.onRestMode,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppsLauncherMenu(
    copy: PassengerDockCopy,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (PassengerDockTab) -> Unit,
) {
    Box {
        Surface(
            onClick = onOpen,
            modifier = Modifier
                .size(50.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = copy.appLauncherDescription
                    role = Role.Button
                },
            shape = RoundedCornerShape(16.dp),
            color = DockColors.Widget,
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
                            color = DockColors.Text,
                            topLeft = Offset(column * (cell + gap), row * (cell + gap)),
                            size = Size(cell, cell),
                            cornerRadius = CornerRadius(cell * .18f),
                        )
                    }
                }
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            PassengerDockTab.values().forEach { tab ->
                DropdownMenuItem(
                    text = { Text(copy.tabLabels[tab].orEmpty()) },
                    onClick = { onSelect(tab) },
                )
            }
        }
    }
}

@Composable
private fun MoreControlsButton(
    expanded: Boolean,
    copy: PassengerDockCopy,
    width: Dp,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onTextSize: () -> Unit,
    onLanguage: () -> Unit,
) {
    Box {
        DockControlButton(
            glyph = "···",
            caption = "",
            description = copy.moreControlsDescription,
            compact = true,
            width = width,
            onClick = onOpen,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            DropdownMenuItem(text = { Text(copy.textSizeDescription) }, onClick = onTextSize)
            DropdownMenuItem(text = { Text(copy.languageDescription) }, onClick = onLanguage)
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
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                this.selected = selected
                role = Role.Tab
            },
        enabled = true,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) DockColors.Selected else Color.Transparent,
        contentColor = textColor,
        tonalElevation = if (selected) 1.dp else 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(tab.iconResource),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = textColor,
            )
            Spacer(Modifier.size(2.dp))
            Text(
                text = label,
                color = textColor,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

@Composable
private fun DockMediaWidget(
    media: PassengerDockMediaState,
    copy: PassengerDockCopy,
    compact: Boolean,
    modifier: Modifier,
    onOpenMediaControls: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
) {
    val title = media.title.ifBlank { copy.emptyTrackTitle }
    val artist = media.artist.ifBlank { copy.emptyTrackArtist }
    val artworkDescription = media.artwork?.let { "${copy.nowPlayingDescription}. $title. $artist" }
        ?: "${copy.nowPlayingDescription}. $title. $artist"
    val shape = MaterialTheme.shapes.medium

    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(DockColors.Widget)
            .border(BorderStroke(1.dp, DockColors.Border), shape)
            .clickable(onClick = onOpenMediaControls)
            .semantics {
                contentDescription = "$artworkDescription. ${copy.openMediaControlsDescription}"
                role = Role.Button
            }
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp),
    ) {
        if (media.artwork != null) {
            androidx.compose.foundation.Image(
                bitmap = media.artwork,
                contentDescription = null,
                modifier = Modifier
                    .size(if (compact) 34.dp else 42.dp)
                    .clip(RoundedCornerShape(9.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(DockColors.ArtworkPlaceholder),
                contentAlignment = Alignment.Center,
            ) {
                Text("♫", color = DockColors.Accent, style = MaterialTheme.typography.titleLarge)
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = DockColors.Text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist,
                color = DockColors.Muted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!compact) {
            PlaybackButton(
                painter = painterResource(R.drawable.ic_skip_previous),
                description = copy.previousTrackDescription,
                enabled = media.controlsEnabled,
                onClick = onPrevious,
            )
        }
        PlaybackButton(
            painter = painterResource(if (media.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
            description = if (media.isPlaying) copy.pauseDescription else copy.playDescription,
            enabled = media.controlsEnabled,
            onClick = onTogglePlayback,
            prominent = true,
        )
        if (!compact) {
            PlaybackButton(
                painter = painterResource(R.drawable.ic_skip_next),
                description = copy.nextTrackDescription,
                enabled = media.controlsEnabled,
                onClick = onNext,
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
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(if (prominent) 44.dp else 40.dp)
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
        contentColor = if (enabled) DockColors.Text else DockColors.Muted,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.size(if (prominent) 23.dp else 20.dp),
                tint = if (enabled) DockColors.Text else DockColors.Muted,
            )
        }
    }
}

@Composable
private fun DockControlButton(
    glyph: String,
    caption: String,
    description: String,
    compact: Boolean,
    width: Dp,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .width(width)
            .heightIn(min = if (compact) 48.dp else 58.dp)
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
        if (compact) {
            Box(
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = glyph,
                    color = DockColors.Text,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Clip,
                )
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 3.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = glyph,
                    color = DockColors.Accent,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (caption.isNotBlank()) Text(
                    text = caption,
                    color = DockColors.Muted,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
    val PlayButton = Color(0xFF3B4244)
    val DisabledPlayButton = Color(0xFF303638)
}
