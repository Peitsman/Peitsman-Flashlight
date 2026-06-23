package com.simplemobiletools.flashlight.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.simplemobiletools.flashlight.helpers.ACTION_FLASHLIGHT_OFF
import com.simplemobiletools.flashlight.helpers.ACTION_FLASHLIGHT_ON
import com.simplemobiletools.flashlight.helpers.TorchController
import com.simplemobiletools.flashlight.services.FlashlightTorchService

/**
 * Entry point for toggling the flashlight from outside the app, e.g. a Zebra
 * hardware trigger mapped through StageNow/MX to broadcast one of the supported
 * actions. StageNow must send an *explicit* broadcast (set the Package), since
 * Android 8+ does not deliver implicit broadcasts to manifest receivers.
 */
class FlashlightToggleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TorchController.init(context)

        val turnOn = when (intent.action) {
            ACTION_FLASHLIGHT_ON -> true
            ACTION_FLASHLIGHT_OFF -> false
            else -> !TorchController.isOn
        }

        // Toggle the torch right here. setTorchMode works from the background and
        // even when the app was fully closed, unlike starting a foreground service.
        TorchController.setTorch(context, turnOn)

        // Keep the process alive via the foreground service so the torch stays on
        // while the app is closed. If the OS blocks starting it from the background
        // (Android 12+), the torch was already toggled above; grant the app
        // "Appear on top" (SYSTEM_ALERT_WINDOW) so the service may start and the
        // light stays on reliably.
        val serviceIntent = Intent(context, FlashlightTorchService::class.java)
            .setAction(if (turnOn) ACTION_FLASHLIGHT_ON else ACTION_FLASHLIGHT_OFF)
        try {
            if (turnOn) {
                ContextCompat.startForegroundService(context, serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (e: Exception) {
        }
    }
}
