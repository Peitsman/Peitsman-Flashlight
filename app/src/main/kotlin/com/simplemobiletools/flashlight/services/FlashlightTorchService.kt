package com.simplemobiletools.flashlight.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.simplemobiletools.flashlight.R
import com.simplemobiletools.flashlight.activities.MainActivity
import com.simplemobiletools.flashlight.helpers.ACTION_FLASHLIGHT_OFF
import com.simplemobiletools.flashlight.helpers.ACTION_FLASHLIGHT_ON
import com.simplemobiletools.flashlight.helpers.TORCH_NOTIFICATION_CHANNEL
import com.simplemobiletools.flashlight.helpers.TORCH_NOTIFICATION_ID

/**
 * Owns the device torch so it can be toggled from outside the UI (e.g. a Zebra
 * hardware trigger broadcasting [com.simplemobiletools.flashlight.helpers.ACTION_TOGGLE_FLASHLIGHT]).
 *
 * Running as a foreground service keeps the process alive so the torch stays on
 * while the app is in the background or closed; the framework turns the torch off
 * when the owning process dies, so a plain receiver would not be reliable.
 */
class FlashlightTorchService : Service() {
    private val cameraManager by lazy { getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    private var cameraId: String? = null

    @Volatile
    private var torchOn = false
    private var callbackRegistered = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == cameraId) {
                torchOn = enabled
                // If the torch was switched off (by us or by another app/system),
                // there is nothing left to keep alive.
                if (!enabled) {
                    stopForegroundCompat()
                    stopSelf()
                }
            }
        }

        override fun onTorchModeUnavailable(id: String) {
            if (id == cameraId) {
                torchOn = false
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        cameraId = findFlashCameraId()
        if (cameraId != null) {
            cameraManager.registerTorchCallback(torchCallback, null)
            callbackRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = cameraId
        if (id == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val desiredOn = when (intent?.action) {
            ACTION_FLASHLIGHT_ON -> true
            ACTION_FLASHLIGHT_OFF -> false
            else -> !torchOn // ACTION_TOGGLE_FLASHLIGHT (or anything else) toggles
        }

        if (desiredOn) {
            // Must enter the foreground promptly after startForegroundService().
            startForegroundCompat()
            try {
                cameraManager.setTorchMode(id, true)
                torchOn = true
            } catch (e: Exception) {
                stopForegroundCompat()
                stopSelf()
            }
        } else {
            try {
                cameraManager.setTorchMode(id, false)
            } catch (_: Exception) {
            }
            torchOn = false
            stopForegroundCompat()
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun findFlashCameraId(): String? {
        return try {
            cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun startForegroundCompat() {
        createChannelIfNeeded()

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val offIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FlashlightTorchService::class.java).setAction(ACTION_FLASHLIGHT_OFF),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, TORCH_NOTIFICATION_CHANNEL)
            .setSmallIcon(R.drawable.ic_flashlight_vector)
            .setContentTitle(getString(R.string.app_launcher_name))
            .setContentText(getString(R.string.flashlight_on_notification))
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.turn_off), offIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                TORCH_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(TORCH_NOTIFICATION_ID, notification)
        }
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(TORCH_NOTIFICATION_CHANNEL) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        TORCH_NOTIFICATION_CHANNEL,
                        getString(R.string.app_launcher_name),
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        if (callbackRegistered) {
            cameraManager.unregisterTorchCallback(torchCallback)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
