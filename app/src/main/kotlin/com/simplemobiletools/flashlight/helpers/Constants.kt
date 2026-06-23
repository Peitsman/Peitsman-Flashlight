package com.simplemobiletools.flashlight.helpers

const val BRIGHTNESS_LEVEL = "brightness_level"
const val MIN_BRIGHTNESS_LEVEL = 1
const val DEFAULT_BRIGHTNESS_LEVEL = -1

// Broadcast actions for toggling the flashlight from outside the app (e.g. a
// Zebra hardware trigger mapped via StageNow). These strings are intentionally
// stable across build types so device configuration does not need to change.
const val ACTION_TOGGLE_FLASHLIGHT = "com.simplemobiletools.flashlight.action.TOGGLE"
const val ACTION_FLASHLIGHT_ON = "com.simplemobiletools.flashlight.action.ON"
const val ACTION_FLASHLIGHT_OFF = "com.simplemobiletools.flashlight.action.OFF"

const val TORCH_NOTIFICATION_ID = 10001
const val TORCH_NOTIFICATION_CHANNEL = "flashlight_torch"
