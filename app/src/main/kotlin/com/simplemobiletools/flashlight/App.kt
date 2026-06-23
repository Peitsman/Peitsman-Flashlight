package com.simplemobiletools.flashlight

import android.app.Application
import com.simplemobiletools.commons.extensions.checkUseEnglish
import com.simplemobiletools.flashlight.helpers.TorchController

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        checkUseEnglish()
        // Start tracking the real torch state as soon as the process is alive, so a
        // hardware-button toggle has an accurate on/off state to work from.
        TorchController.init(this)
    }
}
