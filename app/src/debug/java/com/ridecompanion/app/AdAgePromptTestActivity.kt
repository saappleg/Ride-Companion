package com.ridecompanion.app

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView

/** Debug-only host for exercising the real age dialog on an emulator. */
class AdAgePromptTestActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var prompt: AdAgePrompt

    fun qrBitmapForTesting() = prompt.qrBitmapForTesting()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val campaign = if (intent.getStringExtra(EXTRA_BRAND) == "sniffies") {
            AdAccess.SNIFFIES
        } else {
            AdAccess.MEETMARKET
        }
        root = FrameLayout(this).apply {
            setBackgroundColor(0xFF17232D.toInt())
            addView(TextView(this@AdAgePromptTestActivity).apply {
                text = "Private ad playback preview"
                textSize = 25f
                setTextColor(0xFFFFFFFF.toInt())
                gravity = Gravity.CENTER
                contentDescription = "Mock advertisement"
            }, FrameLayout.LayoutParams(-1, -1))
        }
        setContentView(root)
        prompt = AdAgePrompt(
            this,
            root,
            Handler(Looper.getMainLooper()),
            campaign,
            pause = { true },
            advance = {
                root.removeAllViews()
                root.addView(TextView(this).apply {
                    text = "Next ad"
                    contentDescription = "Next ad"
                    textSize = 25f
                    setTextColor(0xFFFFFFFF.toInt())
                    gravity = Gravity.CENTER
                }, FrameLayout.LayoutParams(-1, -1))
            },
        )
        prompt.attach()
    }

    override fun onPause() {
        prompt.close()
        super.onPause()
    }

    override fun onDestroy() {
        prompt.close()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_BRAND = "ad_age_test_brand"
    }
}
