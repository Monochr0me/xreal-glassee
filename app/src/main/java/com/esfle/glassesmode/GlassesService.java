package com.esfle.glassesmode;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.view.Surface;
import android.view.SurfaceControl;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import org.lsposed.hiddenapibypass.HiddenApiBypass;

/**
 * Glasses mode: while AR glasses are connected,
 * 1. the phone's orientation is locked (landscape by default), and
 * 2. the phone's own screen is covered by a black layer that is flagged "built-in screen only",
 *    so the glasses (an external display) keep showing the normal picture, and
 * 3. the phone's touchscreen is ignored so nothing gets pressed by accident, or, if touch mode is on,
 *    left alone so it works like normal (with circles under your fingers on the glasses).
 *
 * It can be turned on and off by a volume-button gesture, the Quick Settings tile, or automatically when the
 * glasses connect. Nothing in system settings is changed.
 *
 * Ways out if something goes wrong: the same trigger, the tile, holding both volume buttons for 1.5 s,
 * the power button (screen off), unplugging the glasses, and a watchdog that notices a missed unplug.
 */
public class GlassesService extends AccessibilityService implements DisplayManager.DisplayListener {
    static final String TAG = "XrealGlasses";
    private static final long DISCONNECT_GRACE_MS = 2000;
    private static final long WATCHDOG_MS = 5000;
    private static final int DISPLAY_TYPE_EXTERNAL = 2; // Display.TYPE_EXTERNAL (hidden)

    static volatile GlassesService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private DisplayManager displayManager;
    private AudioManager audio;
    private Vibrator vibrator;
    private WindowManager windowManager;
    private SharedPreferences prefs;
    private VolumeKeyLogic keys;

    private boolean glassesConnected;
    private boolean active;
    private boolean forced;          // turned on from adb without glasses: don't auto-exit
    private boolean touchMode;       // touch mode as applied right now
    private int appliedOrientation;  // orientation setting as applied to the current overlay
    private int watchdogMisses;
    private View overlay;
    private SurfaceControl blackout;
    private Surface blackoutSurface;

    private Thread.UncaughtExceptionHandler previousCrashHandler;
    private Thread.UncaughtExceptionHandler crashHandler;

    // ---- lifecycle ----

    @Override
    protected void onServiceConnected() {
        instance = this;
        try {
            HiddenApiBypass.addHiddenApiExemptions("Landroid/view/SurfaceControl", "Landroid/view/Display;");
        } catch (Throwable t) {
            Log.w(TAG, "Hidden API exemption failed", t);
        }
        displayManager = getSystemService(DisplayManager.class);
        audio = getSystemService(AudioManager.class);
        vibrator = getSystemService(VibratorManager.class).getDefaultVibrator();
        windowManager = getSystemService(WindowManager.class);
        prefs = Prefs.get(this);
        keys = new VolumeKeyLogic(scheduler, keyHost);
        TouchIndicator.restore(this, prefs); // in case the last run ended before it could

        displayManager.registerDisplayListener(this, handler);
        prefs.registerOnSharedPreferenceChangeListener(prefsListener);
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED);
        DebugHooks.register(this, handler);
        installCrashHandler();
        refreshGlasses();
        GlassesTileService.requestRefresh(this);
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (active) {
            deactivate(false);
        }
        if (keys != null) {
            keys.reset();
        }
        try {
            unregisterReceiver(screenOff);
        } catch (Exception ignored) {
        }
        DebugHooks.unregister(this);
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefsListener);
        }
        if (displayManager != null) {
            displayManager.unregisterDisplayListener(this);
        }
        if (crashHandler != null && Thread.getDefaultUncaughtExceptionHandler() == crashHandler) {
            Thread.setDefaultUncaughtExceptionHandler(previousCrashHandler);
        }
        crashHandler = null;
        instance = null;
        GlassesTileService.requestRefresh(this);
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    boolean isGlassesConnected() {
        return glassesConnected;
    }

    boolean isActive() {
        return active;
    }

    /** Quick Settings tile. Returns null on success, or a short message for the person. */
    String toggleFromUi() {
        if (active) {
            deactivate(true);
            return null;
        }
        if (!glassesConnected) {
            return "Connect your glasses first";
        }
        activate();
        return active ? null : "Couldn't turn on";
    }

    /** adb testing (debug builds only): works without glasses and then doesn't auto-exit. */
    void toggleForDebug() {
        if (active) {
            deactivate(true);
        } else {
            forced = !glassesConnected;
            activate();
        }
    }

    // ---- exits that don't depend on the normal trigger ----

    /** Power button: the screen turning off ends glasses mode, so a stuck black screen is one press away. */
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (active && Prefs.powerExit(prefs)) {
                deactivate(false);
            }
        }
    };

    /** If this process dies from an uncaught exception, take the black layer down on the way out. */
    private void installCrashHandler() {
        if (crashHandler != null) {
            return;
        }
        previousCrashHandler = Thread.getDefaultUncaughtExceptionHandler();
        crashHandler = (thread, error) -> {
            try {
                hideBlackout();
            } catch (Throwable ignored) {
            }
            if (previousCrashHandler != null) {
                previousCrashHandler.uncaughtException(thread, error);
            }
        };
        Thread.setDefaultUncaughtExceptionHandler(crashHandler);
    }

    /** While on, re-checks that the glasses are still there, in case an unplug event was missed. */
    private final Runnable watchdog = new Runnable() {
        @Override
        public void run() {
            if (!active) {
                return;
            }
            refreshGlasses();
            if (!glassesConnected && !forced) {
                watchdogMisses++;
                if (watchdogMisses >= 2) {
                    deactivate(true);
                    return;
                }
            } else {
                watchdogMisses = 0;
            }
            handler.postDelayed(this, WATCHDOG_MS);
        }
    };

    // ---- volume key trigger (see VolumeKeyLogic) ----

    private final Scheduler scheduler = new Scheduler() {
        @Override
        public void post(Runnable r, long delayMs) {
            handler.postDelayed(r, delayMs);
        }

        @Override
        public void cancel(Runnable r) {
            handler.removeCallbacks(r);
        }
    };

    private final VolumeKeyLogic.Host keyHost = new VolumeKeyLogic.Host() {
        @Override
        public int mode() {
            return Prefs.trigger(prefs);
        }

        @Override
        public long doubleTapMs() {
            return Prefs.doubleTapMs(prefs);
        }

        @Override
        public boolean engaged() {
            return glassesConnected || active;
        }

        @Override
        public boolean active() {
            return active;
        }

        @Override
        public void toggle() {
            if (active) {
                deactivate(true);
            } else if (glassesConnected) {
                activate();
            }
        }

        @Override
        public void exitMode() {
            if (active) {
                deactivate(true);
            }
        }

        @Override
        public void stepVolume(int keyCode) {
            GlassesService.this.stepVolume(keyCode);
        }
    };

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int action = event.getAction();
        if (keys == null || (action != KeyEvent.ACTION_DOWN && action != KeyEvent.ACTION_UP)) {
            return false;
        }
        return keys.onKey(event.getKeyCode(), action == KeyEvent.ACTION_DOWN, event.getRepeatCount());
    }

    private void stepVolume(int keyCode) {
        audio.adjustSuggestedStreamVolume(
                keyCode == VolumeKeyLogic.KEY_UP ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI);
    }

    // ---- settings ----

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (sp, key) -> handler.post(this::applyLiveSettings);

    /** Applies settings that matter while glasses mode is already on. */
    private void applyLiveSettings() {
        GlassesTileService.requestRefresh(this);
        if (!active) {
            return;
        }
        try {
            boolean wantTouch = Prefs.touchMode(prefs);
            int wantOrientation = Prefs.orientation(prefs);
            if (wantTouch != touchMode || wantOrientation != appliedOrientation) {
                touchMode = wantTouch;
                showOrientationOverlay(resolveOrientation());
                setTouchBlocked(!touchMode);
            }
            updateTouchIndicator();
        } catch (Throwable t) {
            Log.w(TAG, "Applying settings failed", t);
        }
    }

    /** Circles under the fingers: on while touch mode and the setting are on, otherwise the old value is restored. */
    private void updateTouchIndicator() {
        if (active && touchMode && Prefs.touchIndicator(prefs)) {
            TouchIndicator.enable(this, prefs);
        } else {
            TouchIndicator.restore(this, prefs);
        }
    }

    // ---- glasses mode ----

    private void activate() {
        if (active) {
            return;
        }
        try {
            touchMode = Prefs.touchMode(prefs);
            showOrientationOverlay(resolveOrientation());
            showBlackout();
            setTouchBlocked(!touchMode);
            active = true;
            watchdogMisses = 0;
            handler.removeCallbacks(watchdog);
            handler.postDelayed(watchdog, WATCHDOG_MS);
            updateTouchIndicator();
            toast("Xreal Glasses on");
            buzz(1);
            GlassesTileService.requestRefresh(this);
        } catch (Throwable t) {
            Log.e(TAG, "activate failed", t);
            deactivate(false);
            toast("Xreal Glasses error: " + t.getMessage());
        }
    }

    private void deactivate(boolean feedback) {
        boolean wasActive = active;
        active = false;
        forced = false;
        handler.removeCallbacks(watchdog);
        TouchIndicator.restore(this, prefs);
        setTouchBlocked(false);
        hideBlackout();
        removeOverlay();
        if (feedback && wasActive) {
            toast("Xreal Glasses off");
            buzz(2);
        }
        GlassesTileService.requestRefresh(this);
    }

    /** Keeps whichever way the phone is already turned (normal or reverse), unless the setting says auto. */
    private int resolveOrientation() {
        int rotation = mainDisplay().getRotation();
        appliedOrientation = Prefs.orientation(prefs);
        switch (appliedOrientation) {
            case Prefs.ORIENT_PORTRAIT:
                return rotation == Surface.ROTATION_180
                        ? ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
                        : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
            case Prefs.ORIENT_AUTO:
                return ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
            default:
                return rotation == Surface.ROTATION_270
                        ? ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        }
    }

    /**
     * Black layer over the phone's main screen. The "skip screenshot" flag makes SurfaceFlinger draw it
     * on built-in screens only, so it is left out of the copy sent to the glasses.
     */
    private void showBlackout() throws Exception {
        if (blackout != null) {
            return;
        }
        final int size = 16;
        SurfaceControl sc = new SurfaceControl.Builder()
                .setName("XrealGlasses blackout")
                .setBufferSize(size, size)
                .setFormat(PixelFormat.OPAQUE)
                .setOpaque(true)
                .build();
        Surface surface = new Surface(sc);
        Canvas canvas = surface.lockCanvas(null);
        canvas.drawColor(Color.BLACK);
        surface.unlockCanvasAndPost(canvas);

        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        // Far bigger than any screen, centred on the origin, so every rotation is covered.
        t.setPosition(sc, -8000, -8000);
        t.setScale(sc, 16000f / size, 16000f / size);
        t.setLayer(sc, Integer.MAX_VALUE);
        t.setVisibility(sc, true);
        SurfaceControl.Transaction.class.getMethod("setSkipScreenshot", SurfaceControl.class, boolean.class)
                .invoke(t, sc, true);
        t.apply();

        attachAccessibilityOverlayToDisplay(Display.DEFAULT_DISPLAY, sc);
        blackout = sc;
        blackoutSurface = surface;
    }

    private void hideBlackout() {
        SurfaceControl sc = blackout;
        Surface surface = blackoutSurface;
        blackout = null;
        blackoutSurface = null;
        if (sc != null) {
            try {
                new SurfaceControl.Transaction().reparent(sc, null).apply();
            } catch (Exception ignored) {
            }
            sc.release();
        }
        if (surface != null) {
            surface.release();
        }
    }

    /**
     * Takes over the touchscreen at the system level, before apps and system gestures see it,
     * so taps, edge swipes and the notification shade do nothing. Volume keys keep working.
     * In touch mode this is left off, so touches reach apps exactly as usual.
     */
    private void setTouchBlocked(boolean blocked) {
        try {
            AccessibilityServiceInfo info = getServiceInfo();
            if (info == null) {
                return;
            }
            info.setMotionEventSources(blocked ? InputDevice.SOURCE_TOUCHSCREEN : 0);
            setServiceInfo(info);
        } catch (Throwable t) {
            Log.w(TAG, "Touch block failed", t);
        }
    }

    /**
     * Invisible full-screen window that locks the orientation (even over portrait-only apps), keeps the phone
     * awake, and swallows every touch so nothing gets pressed by accident. In touch mode it lets touches through
     * to the app underneath instead.
     */
    private void showOrientationOverlay(int orientation) {
        removeOverlay();
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        if (touchMode) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        lp.setFitInsetsTypes(0);
        lp.screenOrientation = orientation;
        View view = new View(this);
        view.setOnTouchListener((v, e) -> true);
        windowManager.addView(view, lp);
        overlay = view;
    }

    private void removeOverlay() {
        if (overlay != null) {
            try {
                windowManager.removeView(overlay);
            } catch (Exception ignored) {
            }
            overlay = null;
        }
    }

    // ---- display events ----

    private final Runnable checkGlasses = () -> {
        boolean wasConnected = glassesConnected;
        refreshGlasses();
        if (active && !glassesConnected && !forced) {
            deactivate(true);
        } else if (!wasConnected && glassesConnected && !active && Prefs.autoEnable(prefs)) {
            activate();
        }
        GlassesTileService.requestRefresh(this);
    };

    private void refreshGlasses() {
        boolean found = false;
        for (Display d : displayManager.getDisplays()) {
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY && isExternal(d)) {
                found = true;
                break;
            }
        }
        if (found != glassesConnected) {
            Log.i(TAG, "Glasses " + (found ? "connected" : "disconnected"));
        }
        glassesConnected = found;
    }

    private static boolean isExternal(Display d) {
        try {
            return (int) Display.class.getMethod("getType").invoke(d) == DISPLAY_TYPE_EXTERNAL;
        } catch (Throwable t) {
            String name = d.getName();
            return name != null && name.contains("HDMI");
        }
    }

    @Override
    public void onDisplayAdded(int displayId) {
        handler.removeCallbacks(checkGlasses);
        handler.postDelayed(checkGlasses, 300);
    }

    @Override
    public void onDisplayRemoved(int displayId) {
        // Wait a bit: the glasses can briefly drop out when switching display modes.
        handler.removeCallbacks(checkGlasses);
        handler.postDelayed(checkGlasses, DISCONNECT_GRACE_MS);
    }

    @Override
    public void onDisplayChanged(int displayId) {
    }

    // ---- feedback ----

    private Display mainDisplay() {
        return displayManager.getDisplay(Display.DEFAULT_DISPLAY);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private void buzz(int pulses) {
        if (!Prefs.vibrate(prefs)) {
            return;
        }
        VibrationEffect effect = pulses == 1
                ? VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE)
                : VibrationEffect.createWaveform(new long[] {0, 50, 90, 50}, -1);
        vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ACCESSIBILITY));
    }
}
