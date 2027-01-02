package com.ridecompanion.app

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PassengerShowcaseSmokeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val device get() = UiDevice.getInstance(instrumentation)

    @Test fun homeRendersAllPrimaryPassengerShortcuts() {
        launch("home")
        assertVisible("Welcome, Sam")
        assertVisible("Music")
        assertVisible("Comfort")
        assertVisible("Karaoke")
        assertVisible("Games & breaks")
        assertVisible("Guest Wi-Fi")
        assertVisible("Rest mode")
        assertVisible("Quick requests")
        assertVisible("Cooler")
    }

    @Test fun compactLandscapeKeepsAllPrimaryHomeActionsOnScreen() {
        device.executeShellCommand("wm size 800x480")
        device.executeShellCommand("wm density 160")
        device.setOrientationLeft()
        try {
            launch("home", textScale = 1.45f)
            listOf("Music", "Comfort", "Karaoke", "Games & breaks", "Guest Wi-Fi", "Rest mode")
                .forEach(::assertFullyVisible)
        } finally {
            device.unfreezeRotation()
            device.executeShellCommand("wm size reset")
            device.executeShellCommand("wm density reset")
        }
    }

    @Test fun musicSearchAndDisconnectedStatesRender() {
        launch("music")
        assertVisible("Search songs, artists, albums, or playlists")
        assertVisible("Golden Hour")

        launch("music", offline = true)
        assertVisible("Music is temporarily unavailable")
    }

    @Test fun comfortKaraokeGamesAndInfoScreensRender() {
        launch("comfort")
        assertVisible("Make yourself comfortable")
        assertVisible("Need a hand?")

        launch("karaoke")
        assertVisible("Golden Hour")
        assertVisible("Sittin' in the car")

        launch("games")
        assertVisible("Pick a game")

        launch("info")
        assertVisible("Meet your driver")
        assertVisible("Jordan")
    }

    @Test fun welcomeScreenShowsRiderNameAndContinueHint() {
        launch("welcome")
        assertVisible("Welcome, Sam")
        assertVisible("Hope you enjoy your ride.")
        assertVisible("If you need anything, please ask.")
        assertVisible("Tap here to continue your experience")
    }

    @Test fun wifiRestModeAndDriverConsoleRender() {
        launch("wifi")
        assertVisible("Guest Wi-Fi")
        assertVisible("Ride Guest")
        assertVisible("Show password")
        device.findObject(By.text("Show password")).click()
        assertVisible("Hide password")
        assertVisible("preview-only")

        launch("rest")
        assertVisible("Take a quiet moment")

        launch("driver")
        assertVisible("Driver setup")
        assertVisible("Next passenger · reset tablet")

        launch("driver-connect")
        assertVisible("Karaoke lyric timing")
        val connectPage = requireNotNull(device.findObject(By.scrollable(true))) {
            "Driver Connect content should expose a scrollable region"
        }
        val bounds = connectPage.visibleBounds
        assertTrue("Driver Connect scroll region should be large enough to gesture: $bounds", bounds.height() > 300)
        device.swipe(
            bounds.centerX(),
            bounds.bottom - bounds.height() / 5,
            bounds.centerX(),
            bounds.top + bounds.height() / 5,
            24,
        )
        device.waitForIdle()
        assertFullyVisible("Reset timing")
    }

    private fun launch(screen: String, offline: Boolean = false, textScale: Float = 1f) {
        val context = instrumentation.targetContext
        val intent = Intent(context, LauncherPreviewActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(LauncherPreviewActivity.EXTRA_SCREEN, screen)
            .putExtra(LauncherPreviewActivity.EXTRA_DARK, false)
            .putExtra(LauncherPreviewActivity.EXTRA_TEXT_SCALE, textScale)
            .putExtra(LauncherPreviewActivity.EXTRA_OFFLINE, offline)
            .putExtra(LauncherPreviewActivity.EXTRA_LANGUAGE, "en")
        context.startActivity(intent)
        device.waitForIdle()
    }

    private fun assertVisible(text: String) {
        assertTrue("Expected visible text: $text", device.wait(Until.hasObject(By.text(text)), 5_000))
    }

    private fun assertFullyVisible(text: String) {
        assertTrue("Expected visible text: $text", device.wait(Until.hasObject(By.text(text)), 5_000))
        val bounds = device.findObject(By.text(text)).visibleBounds
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.top >= 0)
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.left >= 0)
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.bottom <= device.displayHeight)
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.right <= device.displayWidth)
    }
}
