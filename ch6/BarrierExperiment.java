package ch6;

import java.util.Map;
import java.util.TreeMap;

/**
 * 6.5 The slides' memory-barrier example.
 *   Thread 1: while (!flag) ;  print x
 *   Thread 2: x = 100;  flag = true;
 * Plain fields: no barrier. The JIT compiler may keep 'flag' in a register, so Thread 1
 * might never see it change (it hangs), or the two writes may be seen out of order (prints 0).
 * volatile fields: Java inserts the memory barriers, so Thread 1 always prints 100.
 */
public final class BarrierExperiment {

    private BarrierExperiment() {
    }

    /** No memory barriers. */
    static class PlainTrial {
        int x = 0;
        boolean flag = false;
    }

    /** volatile = memory barriers around these reads and writes. */
    static class VolatileTrial {
        volatile int x = 0;
        volatile boolean flag = false;
    }

    public static void run(boolean useVolatile, int trials) {
        Map<String, Integer> histogram = new TreeMap<>();
        int stuck = 0;
        for (int t = 0; t < trials; t++) {
            int[] printed = {-1};
            Thread t1;
            Thread t2;
            if (useVolatile) {
                VolatileTrial v = new VolatileTrial();
                t1 = new Thread(() -> {
                    while (!v.flag) Thread.onSpinWait();
                    printed[0] = v.x;
                });
                t2 = new Thread(() -> {
                    v.x = 100;
                    v.flag = true;
                });
            } else {
                PlainTrial p = new PlainTrial();
                t1 = new Thread(() -> {
                    while (!p.flag) {
                        // empty: the compiler may hoist the read of flag out of the loop
                    }
                    printed[0] = p.x;
                });
                t2 = new Thread(() -> {
                    p.x = 100;
                    p.flag = true;
                });
            }
            t1.setDaemon(true);
            t2.setDaemon(true);
            t1.start();
            t2.start();
            try {
                t2.join();
                t1.join(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (t1.isAlive()) {
                stuck++;
                histogram.merge("never saw flag=true (stuck)", 1, Integer::sum);
                System.out.println("Trial " + (t + 1) + ": Thread 1 is spinning forever. It never sees flag = true,");
                System.out.println("because without a memory barrier the compiler kept an old copy of flag.");
                System.out.println("Stopping the experiment here (the stuck thread is a daemon and will die with the program).");
                break;
            }
            histogram.merge("printed " + printed[0], 1, Integer::sum);
        }
        System.out.println();
        System.out.println((useVolatile ? "volatile (with barriers)" : "plain fields (no barriers)") + " results:");
        for (Map.Entry<String, Integer> e : histogram.entrySet()) {
            System.out.printf("  %-30s %d%n", e.getKey(), e.getValue());
        }
        if (!useVolatile && stuck == 0 && !histogram.containsKey("printed 0")) {
            System.out.println("No wrong output this time. x86 CPUs rarely reorder stores, so the bug may stay hidden,");
            System.out.println("but the Java memory model allows it, and ARM CPUs (phones, Apple M-series) do reorder.");
        }
    }
}
