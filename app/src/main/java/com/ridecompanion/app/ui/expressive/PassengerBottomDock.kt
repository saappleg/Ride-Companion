package com.ridecompanion.app.ui.expressive

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
 * navigation shares a row with media and display controls when there is enough width.
 */
@Composable
fun PassengerBottomDock(
    state: PassengerDockState,
    copy: PassengerDockCopy,
    actions: PassengerDockActions,
    modifier: Modifier = Modifier,
) {
    var moreControlsExpanded by remember { mutableStateOf(false) }

    FrostedGlassSurface(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        tint = DockColors.Bar,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val compact = state.compact || maxWidth < 960.dp
            // Five tabs and three display controls leave too little track space below 600dp.
            val stacked = maxWidth < 600.dp
            val navItemWidth = if (compact) 48.dp else 68.dp
            val controlWidth = if (compact) 48.dp else 58.dp

            val navigation: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.semantics {
                        contentDescription = copy.navigationDescription
                    },
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PassengerDockTab.values().forEach { tab ->
                        DockTabButton(
                            tab = tab,
                            label = copy.tabLabels[tab].orEmpty(),
                            selected = state.selectedTab == tab,
                            compact = compact,
                            width = navItemWidth,
                            onClick = { actions.onTabSelected(tab) },
                        )
                    }
                }
            }
            val mediaAndDisplayControls: @Composable RowScope.() -> Unit = {
                DockMediaWidget(
                    media = state.media,
                    copy = copy,
                    compact = compact,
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
                    Box {
                        DockControlButton(
                            glyph = "···",
                            caption = "",
                            description = copy.moreControlsDescription,
                            compact = true,
                            width = controlWidth,
                            onClick = { moreControlsExpanded = true },
                        )
                        DropdownMenu(
                            expanded = moreControlsExpanded,
                            onDismissRequest = { moreControlsExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(copy.textSizeDescription) },
                                onClick = {
                                    moreControlsExpanded = false
                                    actions.onTextSize()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(copy.languageDescription) },
                                onClick = {
                                    moreControlsExpanded = false
                                    actions.onLanguage()
                                },
                            )
                        }
                    }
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

            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    navigation()
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        content = mediaAndDisplayControls,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (compact) 68.dp else 78.dp)
                        .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                ) {
                    navigation()
                    mediaAndDisplayControls()
                }
            }
        }
    }
}

@Composable
private fun DockTabButton(
    tab: PassengerDockTab,
    label: String,
    selected: Boolean,
    compact: Boolean,
    width: Dp,
    onClick: () -> Unit,
) {
    val textColor = if (selected) DockColors.Accent else DockColors.Muted
    Surface(
        onClick = onClick,
        modifier = Modifier
            .width(width)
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
                fontSize = if (compact) 10.sp else 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
    val trackDescription = "${copy.nowPlayingDescription}. $title. $artist"
    val spacing = if (compact) 4.dp else 7.dp
    val shape = MaterialTheme.shapes.medium

    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(DockColors.Widget)
            .border(BorderStroke(1.dp, DockColors.Border), shape)
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        // Keep playback buttons outside the track's click and accessibility focus target.
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(shape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = copy.openMediaControlsDescription,
                    onClick = onOpenMediaControls,
                )
                .semantics { contentDescription = trackDescription },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing),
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
                    Text(
                        text = "♫",
                        modifier = Modifier.clearAndSetSemantics { },
                        color = DockColors.Accent,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f).clearAndSetSemantics { },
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
    val Bar = Color(0xFF111619)
    val Widget = Color(0xFF252D31)
    val ArtworkPlaceholder = Color(0xFF39464B)
    val Border = Color(0xFF3D494E)
    val Text = Color(0xFFF4F7F8)
    val Muted = Color(0xFFB7C1C4)
    val Accent = Color(0xFFB5E2BE)
    val Selected = Color(0xFF294133)
    val PlayButton = Color(0xFF3D654D)
    val DisabledPlayButton = Color(0xFF39464B)
}
