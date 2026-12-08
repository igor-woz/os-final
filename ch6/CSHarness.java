package ch6;

import common.Bars;
import common.TraceLog;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Test bench for any critical-section solution.
 * N real threads repeatedly do: entry section, unsafe counter++ (read, yield, write), exit section.
 * It then checks:
 *   mutual exclusion  - was more than one thread ever inside at once?
 *   correct counter   - did any increment get lost?
 *   bounded waiting   - how many times was a waiting thread overtaken by others?
 *   fairness          - how many entries did each thread get (timed mode)?
 */
public class CSHarness {

    private final CSLock lock;
    private final int threads;
    private final int iterations;     // > 0: fixed number of entries per thread
    private final long durationMs;    // used when iterations == 0: run for this long
    private final boolean yieldInCS;
    private final long[] remainderMs; // optional sleep in each thread's remainder section

    private int counter = 0;          // the shared data, deliberately NOT atomic
    private final AtomicInteger inCS = new AtomicInteger();
    private final AtomicInteger maxSeen = new AtomicInteger();
    private final AtomicLong entrySeq = new AtomicLong();
    private final long[] entries;
    private final long[] maxBypass;
    private final long[] waitNanos;
    private volatile boolean stop = false;
    private TraceLog trace;

    public CSHarness(CSLock lock, int threads, int iterations, long durationMs,
                     boolean yieldInCS, long[] remainderMs) {
        this.lock = lock;
        this.threads = threads;
        this.iterations = iterations;
        this.durationMs = durationMs;
        this.yieldInCS = yieldInCS;
        this.remainderMs = remainderMs;
        this.entries = new long[threads];
        this.maxBypass = new long[threads];
        this.waitNanos = new long[threads];
    }

    public CSHarness withTrace() {
        String[] names = new String[threads];
        for (int i = 0; i < threads; i++) names[i] = "T" + i;
        trace = new TraceLog(names, threads <= 2 ? 30 : 24);
        lock.setTrace(trace);
        return this;
    }

    private void updateMax(int n) {
        while (true) {
            int old = maxSeen.get();
            if (n <= old || maxSeen.compareAndSet(old, n)) return;
        }
    }

    private Runnable worker(int i) {
        return () -> {
            try {
                long k = 0;
                while (iterations > 0 ? k < iterations : !stop) {
                    long before = entrySeq.get();
                    long t0 = System.nanoTime();
                    lock.enter(i);                                  // ENTRY SECTION
                    waitNanos[i] += System.nanoTime() - t0;
                    long mine = entrySeq.incrementAndGet();
                    maxBypass[i] = Math.max(maxBypass[i], mine - before - 1);
                    updateMax(inCS.incrementAndGet());
                    if (trace != null) trace.log(i, ">> IN CS <<");
                    int tmp = counter;                              // CRITICAL SECTION
                    if (yieldInCS) Thread.yield();                  //   (widens the race window)
                    counter = tmp + 1;
                    inCS.decrementAndGet();
                    lock.exit(i);                                   // EXIT SECTION
                    entries[i]++;
                    k++;
                    if (remainderMs != null && remainderMs[i] > 0) sleep(remainderMs[i]);   // REMAINDER
                }
            } catch (CSLock.Aborted e) {
                // test over while this thread was spinning
            }
        };
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    public CSHarness run() {
        if (trace != null) trace.printHeader();
        Thread[] ts = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            ts[i] = new Thread(worker(i), "T" + i);
            ts[i].setDaemon(true);
        }
        for (Thread t : ts) t.start();
        try {
            if (iterations == 0) {
                Thread.sleep(durationMs);
                stop = true;
            }
            for (Thread t : ts) t.join(iterations == 0 ? 1000 : 60_000);
            boolean stuck = false;
            for (Thread t : ts) stuck |= t.isAlive();
            if (stuck) {
                lock.abort();                         // release spinners (e.g. strict alternation)
                for (Thread t : ts) t.join(1000);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return this;
    }

    public int counter() {
        return counter;
    }

    public long expected() {
        long s = 0;
        for (long e : entries) s += e;
        return s;
    }

    public int maxInCS() {
        return maxSeen.get();
    }

    public String minMaxEntries() {
        long min = Long.MAX_VALUE, max = 0;
        for (long e : entries) {
            min = Math.min(min, e);
            max = Math.max(max, e);
        }
        return min + " / " + max;
    }

    public void report() {
        System.out.println();
        System.out.println("----- " + lock.name() + " : " + threads + " threads -----");
        boolean me = maxSeen.get() <= 1;
        System.out.println("Mutual exclusion : " + (me ? "OK" : "VIOLATED") + "   (max threads in CS at once = " + maxSeen.get() + ")");
        System.out.println("Counter          : " + counter + " / " + expected()
                + (counter == expected() ? "   OK" : "   LOST " + (expected() - counter) + " updates"));
        if (iterations > 0) {
            // Only meaningful in short runs: in a long run the OS can pause a thread just
            // before it makes its request, and entries during that pause would be counted too.
            long worst = 0;
            for (long b : maxBypass) worst = Math.max(worst, b);
            System.out.println("Bounded waiting  : a waiting thread was overtaken at most " + worst + " times"
                    + (worst <= threads - 1 ? "   (<= n-1 = " + (threads - 1) + ")" : "   (more than n-1 = " + (threads - 1) + ")"));
        }
        String[] labels = new String[threads];
        double[] e = new double[threads];
        double[] w = new double[threads];
        for (int i = 0; i < threads; i++) {
            labels[i] = "T" + i;
            e[i] = entries[i];
            w[i] = waitNanos[i] / 1e6;
        }
        System.out.println("Entries per thread" + (iterations == 0 ? " in " + durationMs + " ms (fairness):" : ":"));
        Bars.print(labels, e, 30);
        System.out.println("Time spent waiting in the entry section (ms):");
        Bars.print(labels, w, 30);
    }
}
