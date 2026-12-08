package ch6;

/** 6.1 Race conditions: an unprotected counter, and the slide's duplicate-pid fork() race. */
public final class RaceDemos {

    private RaceDemos() {
    }

    public static void counterRace(int runs, int threads, int iterations) {
        int wrong = 0;
        long expected = (long) threads * iterations;
        for (int r = 1; r <= runs; r++) {
            CSHarness h = new CSHarness(new Locks.NoLock(), threads, iterations, 0, true, null).run();
            System.out.printf("run %2d: counter = %8d / %d   max threads in CS = %d%s%n",
                    r, h.counter(), expected, h.maxInCS(), h.counter() == expected ? "" : "   <- WRONG");
            if (h.counter() != expected) wrong++;
        }
        System.out.println(wrong + " of " + runs + " runs gave the wrong total. The result changes from run to run.");
    }

    // ---------- fork() / next_available_pid ----------

    private static int nextAvailablePid;     // shared kernel variable, unprotected

    public static void pidRace(int trials) {
        int duplicates = 0;
        for (int t = 0; t < trials; t++) {
            nextAvailablePid = 2615;
            int[] assigned = new int[2];
            Thread p0 = new Thread(() -> assigned[0] = fork(), "P0");
            Thread p1 = new Thread(() -> assigned[1] = fork(), "P1");
            p0.start();
            p1.start();
            try {
                p0.join();
                p1.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (assigned[0] == assigned[1]) {
                duplicates++;
                if (duplicates <= 3) {
                    System.out.println("trial " + (t + 1) + ": P0's child pid = " + assigned[0]
                            + ", P1's child pid = " + assigned[1] + "   <- DUPLICATE pid");
                }
            }
        }
        System.out.println(duplicates + " of " + trials + " trials gave two different children the same pid.");
    }

    /** pid = next_available_pid; next_available_pid++   (not atomic: read, then write) */
    private static int fork() {
        int pid = nextAvailablePid;
        Thread.yield();                       // a context switch here causes the race
        nextAvailablePid = pid + 1;
        return pid;
    }
}
