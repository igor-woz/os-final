package ch6;

import common.TraceLog;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;

/**
 * Every critical-section solution from the Chapter 6 slides.
 * In the slides "wait" loops are written  while (cond) ;
 * here they call spin(), which also lets a test abort the loop.
 */
public final class Locks {

    private Locks() {
    }

    /** Shared helper: busy-wait step that can be aborted, and optional tracing. */
    abstract static class Base implements CSLock {
        protected volatile boolean aborted = false;
        protected TraceLog trace;

        protected void spin() {
            if (aborted) throw new Aborted();
            Thread.onSpinWait();
        }

        protected void log(int i, String msg) {
            if (trace != null) trace.log(i, msg);
        }

        @Override
        public void abort() {
            aborted = true;
        }

        @Override
        public void setTrace(TraceLog t) {
            trace = t;
        }
    }

    // ------------------------------------------------------------------ 6.1

    /** No protection at all: shows the race condition. */
    public static class NoLock extends Base {
        public void enter(int i) {
        }

        public void exit(int i) {
        }

        public String name() {
            return "No lock (race condition)";
        }
    }

    // ------------------------------------------------------------------ 6.3

    /** Software Solution 1: one shared 'turn'. Two threads only. Forces strict alternation. */
    public static class StrictAlternation extends Base {
        private volatile int turn = 0;

        public void enter(int i) {
            int j = 1 - i;
            if (turn == j) log(i, "WAITING (turn = " + j + ")");
            while (turn == j) spin();               // busy wait while it's the other's turn
        }

        public void exit(int i) {
            turn = 1 - i;                           // hand the turn to the other thread
            log(i, "exit: turn = " + (1 - i));
        }

        public String name() {
            return "Strict alternation (turn)";
        }
    }

    // ------------------------------------------------------------------ 6.4

    /**
     * Peterson's solution. Two threads only.
     * volatile gives the memory barriers the slides say modern hardware needs.
     * (A volatile ARRAY would only make the reference volatile, so the two flags are separate fields.)
     */
    public static class Peterson extends Base {
        private volatile boolean flag0 = false;
        private volatile boolean flag1 = false;
        private volatile int turn = 0;

        private boolean flag(int i) {
            return i == 0 ? flag0 : flag1;
        }

        private void setFlag(int i, boolean v) {
            if (i == 0) flag0 = v;
            else flag1 = v;
        }

        public void enter(int i) {
            int j = 1 - i;
            setFlag(i, true);                       // "I want to enter"
            turn = j;                               // "but you can go first"
            log(i, "flag[" + i + "]=T turn=" + j);
            boolean waited = false;
            while (flag(j) && turn == j) {          // wait only if j wants in AND it's j's turn
                if (!waited) {
                    log(i, "WAIT (flag[" + j + "]=T, turn=" + j + ")");
                    waited = true;
                }
                spin();
            }
        }

        public void exit(int i) {
            setFlag(i, false);                      // "I'm done"
            log(i, "flag[" + i + "]=F");
        }

        public String name() {
            return "Peterson's solution";
        }
    }

    // ------------------------------------------------------------------ 6.6

    /** Spinlock built on test_and_set (AtomicBoolean.getAndSet). */
    public static class TASLock extends Base {
        private final AtomicBoolean lock = new AtomicBoolean(false);

        /** Atomically: remember the old value, set true, return the old value. */
        private boolean testAndSet() {
            return lock.getAndSet(true);
        }

        public void enter(int i) {
            while (testAndSet()) spin();            // spin until the old value was false
        }

        public void exit(int i) {
            lock.set(false);
        }

        public String name() {
            return "test_and_set spinlock";
        }
    }

    // ------------------------------------------------------------------ 6.7

    /** Spinlock built on compare_and_swap (AtomicInteger.compareAndExchange returns the old value). */
    public static class CASLock extends Base {
        private final AtomicInteger lock = new AtomicInteger(0);

        private int compareAndSwap(int expected, int newValue) {
            return lock.compareAndExchange(expected, newValue);
        }

        public void enter(int i) {
            while (compareAndSwap(0, 1) != 0) spin();   // until I am the one who changed 0 -> 1
        }

        public void exit(int i) {
            lock.set(0);
        }

        public String name() {
            return "compare_and_swap spinlock";
        }
    }

    // ------------------------------------------------------------------ 6.8

    /** compare_and_swap lock with bounded waiting: the leaving thread hands the lock to the next waiter. */
    public static class BoundedCASLock extends Base {
        private final int n;
        private final AtomicInteger lock = new AtomicInteger(0);
        private final AtomicIntegerArray waiting;   // 1 = true

        public BoundedCASLock(int n) {
            this.n = n;
            this.waiting = new AtomicIntegerArray(n);
        }

        public void enter(int i) {
            waiting.set(i, 1);
            int key = 1;
            while (waiting.get(i) == 1 && key == 1) {
                key = lock.compareAndExchange(0, 1);    // 0 means I grabbed a free lock
                if (key == 1 && waiting.get(i) == 1) spin();
            }
            if (key == 0) log(i, "got free lock");
            else log(i, "was handed the lock");
            waiting.set(i, 0);
        }

        public void exit(int i) {
            int j = (i + 1) % n;
            while (j != i && waiting.get(j) == 0) j = (j + 1) % n;   // walk around the circle
            if (j == i) {
                lock.set(0);                            // nobody waiting: free the lock
                log(i, "exit " + ring() + " none waiting");
            } else {
                log(i, "exit " + ring() + " -> T" + j);
                waiting.set(j, 0);                      // hand the lock straight to j
            }
        }

        String ring() {
            StringBuilder sb = new StringBuilder("[");
            for (int k = 0; k < n; k++) sb.append(k > 0 ? " " : "").append(waiting.get(k) == 1 ? "Y" : "-");
            return sb.append("]").toString();
        }

        public String name() {
            return "Bounded-waiting compare_and_swap";
        }
    }

    // ------------------------------------------------------------------ 6.10

    /** Mutex lock (spinlock): available = true/false, acquire/release atomic via CAS. */
    public static class SpinMutex extends Base {
        private final AtomicBoolean available = new AtomicBoolean(true);

        public void enter(int i) {           // acquire()
            while (!available.compareAndSet(true, false)) spin();
        }

        public void exit(int i) {            // release()
            available.set(true);
        }

        public String name() {
            return "Mutex lock (spinlock)";
        }
    }

    // ------------------------------------------------------------------ 6.11

    /** Critical section protected by a semaphore 'mutex' initialised to 1 (blocking, no busy wait). */
    public static class SemaphoreLock extends Base {
        private final BlockingSemaphore mutex = new BlockingSemaphore("mutex", 1);

        public void enter(int i) {
            mutex.P();       // wait(mutex)
        }

        public void exit(int i) {
            mutex.V();       // signal(mutex)
        }

        public String name() {
            return "Semaphore mutex = 1 (blocking)";
        }
    }

    /** WRONG use from the slides: signal(mutex) ... wait(mutex). */
    public static class SignalThenWait extends Base {
        private final BlockingSemaphore mutex = new BlockingSemaphore("mutex", 1);

        public void enter(int i) {
            mutex.V();       // should have been wait()
        }

        public void exit(int i) {
            mutex.P();
        }

        public String name() {
            return "MISUSE: signal(mutex) ... wait(mutex)";
        }
    }
}
