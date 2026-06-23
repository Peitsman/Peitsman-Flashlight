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

## 2. Map the L2 trigger (StageNow / MX KeyMappingManager)

In **StageNow**, create a profile, add the **KeyMappingManager** setting and fill
it in exactly like this:

| Field | Value |
|---|---|
| (mode) | **Remap a key** |
| Choose a key to modify | **Button L2** |
| Key behavior | **Send intent** |
| Send Intent | **On key down** |
| Intent type | **Broadcast** |
| Action | `com.simplemobiletools.flashlight.action.TOGGLE` |
| Category | *(leave empty)* |
| Package | `com.simplemobiletools.flashlight` *(use `…flashlight.debug` for the debug APK)* |
| Data URI / MIME / Extras | *(leave empty)* |

Then deploy the profile (barcode / MDM / USB) and test the trigger.

Important:
- **Send Intent = On key down**, not "On both key down and up" — with the TOGGLE
  action, "both" fires twice per press (on then off), so the light only stays on
  while the button is held.
- **Leave Category empty.** The receiver has no intent-filter `<category>`, so any
  value here makes the broadcast fail to match. The **Package** field is what
  targets the app (an explicit/package-restricted broadcast is required for
  manifest receivers on Android 8+); no class/component field is needed.

> Want *hold-to-light* (momentary) instead of press-to-toggle? Use two mappings:
> **On key down → `…action.ON`** and **On key up → `…action.OFF`**.

> If your Zebra firmware/tooling can only map a key to *launch an application*
> (an Activity), not send a broadcast, tell me — I can add a tiny invisible
> "toggle" Activity as an alternative entry point that the key can launch.

## 3. Required device settings (set via StageNow on managed devices)

The button **toggles the torch even when the app is closed** on its own — the
broadcast cold-starts the app and switches the torch directly. To make the torch
**stay on reliably** while the app is closed, grant one permission:

- **"Appear on top" / Draw over other apps (`SYSTEM_ALERT_WINDOW`)** — grant it
  for this app via StageNow (AccessManager / AppManager, or the special-access
  grant). On Android 12+ this exempts the app from the background restriction that
  otherwise blocks the keep-alive foreground service from starting when the app is
  closed. Without it, the torch still toggles but Android may turn it off again
  shortly after, once the app's process is reclaimed.
- **Notifications (Android 13+):** grant `POST_NOTIFICATIONS` so the ongoing
  "Flashlight is on" foreground-service notification is visible. The torch still
  works without it, but the notification may be hidden.

> Why this is needed: Android stops a flashlight that an app turned on once the
> app's process is killed. Keeping a foreground service alive prevents that, but
> Android 12+ blocks starting such a service from the background unless the app is
> exempt — `SYSTEM_ALERT_WINDOW` is that exemption.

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
