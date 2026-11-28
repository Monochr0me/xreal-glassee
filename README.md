# Xreal Glasses

An Android app for USB-C display glasses (XREAL One and similar) that mirror your phone.
Double-tap a volume button (or use the Quick Settings tile, or let it start automatically) and:

- the **phone's own screen goes black** and **ignores touches**, while the **glasses keep showing the picture**
- the picture is **locked to landscape** (or portrait, your choice), so it stops flipping when you move the phone
- optionally, the phone becomes a **touchpad** for the glasses

Do it again, or unplug the glasses, to go back to normal. No root, no Shizuku, no PC needed after install.

## Install

1. Download `XrealGlasses-*.apk` from the [latest release](../../releases/latest) and install it.
2. Open **Xreal Glasses** and tap **Open accessibility settings**, then turn on **Xreal Glasses**.
   - If the switch is greyed out ("restricted setting"), go to *Settings → Apps → Xreal Glasses*, open the **⋮** menu,
     tap **Allow restricted settings**, then try again. Android does this for any app installed outside the Play Store.
3. On ColorOS / MIUI / similar, allow the app to run in the background (auto-launch, no battery restrictions)
   so the system doesn't turn the service off.

## Use

With the glasses plugged in, turn Xreal Glasses mode on and off any of these ways (one buzz = on, two buzzes = off):

- **Volume buttons** (default: double-tap either one). Choose another trigger in **Settings**.
- **Quick Settings tile** "Xreal Glasses" (swipe down, tap the pencil icon, drag it in). It is greyed out while no glasses are connected.
- **Automatically** when the glasses connect (Settings → Automatic).

Without glasses plugged in, the volume buttons are left completely alone.

### Settings

| Setting | Options |
| --- | --- |
| Trigger | double-tap either button (default) / volume up only / volume down only / hold both buttons together / none |
| Double-tap window | 200-600 ms |
| Turn on when glasses connect | off by default |
| Power button turns it off | on by default |
| Orientation | landscape (default) / portrait / auto |
| Vibrate | on by default |
| Touchpad | off by default; cursor speed, "follow the phone's upright direction", reverse scroll |

**About the volume-button delay:** with a double-tap trigger, single presses wait a moment to rule out a second tap.
Pick *volume up only* or *volume down only* and the other button stays completely native (no delay). *Hold both*
adds only ~150 ms to a single press. Holding a button still repeats the volume as usual.

### Getting out

If you ever can't see or touch the phone, any of these ends Xreal Glasses mode:

- the trigger you chose, or the tile
- **hold both volume buttons for 1.5 seconds** (works with every trigger setting, even "none")
- the **power button** (screen off), unless you turned that off
- unplugging the glasses (a 5-second watchdog also catches a missed unplug)

If the app hits an uncaught crash, it takes the black layer down on the way out.

### Touchpad

Turn on *Use the phone as a touchpad* in Settings. While Xreal Glasses mode is on the black phone screen becomes a
trackpad, and a cursor appears on the glasses (not on the phone):

| Gesture | Action |
| --- | --- |
| One finger, drag | Move the cursor |
| Tap | Click |
| Touch and hold | Long-press |
| Tap, then touch again quickly and drag | Press-and-drag (sliders, seek bars, selecting text) |
| Two fingers, drag | Scroll |
| Two-finger tap / three-finger tap / four-finger tap | Back / Home / Recents |

This uses the accessibility gesture permission, so Android's prompt will list "perform gestures".
It is only used for the touchpad. The app still can't read your screen, and still has no internet access.

## How it works

Everything runs inside an accessibility service, so no special permissions are needed beyond turning it on.

- **Black phone screen:** the app attaches a black layer to the phone's display and marks it "skip screenshot".
  Android only draws such layers on the built-in screen and leaves them out of mirrored copies,
  so the glasses still show the normal picture.
- **No touches:** while the mode is on, the service takes over touchscreen input
  (`AccessibilityServiceInfo.setMotionEventSources(SOURCE_TOUCHSCREEN)`), so taps, edge swipes and the
  notification shade do nothing. A transparent full-screen overlay catches anything that slips through
  (with the touchpad on it lets touches through instead, so injected taps reach the app below).
- **Orientation lock:** that same overlay window asks for the chosen orientation, which wins even over
  portrait-only apps. It also keeps the screen awake. With the touchpad on, it draws the cursor.
- **Volume buttons:** handled with the accessibility key filter, only while glasses are connected
  (an external display is present). The trigger logic is plain Java (`VolumeKeyLogic`) with unit tests.
- **Touchpad:** `TouchpadRecognizer` (plain Java, unit-tested) turns touches into gestures; `Touchpad` moves the
  cursor and injects taps, swipes and drags with `AccessibilityService.dispatchGesture`.

Nothing in system settings is changed, so there is nothing to restore if the app is killed.

## Compatibility

- Requires Android 14 or newer.
- Tested on an OPPO Find N6 (Android 16, ColorOS) with XREAL One glasses.
- Should work with any glasses or USB-C display that shows up as a mirrored external display.
  Reports from other phones are welcome. Some manufacturer builds may ignore the "skip screenshot" flag,
  in which case the glasses would go black too; double-tap again to undo.

## Build

Needs JDK 17+ and the Android SDK (platform 36).

```sh
./gradlew assembleDebug     # APK in app/build/outputs/apk/debug/
./gradlew test              # unit tests for the trigger and touchpad logic
```

For a **release** build, create `keystore.properties` in the project root (it is git-ignored):

```properties
storeFile=/path/to/my.jks
storePassword=...
keyAlias=...
keyPassword=...
```

then run `./gradlew assembleRelease`. Without that file the release APK is left unsigned. Release builds are not
debuggable and contain no adb test hook. Publishing the APK's SHA-256 (`sha256sum app-release.apk`) with each
release lets people check it matches the source.

**Debug builds only:** Xreal Glasses mode can be toggled over adb (needs the `DUMP` permission, which only the adb shell
has), also without glasses:

```sh
adb shell am broadcast -a com.esfle.glassesmode.TOGGLE
```

## License

MIT
