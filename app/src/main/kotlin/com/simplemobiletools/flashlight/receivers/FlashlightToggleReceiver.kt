package com.simplemobiletools.flashlight.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.simplemobiletools.flashlight.helpers.ACTION_FLASHLIGHT_OFF
import com.simplemobiletools.flashlight.helpers.ACTION_FLASHLIGHT_ON
import com.simplemobiletools.flashlight.helpers.ACTION_TOGGLE_FLASHLIGHT
import com.simplemobiletools.flashlight.services.FlashlightTorchService

/**
 * Entry point for toggling the flashlight from outside the app, e.g. a Zebra
 * hardware trigger mapped through StageNow/MX to broadcast one of the supported
 * actions. The work is delegated to [FlashlightTorchService] so the torch keeps
 * working while the app is in the background or closed.
 *
 * StageNow must send an *explicit* broadcast (target this app's package), since
 * Android 8+ does not deliver implicit broadcasts to manifest receivers.
 */
class FlashlightToggleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = when (intent.action) {
            ACTION_FLASHLIGHT_ON -> ACTION_FLASHLIGHT_ON
            ACTION_FLASHLIGHT_OFF -> ACTION_FLASHLIGHT_OFF
            else -> ACTION_TOGGLE_FLASHLIGHT
        }

        val serviceIntent = Intent(context, FlashlightTorchService::class.java).setAction(action)
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (e: Exception) {
            // On Android 12+ the OS can block starting a foreground service from
            // the background. On managed Zebra devices, exempt the app from
            // battery optimizations (StageNow PowerManager) so this succeeds.
        }
    }
}
