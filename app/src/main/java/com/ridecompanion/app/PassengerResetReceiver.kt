package com.ridecompanion.app

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

internal fun registerPassengerResetReceiver(activity: Activity): BroadcastReceiver {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BridgeProtocol.ACTION_RETURN_TO_LAUNCHER) activity.finish()
        }
    }
    ContextCompat.registerReceiver(
        activity,
        receiver,
        IntentFilter(BridgeProtocol.ACTION_RETURN_TO_LAUNCHER),
        ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    return receiver
}
