package com.ridecompanion.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class RestModeActivity : Activity() {
    private var passengerResetReceiver: BroadcastReceiver? = null

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        passengerResetReceiver = registerPassengerResetReceiver(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            // Entering rest mode should never brighten a rider's night setting.
            val currentBrightness = PassengerDisplaySettings.effectiveBrightness(this@RestModeActivity)
                ?.div(100f) ?: PassengerDisplaySettings.screensaverDimBrightness(this@RestModeActivity)
            screenBrightness = minOf(currentBrightness, PassengerDisplaySettings.screensaverDimBrightness(this@RestModeActivity))
        }
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
            setBackgroundColor(Color.rgb(12, 18, 16))
            contentDescription = labelText("Rest mode")
            isFocusable = true
            setOnClickListener { finish() }
        }
        root.addView(TextView(this).apply {
            text = labelText("Take a quiet moment")
            textSize = scaled(25f)
            setTextColor(Color.rgb(218, 228, 218))
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = labelText("The screen is dimmed. Tap anywhere to return.")
            textSize = scaled(14f)
            setTextColor(Color.rgb(211, 222, 213))
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        })
        setContentView(root)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun scaled(size: Float) = size * PassengerDisplaySettings.textScale(this)
    private fun labelText(value: String) = PassengerStrings.translate(this, value)

    override fun onDestroy() {
        passengerResetReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onDestroy()
    }
}
