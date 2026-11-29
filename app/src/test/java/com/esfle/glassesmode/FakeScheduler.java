package com.esfle.glassesmode;

import java.util.ArrayList;
import java.util.List;

/** Virtual-time scheduler for tests. */
final class FakeScheduler implements Scheduler {
    private static final class Task {
        final long time;
        final long seq;
        final Runnable r;

        Task(long time, long seq, Runnable r) {
            this.time = time;
            this.seq = seq;
            this.r = r;
        }
    }

    private final List<Task> tasks = new ArrayList<>();
    private long seq;
    long now;

    @Override
    public void post(Runnable r, long delayMs) {
        tasks.add(new Task(now + delayMs, seq++, r));
    }

    @Override
    public void cancel(Runnable r) {
        tasks.removeIf(t -> t.r == r);
    }

    /** Moves the clock forward, running every task that comes due on the way. */
    void advance(long ms) {
        long target = now + ms;
        while (true) {
            Task next = null;
            for (Task t : tasks) {
                if (t.time <= target && (next == null || t.time < next.time
                        || (t.time == next.time && t.seq < next.seq))) {
                    next = t;
                }
            }
            if (next == null) {
                break;
            }
            tasks.remove(next);
            now = next.time;
            next.r.run();
        }
        now = target;
    }

    int pendingCount() {
        return tasks.size();
    }
}
