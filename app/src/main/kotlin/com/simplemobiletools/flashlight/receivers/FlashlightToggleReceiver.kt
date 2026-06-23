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
        val action = intent.action
        val pending = goAsync()
        Thread {
            try {
                handle(context.applicationContext, action)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun handle(context: Context, action: String?) {
        TorchController.init(context)

        // Decide based on the REAL torch state, not a remembered flag — the process
        // may have been killed while the torch stayed physically on, which would
        // otherwise need two presses to turn it off.
        val turnOn = when (action) {
            ACTION_FLASHLIGHT_ON -> true
            ACTION_FLASHLIGHT_OFF -> false
            else -> !TorchController.currentTorchState(context)
        }

        // Toggle directly. setTorchMode works from the background and even when the
        // app was fully closed, unlike starting a foreground service.
        TorchController.setTorch(context, turnOn)

        if (turnOn) {
            // Keep the process alive so the torch stays on while the app is closed.
            // If the OS blocks the background start (Android 12+), the torch was
            // already turned on above; grant "Appear on top" (SYSTEM_ALERT_WINDOW)
            // so the service may start and the light stays on reliably.
            val serviceIntent = Intent(context, FlashlightTorchService::class.java)
                .setAction(ACTION_FLASHLIGHT_ON)
            try {
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (e: Exception) {
            }
        }
        // For OFF there is nothing to start: a running keep-alive service notices the
        // torch went off (via its TorchCallback) and stops itself.
    }
}
