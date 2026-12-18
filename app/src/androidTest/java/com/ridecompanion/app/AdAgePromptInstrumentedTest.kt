package com.ridecompanion.app

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertNotNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdAgePromptInstrumentedTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val device get() = UiDevice.getInstance(instrumentation)

    @After fun closePreview() {
        runCatching { device.pressBack() }
    }

    @Test fun positiveConfirmationIsRequiredBeforeQrAppears() {
        val preview = launch()
        click("Learn more")
        assertVisible("Are you 18 or older?")
        assertNull(device.findObject(By.desc("Meetmarket QR code")))
        Thread.sleep(650)
        click("Yes, I’m 18 or older")
        assertEquals("https://meetmarket.io/about", decodeVisibleQr(preview, "Meetmarket QR code"))
        assertVisible("Done")
        click("Done")
        assertVisible("Next ad")
        assertNull(device.findObject(By.desc("Meetmarket QR code")))
    }

    @Test fun sniffiesConfirmationShowsOnlyItsAboutCode() {
        val preview = launch("sniffies")
        click("Learn more")
        assertVisible("Are you 18 or older?")
        assertNull(device.findObject(By.desc("Sniffies QR code")))
        Thread.sleep(650)
        click("Yes, I’m 18 or older")
        assertEquals("https://sniffies.com/pages/about-sniffies", decodeVisibleQr(preview, "Sniffies QR code"))
    }

    @Test fun cancelAndBackAdvanceWithoutShowingQr() {
        launch()
        click("Learn more")
        assertVisible("Are you 18 or older?")
        click("Cancel")
        assertVisible("Next ad")
        assertNull(device.findObject(By.desc("Meetmarket QR code")))

        launch()
        click("Learn more")
        assertVisible("Are you 18 or older?")
        device.pressBack()
        assertVisible("Next ad")
        assertNull(device.findObject(By.desc("Meetmarket QR code")))
    }

    @Test fun promptExpiresWithoutShowingQr() {
        launch()
        click("Learn more")
        assertVisible("Are you 18 or older?")
        assertNotNull(device.wait(Until.findObject(By.text("Next ad")), 17_000))
        assertNull(device.findObject(By.desc("Meetmarket QR code")))
    }

    @Test fun promptAndQrFitLandscapeWithLargerText() {
        device.executeShellCommand("settings put system font_scale 1.3")
        device.setOrientationLeft()
        try {
            launch()
            click("Learn more")
            assertVisible("Are you 18 or older?")
            Thread.sleep(650)
            click("Yes, I’m 18 or older")
            assertNotNull(device.wait(Until.findObject(By.desc("Meetmarket QR code")), 2_000))
            assertTrue(device.findObject(By.desc("Meetmarket QR code")).visibleBounds.width() >= 120)
        } finally {
            device.pressBack()
            device.unfreezeRotation()
            device.executeShellCommand("settings put system font_scale 1.0")
        }
    }

    @Test fun recreationRequiresFreshTap() {
        device.setOrientationNatural()
        val activity = launch()
        click("Learn more")
        assertVisible("Are you 18 or older?")
        instrumentation.runOnMainSync { activity.recreate() }
        assertTrue(device.wait(Until.hasObject(By.text("Learn more")), 3_000))
        assertNull(device.findObject(By.desc("Meetmarket QR code")))
        click("Learn more")
        assertVisible("Are you 18 or older?")
    }

    private fun launch(brand: String = "meetmarket"): AdAgePromptTestActivity {
        val context = instrumentation.targetContext
        val intent = Intent(context, AdAgePromptTestActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AdAgePromptTestActivity.EXTRA_BRAND, brand)
        }
        return instrumentation.startActivitySync(intent) as AdAgePromptTestActivity
    }

    private fun decodeVisibleQr(activity: AdAgePromptTestActivity, description: String): String {
        assertNotNull(device.wait(Until.findObject(By.desc(description)), 2_000))
        val bitmap = requireNotNull(activity.qrBitmapForTesting())
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return MultiFormatReader().decode(
            BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels))),
        ).text
    }

    private fun click(text: String) {
        val target = device.wait(Until.findObject(By.text(text)), 2_000)
        assertNotNull("Missing button: $text", target)
        target.click()
    }

    private fun assertVisible(text: String) {
        assertNotNull("Missing text: $text", device.wait(Until.findObject(By.text(text)), 2_000))
    }
}
