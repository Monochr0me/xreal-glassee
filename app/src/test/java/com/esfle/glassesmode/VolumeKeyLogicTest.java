package com.esfle.glassesmode;

import static com.esfle.glassesmode.VolumeKeyLogic.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

public class VolumeKeyLogicTest {
    private FakeScheduler clock;
    private VolumeKeyLogic logic;
    private final List<String> events = new ArrayList<>();
    private int mode = MODE_DOUBLE_ANY;
    private long doubleTapMs = 350;
    private boolean engaged = true;
    private boolean active = false;

    @Before
    public void setUp() {
        clock = new FakeScheduler();
        logic = new VolumeKeyLogic(clock, new Host() {
            @Override public int mode() { return mode; }
            @Override public long doubleTapMs() { return doubleTapMs; }
            @Override public boolean engaged() { return engaged || active; }
            @Override public boolean active() { return active; }
            @Override public void toggle() { active = !active; events.add("toggle"); }
            @Override public void exitMode() { active = false; events.add("exit"); }
            @Override public void stepVolume(int keyCode) { events.add(keyCode == KEY_UP ? "up" : "down"); }
        });
    }

    private boolean down(int key) { return logic.onKey(key, true, 0); }
    private boolean up(int key) { return logic.onKey(key, false, 0); }

    private void tap(int key, long heldMs) {
        down(key);
        clock.advance(heldMs);
        up(key);
    }

    // ---- double-tap modes ----

    @Test public void singleTapStepsAfterDoubleTapWindow() {
        assertTrue(down(KEY_UP));
        clock.advance(50);
        assertTrue(up(KEY_UP));
        assertEquals(0, events.size());
        clock.advance(349);
        assertEquals(0, events.size());
        clock.advance(2);
        assertEquals("[up]", events.toString());
    }

    @Test public void doubleTapTogglesAndNeverStepsVolume() {
        tap(KEY_DOWN, 50);
        clock.advance(150);
        assertTrue(down(KEY_DOWN));
        assertTrue(up(KEY_DOWN));
        clock.advance(2000);
        assertEquals("[toggle]", events.toString());
        assertEquals(0, clock.pendingCount());
    }

    @Test public void doubleTapTooSlowIsTwoSingleTaps() {
        tap(KEY_UP, 50);
        clock.advance(500);
        tap(KEY_UP, 50);
        clock.advance(500);
        assertEquals("[up, up]", events.toString());
    }

    @Test public void customDoubleTapWindowIsUsed() {
        doubleTapMs = 200;
        tap(KEY_UP, 30);
        clock.advance(199);
        assertEquals(0, events.size());
        clock.advance(2);
        assertEquals("[up]", events.toString());
    }

    @Test public void holdRepeatsVolumeAndDoesNotToggle() {
        down(KEY_UP);
        clock.advance(1000); // steps at 500, 620, 740, 860, 980
        up(KEY_UP);
        clock.advance(2000);
        assertEquals("[up, up, up, up, up]", events.toString());
    }

    @Test public void autoRepeatEventsFromSystemAreSwallowed() {
        down(KEY_UP);
        assertTrue(logic.onKey(KEY_UP, true, 1));
        assertTrue(logic.onKey(KEY_UP, true, 2));
    }

    @Test public void pendingTapOnOtherButtonIsAppliedImmediately() {
        tap(KEY_UP, 50);
        clock.advance(100);
        down(KEY_DOWN);
        assertEquals("[up]", events.toString());
        up(KEY_DOWN);
        clock.advance(500);
        assertEquals("[up, down]", events.toString());
    }

    @Test public void notEngagedLeavesKeysAlone() {
        engaged = false;
        assertFalse(down(KEY_UP));
        assertFalse(up(KEY_UP));
        clock.advance(2000);
        assertEquals(0, events.size());
    }

    @Test public void secondTapStillCountsIfGlassesDropOutBetweenTaps() {
        tap(KEY_UP, 50);
        engaged = false;
        clock.advance(100);
        assertTrue(down(KEY_UP));
        up(KEY_UP);
        assertEquals("[toggle]", events.toString());
    }

    @Test public void otherKeysAreIgnored() {
        assertFalse(logic.onKey(26, true, 0));
        assertFalse(logic.onKey(26, false, 0));
    }

    // ---- single-button modes: the other button stays native and instant ----

    @Test public void doubleDownModeLeavesVolumeUpToAndroid() {
        mode = MODE_DOUBLE_DOWN;
        assertFalse(down(KEY_UP));
        assertFalse(logic.onKey(KEY_UP, true, 1));
        assertFalse(up(KEY_UP));
        clock.advance(2000);
        assertEquals(0, events.size()); // Android does the stepping, not us
        assertEquals(0, clock.pendingCount());
    }

    @Test public void doubleDownModeStillTogglesOnDownDoubleTap() {
        mode = MODE_DOUBLE_DOWN;
        tap(KEY_DOWN, 40);
        clock.advance(100);
        assertTrue(down(KEY_DOWN));
        up(KEY_DOWN);
        assertEquals("[toggle]", events.toString());
    }

    @Test public void doubleUpModeLeavesVolumeDownToAndroid() {
        mode = MODE_DOUBLE_UP;
        assertFalse(down(KEY_DOWN));
        assertFalse(up(KEY_DOWN));
        tap(KEY_UP, 40);
        clock.advance(100);
        down(KEY_UP);
        up(KEY_UP);
        assertEquals("[toggle]", events.toString());
    }

    // ---- chord mode ----

    @Test public void chordSingleTapStepsOnReleaseWithNoDoubleTapLag() {
        mode = MODE_CHORD;
        assertTrue(down(KEY_UP));
        clock.advance(40);
        assertTrue(up(KEY_UP));
        assertEquals("[up]", events.toString());
        clock.advance(2000);
        assertEquals("[up]", events.toString());
    }

    @Test public void chordSlowSinglePressStepsAfterWindowThenRepeats() {
        mode = MODE_CHORD;
        down(KEY_DOWN);
        clock.advance(149);
        assertEquals(0, events.size());
        clock.advance(2);
        assertEquals("[down]", events.toString());
        clock.advance(1000);
        up(KEY_DOWN);
        assertTrue(events.size() > 3);
    }

    @Test public void chordHeldTogglesWithoutAnyVolumeChange() {
        mode = MODE_CHORD;
        down(KEY_UP);
        clock.advance(60);
        down(KEY_DOWN);
        clock.advance(699);
        assertEquals(0, events.size());
        clock.advance(2);
        assertEquals("[toggle]", events.toString());
        up(KEY_UP);
        up(KEY_DOWN);
        clock.advance(2000);
        assertEquals("[toggle]", events.toString());
    }

    @Test public void chordReleasedEarlyDoesNothing() {
        mode = MODE_CHORD;
        down(KEY_UP);
        clock.advance(30);
        down(KEY_DOWN);
        clock.advance(300);
        up(KEY_UP);
        up(KEY_DOWN);
        clock.advance(3000);
        assertEquals(0, events.size());
    }

    @Test public void chordModeTurnsOffToo() {
        mode = MODE_CHORD;
        active = true;
        down(KEY_UP);
        down(KEY_DOWN);
        clock.advance(800);
        assertEquals("[toggle]", events.toString());
        assertFalse(active);
    }

    @Test public void chordModeNeedsGlassesToTurnOn() {
        mode = MODE_CHORD;
        engaged = false;
        assertFalse(down(KEY_UP));
        assertFalse(down(KEY_DOWN));
        clock.advance(3000);
        assertEquals(0, events.size());
    }

    // ---- off + emergency exit ----

    @Test public void offModeNeverInterceptsWhenIdle() {
        mode = MODE_OFF;
        assertFalse(down(KEY_UP));
        assertFalse(up(KEY_UP));
        assertFalse(down(KEY_DOWN));
        assertFalse(up(KEY_DOWN));
        clock.advance(3000);
        assertEquals(0, events.size());
    }

    @Test public void emergencyExitWorksInEveryMode() {
        for (int m : new int[] {MODE_OFF, MODE_DOUBLE_ANY, MODE_DOUBLE_UP, MODE_DOUBLE_DOWN, MODE_CHORD}) {
            events.clear();
            logic.reset();
            mode = m;
            active = true;
            down(KEY_UP);
            clock.advance(40);
            down(KEY_DOWN);
            clock.advance(1499);
            if (m == MODE_CHORD) {
                // chord mode itself already toggles at 700 ms
                assertEquals("mode " + m, "[toggle]", events.toString());
            } else {
                assertEquals("mode " + m, 0, events.size());
                clock.advance(2);
                assertEquals("mode " + m, "[exit]", events.toString());
            }
            assertFalse(active);
            up(KEY_UP);
            up(KEY_DOWN);
            clock.advance(3000);
        }
    }

    @Test public void emergencyHoldReleasedEarlyDoesNotExit() {
        active = true;
        down(KEY_UP);
        down(KEY_DOWN);
        clock.advance(1000);
        up(KEY_DOWN);
        up(KEY_UP);
        clock.advance(3000);
        assertEquals(0, events.size());
        assertTrue(active);
    }

    @Test public void resetClearsEverything() {
        tap(KEY_UP, 40);
        down(KEY_DOWN);          // applies the waiting volume-up tap right away
        assertEquals("[up]", events.toString());
        logic.reset();
        assertEquals(0, clock.pendingCount());
        clock.advance(5000);
        assertEquals("[up]", events.toString()); // nothing else fires after a reset
    }
}
