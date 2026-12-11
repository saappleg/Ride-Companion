package com.ridecompanion.app.ui.expressive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PassengerBottomDockTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun narrowDockKeepsTrackAndPlaybackVisibleAndSeparate() {
        val events = mutableListOf<String>()
        val trackLabel = "Now playing. Test Track. Test Artist"
        compose.setContent {
            MaterialTheme {
                Box(Modifier.requiredWidth(360.dp)) {
                    PassengerBottomDock(
                        state = PassengerDockState(
                            selectedTab = PassengerDockTab.MUSIC,
                            media = PassengerDockMediaState(
                                title = "Test Track",
                                artist = "Test Artist",
                                controlsEnabled = true,
                            ),
                            isNightMode = false,
                            languageCode = "EN",
                            compact = true,
                        ),
                        copy = PassengerDockCopy(
                            tabLabels = PassengerDockTab.entries.associateWith { it.name },
                            navigationDescription = "Passenger navigation",
                            nowPlayingDescription = "Now playing",
                            openMediaControlsDescription = "Open music",
                            previousTrackDescription = "Previous",
                            playDescription = "Play",
                            pauseDescription = "Pause",
                            nextTrackDescription = "Next",
                            brightnessNightDescription = "Brightness",
                            brightnessShortLabel = "Dim",
                            textSizeDescription = "Text size",
                            textSizeShortLabel = "Aa",
                            languageDescription = "Language",
                            languageShortLabel = "EN",
                            restModeDescription = "Rest mode",
                            restModeShortLabel = "Rest",
                            moreControlsDescription = "More controls",
                            emptyTrackTitle = "No track",
                            emptyTrackArtist = "No artist",
                        ),
                        actions = PassengerDockActions(
                            onTabSelected = {},
                            onOpenMediaControls = { events += "open" },
                            onPrevious = {},
                            onTogglePlayback = { events += "play" },
                            onNext = {},
                            onBrightnessNight = {},
                            onTextSize = {},
                            onLanguage = {},
                            onRestMode = {},
                        ),
                    )
                }
            }
        }

        compose.onNode(
            hasContentDescription("Play") and hasAnyAncestor(hasContentDescription(trackLabel)),
            useUnmergedTree = true,
        ).assertDoesNotExist()

        compose.onNodeWithContentDescription("INFO").assertIsDisplayed()
        compose.onNodeWithContentDescription("More controls").assertIsDisplayed()
        compose.onNodeWithContentDescription("Play").assertIsDisplayed().assertHasClickAction().performClick()
        compose.runOnIdle { assertEquals(listOf("play"), events) }
        val track = compose.onNodeWithContentDescription(trackLabel).assertIsDisplayed().assertHasClickAction()
        val bounds = track.getUnclippedBoundsInRoot()
        assertTrue("Track details must have at least a 48dp wide target", bounds.right - bounds.left >= 48.dp)
        track.performClick()
        compose.runOnIdle { assertEquals(listOf("play", "open"), events) }
    }
}
