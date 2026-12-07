package com.ridecompanion.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.widget.Button

object RideButtonStyle {
    enum class Variant { PRIMARY, SECONDARY, DARK }

    private const val GREEN = 0xFF2D5945.toInt()
    private const val DARK_GREEN = 0xFF244939.toInt()
    private const val DEEP_GREEN = 0xFF1D3B2E.toInt()
    private const val SOFT_GREEN = 0xFFEDF2EB.toInt()
    private const val PRESSED_GREEN = 0xFFDCE8DE.toInt()
    private const val DISABLED = 0xFFE1E7E2.toInt()
    private const val DISABLED_NIGHT = 0xFF303832.toInt()
    private const val TEXT_DISABLED_LIGHT = 0xFF4D5B52.toInt()
    private const val TEXT_DISABLED_DARK = 0xFFDCE6DE.toInt()

    fun apply(context: Context, button: Button, variant: Variant, radiusDp: Int = 16) {
        button.backgroundTintList = null
        button.background = buttonBackground(context, variant, radiusDp)
        button.setTextColor(textColors(variant, PassengerDisplaySettings.isNightMode(context)))
        button.elevation = dp(context, 2).toFloat()
        button.stateListAnimator = null
        button.minHeight = dp(context, 52)
        button.setPadding(dp(context, 16), dp(context, 5), dp(context, 16), dp(context, 5))
        button.isFocusable = true
        button.isClickable = true
    }

    fun surface(
        context: Context,
        fill: Int,
        stroke: Int,
        radiusDp: Int = 14,
        rippleColor: Int = 0x28415F4F,
    ): Drawable {
        val shape = GradientDrawable().apply {
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(PassengerDisplaySettings.backgroundColor(context, fill))
            setStroke(dp(context, 1), PassengerDisplaySettings.backgroundColor(context, stroke))
        }
        val mask = GradientDrawable().apply {
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask)
    }

    private fun buttonBackground(context: Context, variant: Variant, radiusDp: Int): Drawable {
        val night = PassengerDisplaySettings.isNightMode(context)
        val states = arrayOf(
            intArrayOf(android.R.attr.state_pressed),
            intArrayOf(android.R.attr.state_selected),
            intArrayOf(-android.R.attr.state_enabled),
            intArrayOf(),
        )
        val fills = when (variant) {
            Variant.PRIMARY -> intArrayOf(DARK_GREEN, DEEP_GREEN, if (night) DISABLED_NIGHT else DISABLED, GREEN)
            Variant.SECONDARY -> if (night) intArrayOf(
                0xFF354239.toInt(), 0xFF3B5945.toInt(), 0xFF303832.toInt(), 0xFF252F28.toInt(),
            ) else intArrayOf(PRESSED_GREEN, GREEN, DISABLED, SOFT_GREEN)
            Variant.DARK -> intArrayOf(0xFF4B705B.toInt(), 0xFF315744.toInt(), if (night) DISABLED_NIGHT else DISABLED, 0xFF40634F.toInt())
        }
        val strokes = when (variant) {
            Variant.PRIMARY -> intArrayOf(DEEP_GREEN, DEEP_GREEN, DISABLED, 0xFF294B3C.toInt())
            Variant.SECONDARY -> if (night) intArrayOf(
                0xFF526357.toInt(), 0xFF678471.toInt(), 0xFF465148.toInt(), 0xFF435247.toInt(),
            ) else intArrayOf(0xFFB8C9BA.toInt(), DEEP_GREEN, DISABLED, 0xFFC9D7CA.toInt())
            Variant.DARK -> intArrayOf(0xFF315744.toInt(), DEEP_GREEN, DISABLED, 0xFF2C4838.toInt())
        }
        val shape = GradientDrawable().apply {
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(ColorStateList(states, fills))
            setStroke(dp(context, 1), ColorStateList(states, strokes))
        }
        val mask = GradientDrawable().apply {
            cornerRadius = dp(context, radiusDp).toFloat()
            setColor(Color.WHITE)
        }
        val ripple = if (night && variant == Variant.SECONDARY) 0x4489A995
        else if (variant == Variant.SECONDARY) 0x38505F55 else 0x38FFFFFF
        return RippleDrawable(ColorStateList.valueOf(ripple), shape, mask)
    }

    private fun textColors(variant: Variant, night: Boolean) = ColorStateList(
        arrayOf(
            intArrayOf(android.R.attr.state_selected),
            intArrayOf(-android.R.attr.state_enabled),
            intArrayOf(),
        ),
        intArrayOf(
            Color.WHITE,
            if (night) TEXT_DISABLED_DARK else TEXT_DISABLED_LIGHT,
            if (variant == Variant.SECONDARY && night) 0xFFDCE7DE.toInt()
            else if (variant == Variant.SECONDARY) GREEN else Color.WHITE,
        ),
    )

    private fun dp(context: Context, value: Int) = (value * context.resources.displayMetrics.density).toInt()
}
