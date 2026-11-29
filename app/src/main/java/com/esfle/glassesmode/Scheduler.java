package com.esfle.glassesmode;

/** Tiny timer abstraction so the gesture logic can run (and be tested) without Android. */
interface Scheduler {
    void post(Runnable r, long delayMs);

    /** Removes every pending post of this exact Runnable. */
    void cancel(Runnable r);
}
