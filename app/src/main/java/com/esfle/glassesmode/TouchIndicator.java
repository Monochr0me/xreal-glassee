package com.esfle.glassesmode;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;

/**
 * Draws a circle under every finger by switching on Android's own "Show taps" while touch mode is on.
 * Android draws those circles itself, so they show up on the glasses too and cost nothing in touch latency.
 *
 * Writing that setting needs the WRITE_SECURE_SETTINGS permission, which an app can't ask for on screen.
 * It is granted once from a computer:
 *   adb shell pm grant com.esfle.glassesmode android.permission.WRITE_SECURE_SETTINGS
 *
 * The previous value is saved first and put back afterwards, also after a crash (restore() runs when the service
 * starts), so the setting never stays changed.
 */
final class TouchIndicator {
    static final String GRANT_COMMAND =
            "adb shell pm grant com.esfle.glassesmode android.permission.WRITE_SECURE_SETTINGS";
    private static final String SETTING = "show_touches";
    private static final String TAG = GlassesService.TAG;

    private TouchIndicator() {
    }

    static boolean isAvailable(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** True if "Show taps" is on right now, however it got switched on (this setting can be read freely). */
    static boolean isShowTapsOn(Context c) {
        try {
            return Settings.System.getInt(c.getContentResolver(), SETTING, 0) == 1;
        } catch (Throwable t) {
            return false;
        }
    }

    /** @return true if the circles are now on. */
    static boolean enable(Context c, SharedPreferences prefs) {
        if (!isAvailable(c)) {
            return false;
        }
        try {
            ContentResolver cr = c.getContentResolver();
            if (!prefs.contains(Prefs.RESTORE_SHOW_TOUCHES)) {
                prefs.edit().putInt(Prefs.RESTORE_SHOW_TOUCHES, Settings.System.getInt(cr, SETTING, 0)).commit();
            }
            return Settings.System.putInt(cr, SETTING, 1);
        } catch (Throwable t) {
            Log.w(TAG, "Could not switch on touch circles", t);
            return false;
        }
    }

    /** Puts "Show taps" back the way it was. Does nothing if we never changed it. */
    static void restore(Context c, SharedPreferences prefs) {
        if (!prefs.contains(Prefs.RESTORE_SHOW_TOUCHES) || !isAvailable(c)) {
            return;
        }
        try {
            Settings.System.putInt(c.getContentResolver(), SETTING, prefs.getInt(Prefs.RESTORE_SHOW_TOUCHES, 0));
            prefs.edit().remove(Prefs.RESTORE_SHOW_TOUCHES).commit();
        } catch (Throwable t) {
            Log.w(TAG, "Could not restore touch circles setting", t);
        }
    }
}
