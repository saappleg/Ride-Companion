package com.ridecompanion.app

import android.content.Context
import android.graphics.Color
import android.view.Window
import android.view.WindowManager
import java.util.Calendar

object PassengerDisplaySettings {
    private const val PREF_AUTO_DIM = "auto_night_dim_enabled"
    private const val PREF_APPEARANCE = "passenger_appearance"
    private const val PREF_NIGHT_START = "night_start_minute"
    private const val PREF_NIGHT_END = "night_end_minute"
    private const val PREF_NIGHT_BRIGHTNESS = "night_brightness"

    fun textScale(context: Context): Float {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val level = prefs.getInt(
            "passenger_text_scale_level",
            if (prefs.getBoolean("large_passenger_text", false)) 1 else 0,
        ).coerceIn(0, 2)
        return when (level) {
            1 -> 1.25f
            2 -> 1.45f
            else -> 1f
        }
    }

    fun isNightDimActive(context: Context, atMillis: Long = System.currentTimeMillis()): Boolean {
        return preferences(context).getBoolean(PREF_AUTO_DIM, true) && isWithinNightHours(context, atMillis)
    }

    private fun isWithinNightHours(context: Context, atMillis: Long): Boolean {
        val prefs = preferences(context)
        val calendar = Calendar.getInstance().apply { timeInMillis = atMillis }
        val now = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val start = prefs.getInt(PREF_NIGHT_START, 21 * 60).coerceIn(0, 1439)
        val end = prefs.getInt(PREF_NIGHT_END, 7 * 60).coerceIn(0, 1439)
        if (start == end) return true
        return if (start < end) now in start until end else now >= start || now < end
    }

    fun isNightMode(context: Context, atMillis: Long = System.currentTimeMillis()): Boolean {
        return when (preferences(context).getString(PREF_APPEARANCE, "auto")) {
            "dark" -> true
            "light" -> false
            else -> isWithinNightHours(context, atMillis)
        }
    }

    fun nightBrightness(context: Context): Int = preferences(context)
        .getInt(PREF_NIGHT_BRIGHTNESS, 12).coerceIn(5, 40)

    fun screensaverDimBrightness(context: Context): Float {
        val percent = if (isNightDimActive(context)) maxOf(12, nightBrightness(context)) else 25
        return percent / 100f
    }

    fun effectiveBrightness(context: Context): Int? {
        val prefs = preferences(context)
        return if (isNightDimActive(context)) nightBrightness(context)
        else if (prefs.contains("passenger_brightness")) prefs.getInt("passenger_brightness", 80).coerceIn(20, 100)
        else null
    }

    fun applyBrightness(window: Window, context: Context) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val percent = effectiveBrightness(context)
        window.attributes = window.attributes.apply {
            screenBrightness = percent?.div(100f) ?: -1f
        }
    }

    fun backgroundColor(context: Context, original: Int): Int {
        if (!isNightMode(context)) return original
        return when (original) {
            Color.WHITE -> 0xFF202823.toInt()
            0xFFF6F4EE.toInt(), 0xFFF4F5EF.toInt(), 0xFFF5F6F1.toInt() -> 0xFF131915.toInt()
            0xFFEDF2EB.toInt(), 0xFFE7F0E8.toInt(), 0xFFE8EFE9.toInt() -> 0xFF29362D.toInt()
            0xFFE8E6DE.toInt(), 0xFFE7EBE4.toInt(), 0xFFCCD5CC.toInt() -> 0xFF39443C.toInt()
            0xFFF5E7E5.toInt() -> 0xFF3A2928.toInt()
            else -> original
        }
    }

    fun textColor(context: Context, original: Int): Int {
        if (!isNightMode(context)) return original
        val mapped = when (original) {
            0xFF1C312B.toInt() -> 0xFFE5ECE6.toInt()
            0xFF5D6B63.toInt(), 0xFF7E8982.toInt() -> 0xFFADB8B0.toInt()
            0xFF2D5945.toInt(), 0xFF345F4F.toInt() -> 0xFF9BC8A9.toInt()
            else -> null
        }
        if (mapped != null) return mapped
        if (contrastRatio(original, DARK_CONTENT) >= MIN_NIGHT_TEXT_CONTRAST) return original
        val target = if (Color.green(original) > Color.red(original) * 1.08f) SOFT_GREEN_TEXT else 0xFFE5ECE6.toInt()
        for (step in 1..10) {
            val candidate = blend(original, target, step / 10f)
            if (contrastRatio(candidate, DARK_CONTENT) >= MIN_NIGHT_TEXT_CONTRAST) return candidate
        }
        return target
    }

    private fun contrastRatio(foreground: Int, background: Int): Double {
        val first = relativeLuminance(foreground)
        val second = relativeLuminance(background)
        val lighter = maxOf(first, second)
        val darker = minOf(first, second)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(color: Int): Double {
        fun channel(value: Int): Double {
            val normalized = value / 255.0
            return if (normalized <= 0.04045) normalized / 12.92 else Math.pow((normalized + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(Color.red(color)) + 0.7152 * channel(Color.green(color)) + 0.0722 * channel(Color.blue(color))
    }

    private fun blend(from: Int, to: Int, amount: Float): Int = Color.rgb(
        (Color.red(from) + (Color.red(to) - Color.red(from)) * amount).toInt().coerceIn(0, 255),
        (Color.green(from) + (Color.green(to) - Color.green(from)) * amount).toInt().coerceIn(0, 255),
        (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * amount).toInt().coerceIn(0, 255),
    )

    private fun preferences(context: Context) =
        context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)

    private const val MIN_NIGHT_TEXT_CONTRAST = 4.5
    private const val DARK_CONTENT = 0xFF202823.toInt()
    private const val SOFT_GREEN_TEXT = 0xFFD8EBDD.toInt()
}
