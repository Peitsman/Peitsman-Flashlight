package com.simplemobiletools.flashlight.helpers

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager

/**
 * Single, process-wide owner of the torch state.
 *
 * Keeping the state here (instead of inside a Service instance) means the on/off
 * status survives a Service being recreated, and a registered [CameraManager.TorchCallback]
 * keeps [isOn] in sync with reality even when the torch is changed elsewhere (the
 * in-app button, another app, or the system). That makes "toggle" reliable.
 */
object TorchController {
    @Volatile
    var isOn: Boolean = false
        private set

    private var cameraManager: CameraManager? = null
    private var cameraId: String? = null
    private var initialized = false

    val flashCameraId: String?
        get() = cameraId

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == cameraId) {
                isOn = enabled
            }
        }

        override fun onTorchModeUnavailable(id: String) {
            if (id == cameraId) {
                isOn = false
            }
        }
    }

    @Synchronized
    fun init(context: Context) {
        if (initialized) {
            return
        }

        val manager = context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        cameraManager = manager
        cameraId = try {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            null
        }

        if (cameraId != null) {
            try {
                manager.registerTorchCallback(torchCallback, null)
                initialized = true
            } catch (e: Exception) {
            }
        }
    }

    fun hasTorch(context: Context): Boolean {
        init(context)
        return cameraId != null
    }

    @Synchronized
    fun setTorch(context: Context, on: Boolean): Boolean {
        init(context)
        val id = cameraId ?: return false
        return try {
            cameraManager?.setTorchMode(id, on)
            isOn = on
            true
        } catch (e: Exception) {
            false
        }
    }
}
