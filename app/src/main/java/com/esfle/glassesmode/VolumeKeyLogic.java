package com.esfle.glassesmode;

/**
 * Decides what the two volume buttons mean while glasses are connected. Pure Java (no Android classes)
 * so it can be unit-tested; GlassesService feeds it key events and supplies the timers.
 *
 * Trigger modes:
 *  - DOUBLE_ANY:  double-tap either button. Both buttons wait a moment before changing volume.
 *  - DOUBLE_UP:   double-tap volume up only. Volume down is left to Android (no delay, normal hold-repeat).
 *  - DOUBLE_DOWN: double-tap volume down only. Volume up is left to Android.
 *  - CHORD:       hold both buttons together. A single press only waits ~150 ms, not a whole double-tap window.
 *  - OFF:         no volume trigger (use the Quick Settings tile or auto-enable).
 *
 * Emergency exit, in every mode: while glasses mode is on, holding both buttons for 1.5 s turns it off.
 */
final class VolumeKeyLogic {
    // Same values as KeyEvent.KEYCODE_VOLUME_UP / KEYCODE_VOLUME_DOWN.
    static final int KEY_UP = 24;
    static final int KEY_DOWN = 25;

    static final int MODE_OFF = 0;
    static final int MODE_DOUBLE_ANY = 1;
    static final int MODE_DOUBLE_UP = 2;
    static final int MODE_DOUBLE_DOWN = 3;
    static final int MODE_CHORD = 4;

    static final long HOLD_START_MS = 500;
    static final long HOLD_REPEAT_MS = 120;
    static final long CHORD_WINDOW_MS = 150;
    static final long CHORD_HOLD_MS = 700;
    static final long EMERGENCY_HOLD_MS = 1500;

    interface Host {
        int mode();

        long doubleTapMs();

        /** True while glasses are connected or glasses mode is on: the buttons may be intercepted. */
        boolean engaged();

        /** True while glasses mode is on. */
        boolean active();

        void toggle();

        /** Emergency exit: turn glasses mode off. */
        void exitMode();

        void stepVolume(int keyCode);
    }

    private final class Key {
        int code; // set once in the constructor (not final: the timer lambdas below read it)
        boolean down;      // physically pressed right now
        boolean swallow;   // the current press was taken by us (not left to Android)
        boolean consumed;  // the current press already did something else (toggle / chord): no volume step
        boolean repeating; // our hold-repeat is running
        boolean pending;   // released single tap, waiting to see whether a second tap follows
        boolean deferred;  // chord mode: press seen, volume step waiting for the chord window to close

        final Runnable pendingTimeout = () -> {
            pending = false;
            host.stepVolume(this.code);
        };
        final Runnable holdStart = () -> {
            if (down && !consumed) {
                repeating = true;
                host.stepVolume(this.code);
                scheduler.post(this.holdRepeat, HOLD_REPEAT_MS);
            }
        };
        final Runnable holdRepeat = new Runnable() {
            @Override
            public void run() {
                if (down && !consumed && repeating) {
                    host.stepVolume(Key.this.code);
                    scheduler.post(this, HOLD_REPEAT_MS);
                }
            }
        };
        final Runnable chordDefer = () -> {
            deferred = false;
            if (down && !consumed) {
                host.stepVolume(this.code);
                scheduler.post(holdStart, Math.max(0, HOLD_START_MS - CHORD_WINDOW_MS));
            }
        };

        Key(int code) {
            this.code = code;
        }

        void cancelTimers() {
            scheduler.cancel(holdStart);
            scheduler.cancel(holdRepeat);
            scheduler.cancel(chordDefer);
        }
    }

    private final Scheduler scheduler;
    private final Host host;
    private final Key up = new Key(KEY_UP);
    private final Key dn = new Key(KEY_DOWN);

    private final Runnable chordHeld = this::onChordHeld;

    VolumeKeyLogic(Scheduler scheduler, Host host) {
        this.scheduler = scheduler;
        this.host = host;
    }

    /** @return true if the event was consumed (Android must not also handle it). */
    boolean onKey(int keyCode, boolean isDown, int repeatCount) {
        Key k = keyCode == KEY_UP ? up : keyCode == KEY_DOWN ? dn : null;
        if (k == null) {
            return false;
        }
        if (isDown) {
            if (repeatCount > 0) {
                return k.swallow; // system auto-repeat: we run our own repeat for keys we took
            }
            return onDown(k);
        }
        return onUp(k);
    }

    /** Drops all state and timers (service stopping, or glasses mode forced off). */
    void reset() {
        for (Key k : new Key[] {up, dn}) {
            k.cancelTimers();
            scheduler.cancel(k.pendingTimeout);
            k.down = false;
            k.swallow = false;
            k.consumed = false;
            k.repeating = false;
            k.pending = false;
            k.deferred = false;
        }
        scheduler.cancel(chordHeld);
    }

    private boolean gated(Key k) {
        switch (host.mode()) {
            case MODE_DOUBLE_ANY:
            case MODE_CHORD:
                return true;
            case MODE_DOUBLE_UP:
                return k == up;
            case MODE_DOUBLE_DOWN:
                return k == dn;
            default:
                return false;
        }
    }

    private Key other(Key k) {
        return k == up ? dn : up;
    }

    private boolean onDown(Key k) {
        Key o = other(k);
        boolean wasPending = k.pending;
        if (o.pending) {
            flushPending(o); // the other button's single tap was waiting: apply it now
        }
        k.cancelTimers();
        scheduler.cancel(k.pendingTimeout);
        k.pending = false;
        k.down = true;
        k.repeating = false;
        k.deferred = false;
        k.consumed = false;

        boolean take = gated(k) && (host.engaged() || wasPending);
        k.swallow = take;

        if (o.down) {
            onBothDown();
            return take;
        }
        if (!take) {
            return false;
        }
        if (wasPending) { // second tap of a double tap
            k.consumed = true;
            host.toggle();
            return true;
        }
        if (host.mode() == MODE_CHORD) {
            k.deferred = true;
            scheduler.post(k.chordDefer, CHORD_WINDOW_MS);
        } else {
            scheduler.post(k.holdStart, HOLD_START_MS);
        }
        return true;
    }

    private boolean onUp(Key k) {
        if (!k.down) {
            return k.swallow; // stray release (state was reset): keep it away from Android if we took the press
        }
        k.down = false;
        k.cancelTimers();
        scheduler.cancel(chordHeld);
        boolean swallow = k.swallow;
        boolean wasRepeating = k.repeating;
        k.repeating = false;
        if (!swallow) {
            return false;
        }
        if (k.deferred) { // chord mode, released inside the window: an ordinary tap, applied right away
            k.deferred = false;
            if (!k.consumed) {
                host.stepVolume(k.code);
            }
            return true;
        }
        int mode = host.mode();
        boolean doubleMode = mode == MODE_DOUBLE_ANY || mode == MODE_DOUBLE_UP || mode == MODE_DOUBLE_DOWN;
        if (!k.consumed && !wasRepeating && doubleMode) {
            k.pending = true;
            scheduler.post(k.pendingTimeout, host.doubleTapMs());
        }
        return true;
    }

    private void flushPending(Key k) {
        scheduler.cancel(k.pendingTimeout);
        k.pending = false;
        host.stepVolume(k.code);
    }

    /** Both buttons are down at once: no volume steps, and start the hold timer if a chord means something now. */
    private void onBothDown() {
        for (Key k : new Key[] {up, dn}) {
            k.consumed = true;
            k.deferred = false;
            k.repeating = false;
            k.cancelTimers();
            scheduler.cancel(k.pendingTimeout);
            k.pending = false;
        }
        long ms = 0;
        if (host.mode() == MODE_CHORD && host.engaged()) {
            ms = CHORD_HOLD_MS;
        } else if (host.active()) {
            ms = EMERGENCY_HOLD_MS;
        }
        scheduler.cancel(chordHeld);
        if (ms > 0) {
            scheduler.post(chordHeld, ms);
        }
    }

    private void onChordHeld() {
        if (!(up.down && dn.down)) {
            return;
        }
        if (host.mode() == MODE_CHORD && host.engaged()) {
            host.toggle();
        } else if (host.active()) {
            host.exitMode();
        }
    }
}
