package ch6;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 6.11 Semaphore usage examples from the slides. */
public final class SemaphoreDemos {

    private SemaphoreDemos() {
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void joinAll(List<Thread> ts) {
        for (Thread t : ts) {
            try {
                t.join(10_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** synch = 0 forces S1 (in P1) before S2 (in P2), even if P2 starts first. */
    public static void ordering(long p1DelayMs) {
        BlockingSemaphore synch = new BlockingSemaphore("synch", 0).verbose(true);
        Thread p2 = new Thread(() -> {
            System.out.println("  P2 wants to run S2 -> wait(synch)");
            synch.P();
            System.out.println("  P2 runs S2");
        }, "P2");
        Thread p1 = new Thread(() -> {
            sleep(p1DelayMs);
            System.out.println("  P1 runs S1");
            synch.V();
        }, "P1");
        System.out.println("Starting P2 first; P1 runs S1 after " + p1DelayMs + " ms.");
        p2.start();
        p1.start();
        joinAll(List.of(p1, p2));
        System.out.println("S1 always prints before S2.");
    }

    /** A counting semaphore guarding k identical resources (e.g. printers). */
    public static void counting(int resources, int threads, long useMs) {
        BlockingSemaphore printers = new BlockingSemaphore("printers", resources).verbose(true);
        List<String> holders = Collections.synchronizedList(new ArrayList<>());
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final String name = "T" + i;
            Thread t = new Thread(() -> {
                printers.P();
                holders.add(name);
                System.out.println("  " + name + " got a printer.  Using now: " + holders);
                sleep(useMs);
                holders.remove(name);
                printers.V();
            }, name);
            ts.add(t);
        }
        System.out.println(resources + " printers, " + threads + " threads. Never more than " + resources + " at once:");
        for (Thread t : ts) {
            t.start();
            sleep(10);
        }
        joinAll(ts);
    }

    /** wait(mutex) ... wait(mutex): the thread blocks on itself forever. */
    public static void doubleWait() {
        BlockingSemaphore mutex = new BlockingSemaphore("mutex", 1).verbose(true);
        Thread t = new Thread(() -> {
            mutex.P();
            System.out.println("  T0 in critical section, calls wait(mutex) again by mistake...");
            mutex.P();
            System.out.println("  never printed");
        }, "T0");
        t.setDaemon(true);
        t.start();
        try {
            t.join(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println(t.isAlive() ? "T0 is still blocked after 1.5 s: it deadlocked on itself. " + mutex.state()
                : "T0 finished (unexpected)");
    }

    /** Busy-waiting vs blocking semaphore: how much CPU spinning does the busy one waste? */
    public static void busyVsBlocking(int threads, int iterations) {
        BusySemaphore busy = new BusySemaphore(1);
        long t0 = System.nanoTime();
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            ts.add(new Thread(() -> {
                for (int k = 0; k < iterations; k++) {
                    busy.P();
                    sleep(0);
                    busy.V();
                }
            }));
        }
        for (Thread t : ts) t.start();
        joinAll(ts);
        long busyMs = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("Busy-waiting semaphore : " + busyMs + " ms, " + busy.spins()
                + " wasted spin iterations (CPU time doing nothing useful)");
        CSHarness h = new CSHarness(new Locks.SemaphoreLock(), threads, iterations, 0, true, null).run();
        System.out.println("Blocking semaphore     : counter " + h.counter() + " / " + h.expected()
                + ", 0 spin iterations (waiting threads sleep in the queue)");
    }
}
