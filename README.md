# Xreal Glasses

An Android app for USB-C display glasses (XREAL and similar) that show a mirror of your phone. When you turn it on:

- the **phone's own screen goes black**, while the **glasses keep showing the normal picture**
- the **orientation is locked** (landscape by default), so the picture stops flipping when you move the phone
- the phone's **touchscreen is ignored**, so nothing gets pressed by accident, **or** (optional *touch mode*) it keeps
  working as a normal touchscreen that you use while looking at the glasses

You turn it on with a volume-button gesture, a Quick Settings tile, or automatically when the glasses connect.
It saves battery and heat on the phone, and stops the phone from fighting the glasses over screen rotation.

No root and no Shizuku. A computer is only needed for one optional extra (touch circles, see [Touch mode](#touch-mode)).

## Requirements

- Android 14 or newer
- Glasses or a USB-C display that Android shows as a **mirrored external display** (XREAL glasses in mirror mode do)
- The accessibility service switched on (see [Install](#install))

## Install

1. Get the APK: either from the Releases page, or build it yourself (see [Building](#building), including a way to
   build online without installing anything) and copy `app-debug.apk` to the phone.
2. Install it, open **Xreal Glasses**, and tap **Turn on in accessibility settings**. Find **Xreal Glasses** in the list
   and switch it on.
   - If the switch is greyed out ("restricted setting"): *Settings → Apps → Xreal Glasses → ⋮ menu → Allow restricted
     settings*, then try again. Android does this for any app installed outside the Play Store.
3. On ColorOS, MIUI and similar, let the app run in the background (allow auto-launch, set battery usage to
   unrestricted). Otherwise the system may switch the accessibility service off after a while.
4. Optional: add the Quick Settings tile from the app's home screen (**Add Quick Settings tile**).

The home screen shows live status: whether the service is on, whether glasses are connected, and whether the mode is
on, with one big button to turn it on or off.

## Using it

Plug in the glasses, then turn the mode on or off in any of these ways. One short buzz means on, two mean off.

| Way | Notes |
| --- | --- |
| **Volume buttons** | Default: double-tap either one. Other triggers are in Settings. |
| **Quick Settings tile** "Xreal Glasses" | Greyed out while no glasses are connected, but can always turn the mode off. Long-press it for Settings. |
| **Home screen button** | "Turn on" / "Turn off" in the app. |
| **Automatically** | Settings → Automatic → *Turn on when glasses connect*. |

Without glasses connected, the volume buttons are left completely alone.

Automatic start happens when the glasses are plugged in while the service is running. It does not trigger for glasses
that were already connected when the service started, and it does not turn the mode back on if you turned it off
yourself while the glasses stay connected.

### Volume-button triggers

| Trigger | What it does | Delay on normal volume presses |
| --- | --- | --- |
| Double-tap either button (default) | Two quick taps on volume up or down | Both buttons wait for a possible second tap (350 ms by default) |
| Double-tap volume up | Two quick taps on volume up | Volume down is untouched: instant |
| Double-tap volume down | Two quick taps on volume down | Volume up is untouched: instant |
| Hold both buttons | Hold up and down together for about 0.7 s | About 0.15 s on a single press, so no double-tap wait |
| None | Volume buttons never trigger it | None (use the tile or automatic mode) |

Holding a button still repeats the volume change as normal in all modes.

## Settings

Open **Settings** from the home screen (or long-press the tile, or use the gear in the accessibility settings page).
Everything saves immediately and applies live, even while the mode is on. **Reset to defaults** is at the bottom.

| Setting | Options | Default |
| --- | --- | --- |
| Turn on and off | the trigger table above | double-tap either button |
| Double-tap speed | 200–600 ms (only for double-tap triggers) | 350 ms |
| Turn on when glasses connect | on / off | off |
| Power button turns it off | on / off | on |
| Orientation | Landscape / Portrait / Auto (don't lock) | Landscape |
| Vibrate when turning on or off | on / off | on |
| Use the phone's screen as a touchscreen | on / off | off |
| Show touches on the glasses | on / off (needs touch mode) | on |

## Touch mode

By default the black phone screen ignores all touches. Turn on **Use the phone's screen as a touchscreen** and,
while the mode is on, touches are no longer blocked or changed: taps, scrolling, pinch, long-press, edge swipes,
the gesture bar and the notification shade all behave as on a normal phone. You aim by looking at the glasses.

Because the phone is no longer protected from stray touches, keep it out of your pocket in this mode. It is off by
default for that reason.

### Circles under your fingers

Since the phone screen is black, it helps to see where your fingers are. The app uses Android's own **Show taps**
feature for this, which Android draws itself, so the circles should also appear on the glasses. Two ways to get them:

1. **Easiest, no computer:** turn on **Show taps** yourself in *Developer options* (if Developer options is hidden:
   *About phone → tap Build number 7 times*). The circles then appear whenever you touch the screen, also outside
   glasses mode, until you switch it off again.
2. **Automatic:** give the app a one-time permission from a computer (USB debugging on):

   ```sh
   adb shell pm grant com.esfle.glassesmode android.permission.WRITE_SECURE_SETTINGS
   ```

   The app then switches **Show taps** on only while the mode is on and puts your previous value back afterwards. If the
   app is stopped before it can, it puts the value back the next time the service starts.

   Some phones refuse this command until a switch in Developer options is turned on. On ColorOS, look for
   **Disable permission monitoring**; on Xiaomi, **USB debugging (Security settings)**.

Without either option, touch mode still works, just without circles.
*Settings → Touch → Touch circles setup* shows these steps and whether circles are ready.

## If you get stuck

If you ever can't see or use the phone, any of these ends the mode:

- the trigger you chose, or the tile
- **hold both volume buttons for 1.5 seconds**: works with every trigger setting, even "None"
- press the **power button** (screen off), unless you turned that off in Settings
- unplug the glasses (the app re-checks every 5 seconds, so a missed unplug is caught within about 10 seconds)

If the app crashes with an uncaught error, it removes the black layer on the way out. Android should also remove it
if the app is force-stopped; if the screen ever stays black anyway, restart the phone.

## Privacy and permissions

The app has **no internet permission**, so it cannot send anything off your phone.

| Permission / capability | Why |
| --- | --- |
| Accessibility service (`BIND_ACCESSIBILITY_SERVICE`) | The only way for an app to watch the volume buttons, block touches and draw over the screen without root |
| Key filtering | Sees the **volume buttons only**, and only acts while glasses are connected |
| Reading window content: **off** | The app cannot read what is on your screen |
| Perform gestures: **off** | The app does not tap or swipe for you |
| `VIBRATE` | The on/off buzz |
| `WRITE_SECURE_SETTINGS` (optional, never prompted) | Only if you grant it yourself over adb, to switch **Show taps** on and off. Without it the app does nothing with it |

The app also uses a library ([HiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)) to call two
hidden Android APIs: the flag that keeps the black layer off mirrored displays, and the check for "external display".
Debug builds contain an extra adb test hook (see [Building](#building)); release builds do not.

## Troubleshooting

| Problem | Try |
| --- | --- |
| Accessibility switch is greyed out | *Settings → Apps → Xreal Glasses → ⋮ → Allow restricted settings* |
| Service switches itself off after a while | Allow auto-launch and unrestricted background battery use for the app |
| Volume gesture does nothing | Check the home screen says *Glasses: Connected*, and that the service is on. The buttons are ignored while no glasses are connected |
| Glasses go black too | Your phone's mirroring ignores the "skip screenshot" flag. Turn the mode off again (the same trigger) |
| Single volume presses feel slow | The double-tap triggers delay them. Use *volume up only*, *volume down only* or *hold both* |
| Picture still rotates | Orientation set to *Auto*, or an app forces its own rotation. Use *Landscape* or *Portrait* |
| No circles in touch mode | Turn on *Show taps* in Developer options, or grant the permission (see above). Check Settings → Touch |
| `pm grant` is refused | Turn on **Disable permission monitoring** (ColorOS) or the equivalent in Developer options, then retry |
| Tile says "Tap to set up" | The accessibility service isn't on yet. Tapping the tile opens the app |
| Screen stays black after the app was killed | Restart the phone |

## Compatibility and testing

- The original version (0.4) was tested on an **OPPO Find N6** by its author, and on an **OPPO Find X9 Ultra
  (ColorOS 17)** with **XREAL One Pro** glasses.
- This version keeps that core: the black layer, touch blocking, orientation lock and glasses detection are largely
  the original code. Everything added on top of it (settings, Quick Settings tile, automatic start, extra volume
  triggers, safety exits, touch mode and touch circles, the new screens) **has not been confirmed on a phone yet**.
  Reports are welcome.
- Should work with any glasses or USB-C display that shows up as a mirrored external display. Reports from other phones
  are welcome. Some manufacturer builds may ignore the "skip screenshot" flag, in which case the glasses go black too.
- The volume-button logic has automated unit tests. Everything that talks to Android (black layer, overlay, touch mode,
  tile, screens) is checked only by running it on a phone.

## How it works

Everything runs inside one accessibility service.

- **Black phone screen:** a black layer is attached to the phone's display and marked "skip screenshot". Android draws
  such layers only on the built-in screen and leaves them out of mirrored copies, so the glasses still show the picture.
- **Blocking touches:** the service takes over touchscreen input (`setMotionEventSources(SOURCE_TOUCHSCREEN)`) before
  apps and system gestures see it, and a transparent full-screen overlay catches anything that slips through. In touch
  mode neither is used, so touches reach apps untouched.
- **Orientation lock:** that same overlay window requests the chosen orientation, which wins even over portrait-only
  apps. It also keeps the screen awake.
- **Volume buttons:** handled with the accessibility key filter, only while glasses are connected (an external display
  is present). The decision logic (`VolumeKeyLogic`) is plain Java with unit tests. It also provides the emergency exit:
  holding both buttons for 1.5 s ends the mode whatever the trigger setting is.
- **Safety nets:** power button (screen-off broadcast), a watchdog that re-checks for the glasses every 5 s, and a crash
  handler that removes the black layer.
- **Touch circles:** `TouchIndicator` switches Android's `show_touches` setting on and off, remembering the previous value.

Nothing else in system settings is changed.

### Project layout

| File | Role |
| --- | --- |
| `GlassesService.java` | The accessibility service: black layer, overlay, touch blocking, glasses detection, safety nets |
| `VolumeKeyLogic.java`, `Scheduler.java` | Volume-button triggers (pure Java, unit-tested) |
| `GlassesTileService.java` | Quick Settings tile |
| `MainActivity.java`, `SettingsActivity.java`, `Ui.java` | The two screens and their small UI toolkit |
| `Prefs.java` | Settings storage and defaults |
| `TouchIndicator.java` | "Show taps" handling for touch circles |
| `src/debug/.../DebugHooks.java`, `src/release/.../DebugHooks.java` | adb test hook (debug only) and its empty release twin |
| `art/app-icon-source.jpg` | Source image of the app icon |

## Building

Needs JDK 17+ and the Android SDK (platform 36). Easiest is to open the folder in Android Studio.

```sh
./gradlew assembleDebug     # APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew test              # unit tests for the volume-button logic
```

**Build online, no setup:** push the project to a GitHub repository (including the hidden `.github` folder). The
*Build APK* workflow runs the tests and builds the APK automatically (or press *Run workflow* on the Actions tab).
Download **XrealGlasses-debug-apk** from the finished run's *Artifacts*; it contains `app-debug.apk` and its SHA-256.

**Release build:** create `keystore.properties` in the project root (it is git-ignored):

```properties
storeFile=/path/to/my.jks
storePassword=...
keyAlias=...
keyPassword=...
```

then run `./gradlew assembleRelease`. Without that file the release APK is left unsigned. Release builds are not
debuggable and contain no adb test hook. Publish the APK's SHA-256 (`sha256sum app-release.apk`) with each release so
people can check it matches the source. A release-signed APK can't be installed over a debug-signed one, so uninstall
the old one first.

**Debug builds only:** the mode can be toggled over adb (it needs the `DUMP` permission, which only the adb shell has),
also without glasses:

```sh
adb shell am broadcast -a com.esfle.glassesmode.TOGGLE
```

## Credits and license

Based on [glasses-mode](https://github.com/yumlevi/glasses-mode) by yumlevi. This version adds the settings screen,
Quick Settings tile, automatic start, extra volume triggers, safety exits, touch mode, a redesigned interface and the
new name and icon.

MIT license, see [LICENSE](LICENSE).
