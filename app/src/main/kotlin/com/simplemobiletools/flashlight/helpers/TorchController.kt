package com.simplemobiletools.flashlight.helpers

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.HandlerThread
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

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

    /**
     * Reads the *real* current torch state, rather than trusting [isOn].
     *
     * This matters when the app's process was killed while the torch stayed
     * physically on (some devices keep it): a fresh process would otherwise
     * assume "off" and need two presses to turn the light off. Registering a
     * TorchCallback delivers the current state once; we briefly wait for it.
     *
     * Must NOT be called from the main thread — it blocks for up to ~500 ms.
     */
    fun currentTorchState(context: Context): Boolean {
        init(context)
        val id = cameraId ?: return isOn
        val manager = cameraManager ?: return isOn

        val result = AtomicBoolean(isOn)
        val latch = CountDownLatch(1)
        val thread = HandlerThread("torch-state-probe").apply { start() }
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(camId: String, enabled: Boolean) {
                if (camId == id) {
                    result.set(enabled)
                    latch.countDown()
                }
            }

            override fun onTorchModeUnavailable(camId: String) {
                if (camId == id) {
                    result.set(false)
                    latch.countDown()
                }
            }
        }

        return try {
            manager.registerTorchCallback(callback, Handler(thread.looper))
            latch.await(500, TimeUnit.MILLISECONDS)
            isOn = result.get()
            isOn
        } catch (e: Exception) {
            isOn
        } finally {
            try {
                manager.unregisterTorchCallback(callback)
            } catch (e: Exception) {
            }
            thread.quitSafely()
        }
    }
}
