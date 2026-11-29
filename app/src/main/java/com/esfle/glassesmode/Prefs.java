package com.esfle.glassesmode;

import android.content.Context;
import android.content.SharedPreferences;

/** User settings. Read live by the service, so changes apply without restarting anything. */
final class Prefs {
    static final String FILE = "settings";

    static final String TRIGGER = "trigger";                 // VolumeKeyLogic.MODE_*
    static final String DOUBLE_TAP_MS = "double_tap_ms";
    static final String ORIENTATION = "orientation";         // ORIENT_*
    static final String VIBRATE = "vibrate";
    static final String AUTO_ENABLE = "auto_enable";
    static final String POWER_EXIT = "power_exit";
    static final String TOUCH_MODE = "touch_mode";
    static final String TOUCH_INDICATOR = "touch_indicator";
    /** Saved "Show taps" value while we have it switched on, so it can always be put back. */
    static final String RESTORE_SHOW_TOUCHES = "restore_show_touches";

    static final int ORIENT_LANDSCAPE = 0;
    static final int ORIENT_PORTRAIT = 1;
    static final int ORIENT_AUTO = 2;

    static final int DOUBLE_TAP_MIN = 200;
    static final int DOUBLE_TAP_MAX = 600;

    private Prefs() {
    }

    static SharedPreferences get(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static int trigger(SharedPreferences p) {
        int v = p.getInt(TRIGGER, VolumeKeyLogic.MODE_DOUBLE_ANY);
        return v >= VolumeKeyLogic.MODE_OFF && v <= VolumeKeyLogic.MODE_CHORD ? v : VolumeKeyLogic.MODE_DOUBLE_ANY;
    }

    static long doubleTapMs(SharedPreferences p) {
        int v = p.getInt(DOUBLE_TAP_MS, 350);
        return Math.max(DOUBLE_TAP_MIN, Math.min(DOUBLE_TAP_MAX, v));
    }

    static int orientation(SharedPreferences p) {
        int v = p.getInt(ORIENTATION, ORIENT_LANDSCAPE);
        return v >= ORIENT_LANDSCAPE && v <= ORIENT_AUTO ? v : ORIENT_LANDSCAPE;
    }

    static boolean vibrate(SharedPreferences p) {
        return p.getBoolean(VIBRATE, true);
    }

    static boolean autoEnable(SharedPreferences p) {
        return p.getBoolean(AUTO_ENABLE, false);
    }

    static boolean powerExit(SharedPreferences p) {
        return p.getBoolean(POWER_EXIT, true);
    }

    /**
     * Touch mode: the phone's (black) screen works like a normal touchscreen while glasses mode is on.
     * Off by default so a phone in a pocket can't press things on the glasses.
     */
    static boolean touchMode(SharedPreferences p) {
        return p.getBoolean(TOUCH_MODE, false);
    }

    static boolean touchIndicator(SharedPreferences p) {
        return p.getBoolean(TOUCH_INDICATOR, true);
    }
}
