package com.ridecompanion.app

import android.annotation.SuppressLint

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController

/** Shared fullscreen behavior for passenger games and their dialogs. */
internal object PassengerGameUi {
    fun prepare(activity: Activity) {
        activity.window.requestFeature(Window.FEATURE_NO_TITLE)
        applyFullscreen(activity.window)
    }

    @SuppressLint("NewApi")
    fun applyFullscreen(window: Window) {
        val controller = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.decorView.windowInsetsController
        } else null
        if (controller != null) {
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars() or WindowInsets.Type.captionBar())
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
    }
}
