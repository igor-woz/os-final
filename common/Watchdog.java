package common;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.function.Supplier;

/**
 * Background thread that reports a possible deadlock when a progress counter
 * stops changing for 'timeoutMs' milliseconds.
 *
 * Usage:
 *   AtomicLong progress = new AtomicLong();          // threads call progress.incrementAndGet()
 *   Watchdog dog = new Watchdog(2000, progress::get, this::dump);
 *   dog.start();
 *   ... join worker threads ...
 *   dog.stopWatching();
 */
public final class Watchdog extends Thread {

    private final long timeoutMs;
    private final Supplier<Long> progress;
    private final Runnable dumpState;
    private volatile boolean stopped = false;   // written by main thread, read by this one
    private volatile boolean fired = false;

    public Watchdog(long timeoutMs, Supplier<Long> progress, Runnable dumpState) {
        this.timeoutMs = timeoutMs;
        this.progress = progress;
        this.dumpState = dumpState;
        setDaemon(true);        // never keeps the program alive on its own
        setName("watchdog");
    }

    /** Call after your worker threads finish normally. */
    public void stopWatching() {
        stopped = true;
        interrupt();            // wake it from sleep() right away
    }

    /** True if the watchdog detected a stall. */
    public boolean hasFired() {
        return fired;
    }

    @Override
    public void run() {
        long last = progress.get();
        while (!stopped) {
            try {
                Thread.sleep(timeoutMs);
            } catch (InterruptedException e) {
                return;         // stopWatching() was called
            }
            long now = progress.get();
            if (now == last) {
                fired = true;
                System.out.println("!!! NO PROGRESS for " + timeoutMs + " ms -> possible DEADLOCK");
                if (dumpState != null) {
                    dumpState.run();
                }
                reportJavaLockDeadlocks();
                return;
            }
            last = now;
        }
    }

    /**
     * Asks the JVM which threads are deadlocked on Java locks
     * (synchronized / ReentrantLock). It cannot see deadlocks in
     * hand-made semaphores that block with Object.wait().
     */
    private static void reportJavaLockDeadlocks() {
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long[] ids = bean.findDeadlockedThreads();
        if (ids == null) {
            System.out.println("    JVM check: no deadlock on Java locks (see your own dump above)");
            return;
        }
        System.out.println("    JVM check: deadlocked threads on Java locks:");
        for (ThreadInfo info : bean.getThreadInfo(ids)) {
            System.out.println("      " + info.getThreadName()
                    + " waits for " + info.getLockName()
                    + " held by " + info.getLockOwnerName());
        }
    }
}
