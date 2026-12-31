package com.ridecompanion.app

import android.content.Context
import android.content.ContentValues
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import androidx.compose.ui.graphics.asImageBitmap
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Captures MainActivity's real passenger shell; demo playback exists only inside this test. */
@RunWith(AndroidJUnit4::class)
class MainActivityResponsiveShellScreenshotTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device by lazy { UiDevice.getInstance(instrumentation) }
    private val appContext: Context get() = instrumentation.targetContext
    private lateinit var preferences: SharedPreferences
    private var originalPreferences: Map<String, Any?> = emptyMap()

    @Before
    fun saveAppState() {
        preferences = appContext.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        originalPreferences = preferences.all.mapValues { (_, value) ->
            if (value is Set<*>) value.toSet() else value
        }
        screenshotDirectory.deleteRecursively()
        assertTrue("Could not create emulator screenshot directory", screenshotDirectory.mkdirs())
    }

    @After
    fun restoreDeviceAndAppState() {
        try {
            device.unfreezeRotation()
        } catch (_: Exception) {
            // The emulator may already be tearing down after an instrumentation failure.
        }
        try {
            device.executeShellCommand("wm size reset")
        } catch (_: Exception) {
            // Best-effort cleanup keeps a failed screenshot test from masking its original error.
        }
        try {
            device.executeShellCommand("wm density reset")
        } catch (_: Exception) {
            // Best-effort cleanup keeps a failed screenshot test from masking its original error.
        }
        if (::preferences.isInitialized) {
            val editor = preferences.edit().clear()
            originalPreferences.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> editor.putStringSet(key, HashSet(value.filterIsInstance<String>()))
                }
            }
            editor.commit()
        }
    }

    @Test
    fun capturesTheRealLauncherShellAtCompactTabletAndLargeTextSizes() {
        captureShell(
            name = "launcher-shell-800x480-light",
            width = 800,
            height = 480,
            appearance = "light",
            textScaleLevel = 0,
            expectCompactNavigation = true,
        )
        captureShell(
            name = "launcher-shell-800x480-large-text",
            width = 800,
            height = 480,
            appearance = "light",
            textScaleLevel = 2,
            expectCompactNavigation = true,
        )
        captureShell(
            name = "launcher-shell-1024x600-dark",
            width = 1024,
            height = 600,
            appearance = "dark",
            textScaleLevel = 0,
            expectCompactNavigation = false,
        )
        captureShell(
            name = "launcher-shell-1024x600-large-text",
            width = 1024,
            height = 600,
            appearance = "light",
            textScaleLevel = 2,
            expectCompactNavigation = true,
        )
    }

    private fun captureShell(
        name: String,
        width: Int,
        height: Int,
        appearance: String,
        textScaleLevel: Int,
        expectCompactNavigation: Boolean,
    ) {
        device.executeShellCommand("wm size ${width}x$height")
        device.executeShellCommand("wm density 160")
        device.waitForIdle()
        assertEquals("Unexpected emulator width after wm size", width, device.displayWidth)
        assertEquals("Unexpected emulator height after wm size", height, device.displayHeight)

        preferences.edit().clear()
            .putString("tablet_driver_pin_hash", "instrumentation-only")
            .putString("passenger_appearance", appearance)
            .putString("passenger_language", "en")
            .putInt("passenger_text_scale_level", textScaleLevel)
            .commit()

        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        appContext.startActivity(android.content.Intent(appContext, MainActivity::class.java).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        })
        val activity = monitor.waitForActivityWithTimeout(10_000) as? MainActivity
        instrumentation.removeMonitor(monitor)
        assertNotNull("MainActivity did not launch for $name", activity)
        val mainActivity = requireNotNull(activity)

        try {
            if (mainActivity.resources.configuration.smallestScreenWidthDp < 600) {
                // 800x480 dp is intentionally below the app's tablet-width qualifier. Invoke the
                // existing launcher entry point so the test still exercises its real shell/layout.
                instrumentation.runOnMainSync { invokePrivate(mainActivity, "showPassengerLauncher") }
            }
            setFictionalPlaybackState(mainActivity)
            device.waitForIdle()

            val navHome = findDescription("Home")
            val navBounds = navHome.visibleBounds
            val nowPlaying = findDescription("Golden Hour. JVKE. Open playback controls")
            val mediaBounds = nowPlaying.visibleBounds
            assertTrue("Now-playing media surface is clipped: $mediaBounds", mediaBounds.width() > 0 && mediaBounds.height() > 0)
            listOf("Previous track", "Pause music", "Next track").forEach { description ->
                val control = device.wait(Until.findObject(By.desc(description)), 5_000)
                assertNotNull("Playback control is absent from the media surface: $description", control)
                val bounds = requireNotNull(control).visibleBounds
                assertTrue("Playback target is too small for $description: $bounds", bounds.width() >= 48 && bounds.height() >= 48)
            }

            if (expectCompactNavigation) {
                assertTrue("Expected bottom navigation in compact layout: $navBounds", navBounds.top > height * 0.70f)
                assertTrue("Compact media bar should sit above navigation: $mediaBounds / $navBounds", mediaBounds.bottom <= navBounds.top + 16)
            } else {
                assertTrue("Expected a left navigation rail in tablet layout: $navBounds", navBounds.left < width * 0.20f)
                assertTrue("Expected the media panel on the right: $mediaBounds", mediaBounds.left > width * 0.65f)
            }
            assertTrue("Navigation destination is outside the screen: $navBounds", navBounds.left >= 0 && navBounds.right <= width && navBounds.top >= 0 && navBounds.bottom <= height)

            if (width == 800 && textScaleLevel == 2) {
                listOf("Music", "Comfort", "Karaoke", "Games & breaks", "Rest mode")
                    .forEach(::assertFullyVisible)
            }

            val screenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot()) {
                "Android could not capture $name"
            }
            File(screenshotDirectory, "$name.png").outputStream().use {
                assertTrue("Could not encode screenshot $name", screenshot.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            persistScreenshotForHost(name, screenshot)
            screenshot.recycle()
            if (width == 800 && textScaleLevel == 0) {
                verifyCompactCarJamOpensAndCloses(mainActivity)
                verifyCompactLegacyRemoteRequiresConnection(mainActivity)
            }
            if (width == 1024 && appearance == "dark") {
                verifySteadlaneBookingOpensAndCloses()
                instrumentation.runOnMainSync { invokePrivate(mainActivity, "showDeveloperPanel") }
                val wifi = requireNotNull(device.wait(Until.findObject(By.text("Guest Wi-Fi").clickable(true)), 5000))
                device.waitForIdle()
                val settings = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
                persistScreenshotForHost("driver-tablet-settings", settings)
                settings.recycle()
                wifi.click()
                assertTrue("Wi-Fi editor did not open", device.wait(Until.hasObject(By.desc("Wi-Fi network name")), 5000))
            }
        } finally {
            instrumentation.runOnMainSync { mainActivity.finish() }
            device.waitForIdle()
        }
    }

    private fun verifyCompactCarJamOpensAndCloses(activity: MainActivity) {
        instrumentation.runOnMainSync {
            // Supply a local QR without connecting the test to a live passenger music room.
            invokePrivate(activity, "stopPassengerMusicRemoteSession")
            val qr = WifiQrCode.createBitmap("https://example.com/car-jam-test", size = 240)
            setPrivateField(activity, "carJamMode", true)
            setPrivateField(activity, "passengerMusicRemoteStatus", PassengerMusicRemoteStatus.CONNECTED)
            setPrivateField(activity, "passengerMusicRemoteQrImage", qr.asImageBitmap())
            invokePrivate(activity, "updateExpressiveScreens")
        }
        val button = requireNotNull(device.wait(Until.findObject(By.text("Car Jam").clickable(true)), 5_000)) {
            "Compact Car Jam entry did not appear. ${remoteUiDiagnostics(activity, "car-jam")}"
        }
        val bounds = button.visibleBounds
        assertTrue("Car Jam target is too small: $bounds", bounds.width() >= 48 && bounds.height() >= 48)
        button.click()
        val qrVisible = device.wait(Until.hasObject(By.desc("Join Car Jam")), 5_000)
        assertTrue(
            if (qrVisible) "Car Jam QR is visible" else
                "Car Jam QR did not appear after clicking $bounds. ${remoteUiDiagnostics(activity, "car-jam-qr")}",
            qrVisible,
        )
        val done = requireNotNull(device.wait(Until.findObject(By.text("Done")), 5_000)) {
            "Car Jam close button did not appear"
        }
        done.click()
        assertTrue("Car Jam dialog did not close", device.wait(Until.gone(By.desc("Join Car Jam")), 5_000))
    }

    private fun verifyCompactLegacyRemoteRequiresConnection(activity: MainActivity) {
        instrumentation.runOnMainSync {
            setPrivateField(activity, "carJamMode", false)
            invokePrivate(activity, "updateExpressiveScreens")
        }
        val remote = requireNotNull(device.wait(Until.findObject(By.text("Music remote").clickable(true)), 5_000)) {
            "Compact music remote entry did not appear. ${remoteUiDiagnostics(activity, "music-remote")}"
        }
        remote.click()
        val prompt = By.descContains("Want to control music with your phone?")
        assertTrue("Legacy music remote QR did not appear", device.wait(Until.hasObject(prompt), 5_000))
        requireNotNull(device.wait(Until.findObject(By.text("Done")), 5_000)).click()
        assertTrue("Legacy music remote did not close", device.wait(Until.gone(prompt), 5_000))
        instrumentation.runOnMainSync {
            setPrivateField(activity, "playerConnected", false)
            invokePrivate(activity, "updateExpressiveScreens")
        }
        assertTrue("Legacy remote should be unavailable when the phone is disconnected", device.wait(
            Until.gone(By.text("Music remote").clickable(true)), 5_000,
        ))
    }

    private fun remoteUiDiagnostics(activity: MainActivity, name: String): String {
        val fields = mutableListOf<String>()
        instrumentation.runOnMainSync {
            for (key in listOf("carJamMode", "playerConnected", "passengerMusicRemoteStatus", "passengerMusicRemoteQrImage", "remoteSessionGeneration", "passengerRoot", "compactPassengerTabs")) {
                val value = runCatching {
                    activity.javaClass.getDeclaredField(key).apply { isAccessible = true }.get(activity)
                }.getOrNull()
                fields += "$key=${if (key == "passengerRoot" || key == "passengerMusicRemoteQrImage") value != null else value}"
            }
        }
        val hierarchy = File(appContext.filesDir, "qa/$name-hierarchy.xml")
        runCatching { device.dumpWindowHierarchy(hierarchy) }
        val xml = runCatching { hierarchy.readText() }.getOrDefault("hierarchy unavailable")
        // Include the visible accessibility nodes in the test failure as CI may
        // not collect app-private files when an assertion fails.
        val attributes = Regex("([\\w-]+)=\"([^\"]*)\"")
        val nodes = Regex("<node\\b[^>]*>").findAll(xml).map { node ->
            attributes.findAll(node.value).associate { it.groupValues[1] to it.groupValues[2] }
        }.filter { it["text"].orEmpty().isNotBlank() || it["content-desc"].orEmpty().isNotBlank() }
            .take(100).joinToString(" ") {
                "[text=${it["text"]}, desc=${it["content-desc"]}, clickable=${it["clickable"]}, bounds=${it["bounds"]}]"
            }
        val screenshot = runCatching { instrumentation.uiAutomation.takeScreenshot() }.getOrNull()
        if (screenshot != null) {
            runCatching {
                File(appContext.filesDir, "qa/$name-failure.png").outputStream().use {
                    screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
            screenshot.recycle()
        }
        return "${fields.joinToString()}; nodes=$nodes"
    }

    private fun verifySteadlaneBookingOpensAndCloses() {
        val tileText = "Enjoyed this ride?"
        repeat(4) {
            if (device.findObject(By.textContains(tileText)) == null) {
                device.swipe(device.displayWidth / 2, device.displayHeight * 4 / 5,
                    device.displayWidth / 2, device.displayHeight * 2 / 5, 20)
                device.waitForIdle()
            }
        }
        val tile = requireNotNull(device.wait(Until.findObject(By.textContains(tileText)), 5_000)) {
            "Steadlane booking tile did not appear on Home"
        }
        tile.click()
        assertTrue("Steadlane booking QR did not render", device.wait(
            Until.hasObject(By.desc("QR code for Steadlane: https://steadlane.now")), 5_000,
        ))
        val close = requireNotNull(device.wait(Until.findObject(By.text("Close")), 5_000)) {
            "Steadlane booking close button did not appear"
        }
        close.click()
        assertTrue("Steadlane booking dialog did not close", device.wait(
            Until.gone(By.desc("QR code for Steadlane: https://steadlane.now")), 5_000,
        ))
    }

    private fun setFictionalPlaybackState(activity: MainActivity) {
        instrumentation.runOnMainSync {
            val artwork = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(artwork)
            canvas.drawColor(android.graphics.Color.rgb(47, 66, 90))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(243, 180, 99) }
            canvas.drawCircle(112f, 48f, 34f, paint)
            paint.color = android.graphics.Color.rgb(113, 174, 156)
            canvas.drawRoundRect(RectF(22f, 76f, 138f, 142f), 28f, 28f, paint)

            setPrivateField(activity, "activePassengerTab", "Home")
            setPrivateField(activity, "playerConnected", true)
            setPrivateField(activity, "musicAvailable", true)
            setPrivateField(activity, "currentTrackTitle", "Golden Hour")
            setPrivateField(activity, "currentTrackArtist", "JVKE")
            setPrivateField(activity, "currentTrackPlaying", true)
            setPrivateField(activity, "currentTrackArtworkBitmap", artwork)
            invokePrivate(activity, "updateExpressiveScreens")
        }
    }

    private fun persistScreenshotForHost(name: String, screenshot: Bitmap) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/RideCompanionQA")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = appContext.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create shared screenshot for $name")
        resolver.openOutputStream(uri, "w")?.use { output ->
            assertTrue("Could not encode shared screenshot $name", screenshot.compress(Bitmap.CompressFormat.PNG, 100, output))
        } ?: error("Could not open shared screenshot for $name")
        resolver.update(uri, ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }, null, null)
    }

    private fun findDescription(description: String) = device.wait(
        Until.findObject(By.desc(description)),
        5_000,
    ) ?: error("Expected launcher accessibility node: $description")

    private fun assertFullyVisible(text: String) {
        assertTrue("Expected visible text: $text", device.wait(Until.hasObject(By.text(text)), 5_000))
        val bounds = device.findObject(By.text(text)).visibleBounds
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.top >= 0)
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.left >= 0)
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.bottom <= device.displayHeight)
        assertTrue("$text is clipped at $bounds on ${device.displayWidth}x${device.displayHeight}", bounds.right <= device.displayWidth)
    }

    private fun invokePrivate(target: Any, methodName: String) {
        target.javaClass.getDeclaredMethod(methodName).apply {
            isAccessible = true
            invoke(target)
        }
    }

    private fun setPrivateField(target: Any, fieldName: String, value: Any?) {
        target.javaClass.getDeclaredField(fieldName).apply {
            isAccessible = true
            set(target, value)
        }
    }

    private val screenshotDirectory: File
        get() = File(appContext.filesDir, "qa")
}
