package com.simplemobiletools.flashlight.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.simplemobiletools.flashlight.R
import com.simplemobiletools.flashlight.activities.MainActivity
import com.simplemobiletools.flashlight.helpers.ACTION_FLASHLIGHT_OFF
import com.simplemobiletools.flashlight.helpers.TORCH_NOTIFICATION_CHANNEL
import com.simplemobiletools.flashlight.helpers.TORCH_NOTIFICATION_ID
import com.simplemobiletools.flashlight.helpers.TorchController

/**
 * Keeps the process alive (and shows an ongoing notification) while the torch is
 * on, so a torch toggled from a hardware button stays on while the app is in the
 * background or closed — the framework turns the torch off when the owning
 * process dies. The actual on/off is owned by [TorchController].
 */
class FlashlightTorchService : Service() {
    private val cameraManager by lazy { getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    private var callbackRegistered = false

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            // If the torch was switched off by anyone, there is nothing left to keep alive.
            if (id == TorchController.flashCameraId && !enabled) {
                stopForegroundCompat()
                stopSelf()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        TorchController.init(this)
        if (TorchController.flashCameraId != null) {
            try {
                cameraManager.registerTorchCallback(torchCallback, null)
                callbackRegistered = true
            } catch (e: Exception) {
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!TorchController.hasTorch(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_FLASHLIGHT_OFF) {
            TorchController.setTorch(this, false)
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        // ON: enter the foreground promptly, then make sure the torch is on.
        startForegroundCompat()
        TorchController.setTorch(this, true)
        return START_NOT_STICKY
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
