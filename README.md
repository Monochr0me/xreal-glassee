# Xreal Glasses

An Android app for USB-C display glasses (XREAL One and similar) that mirror your phone.
Double-tap a volume button (or use the Quick Settings tile, or let it start automatically) and:

- the **phone's own screen goes black** and **ignores touches**, while the **glasses keep showing the picture**
- the picture is **locked to landscape** (or portrait, your choice), so it stops flipping when you move the phone
- optionally, the phone's black screen keeps working as a normal **touchscreen**, with circles under your fingers on the glasses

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
| Touch mode | off by default; the phone's screen works as normal while black. Circles under your fingers need a one-time setup (below) |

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

### Touch mode

Turn on *Use the phone's screen as a touchscreen* in Settings. While Xreal Glasses mode is on, the black phone
screen then behaves like a normal touchscreen: taps, scrolling, pinch, long-press, edge swipes and the
notification shade all work, and touches are not blocked or changed in any way. Because the phone screen is black,
you aim by looking at the glasses. Keep the phone out of your pocket in this mode.

**Circles under your fingers** (optional, recommended) use Android's own "Show taps", so they also appear on the glasses.
Two ways to get them:

1. **Easiest:** turn on *Show taps* yourself in Developer options. The circles then appear whenever you touch the
   screen, also outside glasses mode.
2. **Automatic:** give the app a one-time permission from a computer, and it switches *Show taps* on only while
   the mode is on and puts it back afterwards (also after a crash, the next time the service starts):

   ```sh
   adb shell pm grant com.esfle.glassesmode android.permission.WRITE_SECURE_SETTINGS
   ```

   Some phones refuse this until a Developer options switch is turned on (on ColorOS: "Disable permission monitoring";
   on Xiaomi: "USB debugging (Security settings)").

Without either, touch mode still works, just without circles. Settings → Touch → "Touch circles setup" explains
both and shows whether it is ready.

## How it works

Everything runs inside an accessibility service, so no special permissions are needed beyond turning it on.

- **Black phone screen:** the app attaches a black layer to the phone's display and marks it "skip screenshot".
  Android only draws such layers on the built-in screen and leaves them out of mirrored copies,
  so the glasses still show the normal picture.
- **No touches:** while the mode is on, the service takes over touchscreen input
  (`AccessibilityServiceInfo.setMotionEventSources(SOURCE_TOUCHSCREEN)`), so taps, edge swipes and the
  notification shade do nothing. A transparent full-screen overlay catches anything that slips through.
  In touch mode neither is used, so touches reach apps untouched.
- **Orientation lock:** that same overlay window asks for the chosen orientation, which wins even over
  portrait-only apps. It also keeps the screen awake.
- **Volume buttons:** handled with the accessibility key filter, only while glasses are connected
  (an external display is present). The trigger logic is plain Java (`VolumeKeyLogic`) with unit tests.
- **Touch circles:** `TouchIndicator` toggles Android's "Show taps" setting (needs the one-time permission above).

Nothing in system settings is changed, so there is nothing to restore if the app is killed.

## Compatibility

- Requires Android 14 or newer.
- Tested on an OPPO X9 Ultra (Android 17, ColorOS) with XREAL One Pro glasses.
- Should work with any glasses or USB-C display that shows up as a mirrored external display.
  Reports from other phones are welcome. Some manufacturer builds may ignore the "skip screenshot" flag,
  in which case the glasses would go black too; double-tap again to undo.

## Build

Needs JDK 17+ and the Android SDK (platform 36).

```sh
./gradlew assembleDebug     # APK in app/build/outputs/apk/debug/
./gradlew test              # unit tests for the volume-button trigger logic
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
