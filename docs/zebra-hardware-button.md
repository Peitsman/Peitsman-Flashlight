# Toggling the flashlight from a Zebra hardware button

The app can turn the torch on/off from outside its UI — even when the app is in
the background or closed — so a Zebra hardware trigger (e.g. the **L2 trigger**)
can act as a flashlight button. PTT and other keys stay untouched; you only remap
the one key you choose.

## How it works

A hardware key is mapped (via StageNow/MX) to send a broadcast to the app. A
`BroadcastReceiver` forwards it to a foreground service that owns the torch, so
the light stays on while the app is not in the foreground.

## Broadcast contract (the app's stable API)

| | |
|---|---|
| Receiver class | `com.simplemobiletools.flashlight.receivers.FlashlightToggleReceiver` |
| Package (release) | `com.simplemobiletools.flashlight` |
| Package (debug) | `com.simplemobiletools.flashlight.debug` |
| Toggle action | `com.simplemobiletools.flashlight.action.TOGGLE` |
| Force on | `com.simplemobiletools.flashlight.action.ON` |
| Force off | `com.simplemobiletools.flashlight.action.OFF` |

The broadcast **must be explicit** (target the package/component). Android 8+ does
not deliver action-only (implicit) broadcasts to manifest receivers.

For a single button, use `…action.TOGGLE`. Use `ON`/`OFF` only if you want two
separate keys, or a press/release pairing.

## 1. Verify the app side with adb (do this first)

Install the APK, then from a connected PC:

```bash
# release build
adb shell am broadcast \
  -a com.simplemobiletools.flashlight.action.TOGGLE \
  -n com.simplemobiletools.flashlight/com.simplemobiletools.flashlight.receivers.FlashlightToggleReceiver

# debug build (note the .debug package)
adb shell am broadcast \
  -a com.simplemobiletools.flashlight.action.TOGGLE \
  -n com.simplemobiletools.flashlight.debug/com.simplemobiletools.flashlight.receivers.FlashlightToggleReceiver
```

Each call should toggle the torch. Once this works, the only remaining task is
mapping the L2 trigger to the same broadcast.

## 2. Map the L2 trigger (StageNow / MX)

1. In **StageNow**, create a profile and add the **KeyMappingManager** setting.
2. Identify the **L2 trigger's key code**. The easiest way is Zebra's
   **Key Programmer** app on the device, which lists the physical keys by name;
   note the key/scan code it shows for the L2 trigger.
3. Map that key to **launch / send the broadcast** above:
   - Action: `com.simplemobiletools.flashlight.action.TOGGLE`
   - Package: `com.simplemobiletools.flashlight` (release)
   - Class: `com.simplemobiletools.flashlight.receivers.FlashlightToggleReceiver`
   - Intent type: **Broadcast**
4. Deploy the profile (barcode / MDM / USB) and test the trigger.

> Some Zebra firmware exposes key→Intent mapping only through the **Key Programmer**
> UI rather than KeyMappingManager, and a few builds can only map a key to *launch
> an application* (an Activity), not send a broadcast. If your tooling can't send a
> broadcast, tell me — I can add a tiny invisible "toggle" Activity as an
> alternative entry point that the key can launch.

## 3. Required device exemptions (set via StageNow on managed devices)

- **Battery optimizations:** exempt the app (MX **PowerManager** / "ignore battery
  optimizations"). On Android 12+ this lets the receiver start the foreground
  service from the background reliably.
- **Notifications (Android 13+):** grant `POST_NOTIFICATIONS` so the ongoing
  "Flashlight is on" foreground-service notification is visible. The torch still
  works without it, but the notification may be hidden.

## Notes & limitations

- The torch stays on via a low-priority ongoing notification (with a **Turn off**
  action). It turns off on the next toggle, when you tap Turn off, or if another
  app/system takes the camera.
- The in-app on/off button and the hardware button control the same physical
  torch but track state independently. Use the hardware button mainly while the
  app is not in the foreground; avoid pressing it while the app is open and using
  the brightness slider (which holds the camera), as that can briefly conflict.
- Tested logic, but the Zebra key-mapping step must be verified on the target
  device/firmware — Zebra key codes and mapping options vary by model.
