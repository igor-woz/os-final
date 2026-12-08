package ch6;

import common.Input;
import common.TablePrinter;

import java.util.function.IntFunction;

/** Chapter 6 menu: synchronization tools. */
public final class Ch6Menu {

    private final Input in;

    public Ch6Menu(Input in) {
        this.in = in;
    }

    public void run() {
        while (true) {
            int c = in.menu("Chapter 6: Synchronization Tools",
                    "Race condition: unprotected counter",
                    "Race condition: duplicate pid from fork()",
                    "Disabling interrupts (simulation, 1 vs 2 CPUs)",
                    "Software Solution 1: strict alternation",
                    "Peterson's solution",
                    "Memory barrier experiment (flag / x)",
                    "test_and_set spinlock",
                    "compare_and_swap spinlock",
                    "Bounded-waiting compare_and_swap",
                    "Atomic increment with compare_and_swap",
                    "Mutex lock (spinlock)",
                    "Semaphores (mutex, ordering, counting, misuse, busy vs blocking)",
                    "Monitor with condition variable (S1 before S2)",
                    "Monitor: ResourceAllocator (shortest time first)",
                    "Liveness: deadlock with two semaphores",
                    "Liveness: priority inversion and priority inheritance",
                    "Compare every lock in one table");
            if (c == 0) return;
            try {
                switch (c) {
                    case 1: race(); break;
                    case 2: RaceDemos.pidRace(in.readInt("Trials", 2000, 1, 1_000_000)); break;
                    case 3: interrupts(); break;
                    case 4: strictAlternation(); break;
                    case 5: lockDemo(n -> new Locks.Peterson(), true); break;
                    case 6: barrier(); break;
                    case 7: lockDemo(n -> new Locks.TASLock(), false); break;
                    case 8: lockDemo(n -> new Locks.CASLock(), false); break;
                    case 9: lockDemo(Locks.BoundedCASLock::new, false); break;
                    case 10: AtomicCounterDemo.run(in.readInt("Threads", 8, 1, 64),
                            in.readInt("Increments per thread", 100_000, 1, 10_000_000)); break;
                    case 11: lockDemo(n -> new Locks.SpinMutex(), false); break;
                    case 12: semaphores(); break;
                    case 13: Monitor.orderingDemo(in.yesNo("Start P2 (the one running S2) first", true)); break;
                    case 14: ResourceAllocator.demo(in.readInts("Planned usage times of the waiting threads",
                            new int[]{7, 3, 9, 1, 5})); break;
                    case 15: Liveness.semaphoreDeadlock(100, in.yesNo("Fix it: make both wait in the same order S then Q", false)); break;
                    case 16: inversion(); break;
                    case 17: compareAll(); break;
                    default: break;
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Input problem: " + e.getMessage());
            }
            in.pause();
        }
    }

    private void race() {
        int runs = in.readInt("Runs", 10, 1, 1000);
        int threads = in.readInt("Threads", 4, 2, 64);
        int iters = in.readInt("Increments per thread", 20_000, 1, 10_000_000);
        RaceDemos.counterRace(runs, threads, iters);
    }

    private void interrupts() {
        int threads = in.readInt("Threads", 3, 2, 10);
        long seed = in.readInt("Random seed", 42);
        int steps = in.readInt("Steps", 200, 1, 100_000);
        int show = in.readInt("Steps to print", 25, 0, 100_000);
        System.out.println("\n--- 1 CPU ---");
        new InterruptSim(1, threads, seed).run(steps, show);
        System.out.println("\n--- 2 CPUs ---");
        new InterruptSim(2, threads, seed).run(steps, show);
    }

    private void strictAlternation() {
        System.out.println("T0 wants the CS often. T1 spends a long time in its remainder section.");
        long rem = in.readInt("T1 remainder time (ms)", 200, 0, 5000);
        int iters = in.readInt("Entries per thread", 4, 1, 1000);
        new CSHarness(new Locks.StrictAlternation(), 2, iters, 0, false, new long[]{0, rem})
                .withTrace().run().report();
        System.out.println();
        System.out.println("Entries strictly alternate T0, T1, T0, T1. T0's waiting time is about T1's remainder time:");
        System.out.println("T0 is blocked by a thread that is not even trying to enter. That breaks PROGRESS.");
    }

    private void lockDemo(IntFunction<CSLock> make, boolean twoOnly) {
        int threads = twoOnly ? 2 : in.readInt("Threads", 4, 2, 64);
        if (twoOnly) System.out.println("This solution works for exactly 2 threads.");
        if (in.yesNo("Show a short trace first (3 entries per thread)", true)) {
            new CSHarness(make.apply(threads), threads, 3, 0, false, null).withTrace().run().report();
        }
        long ms = in.readInt("Timed stress test length (ms)", 1000, 100, 60_000);
        System.out.println("Running...");
        new CSHarness(make.apply(threads), threads, 0, ms, true, null).run().report();
    }

    private void barrier() {
        int trials = in.readInt("Trials", 2000, 1, 1_000_000);
        System.out.println("\n--- volatile fields (memory barriers) ---");
        BarrierExperiment.run(true, trials);
        if (in.yesNo("Now try plain fields (no barriers)? Thread 1 may get stuck", true)) {
            System.out.println("\n--- plain fields (no memory barriers) ---");
            BarrierExperiment.run(false, trials);
        }
    }

    private void semaphores() {
        while (true) {
            int c = in.menu("Semaphores",
                    "mutex = 1 protecting a critical section (blocking semaphore)",
                    "Ordering: synch = 0 forces S1 before S2",
                    "Counting semaphore: k printers shared by n threads",
                    "MISUSE: signal(mutex) ... wait(mutex)",
                    "MISUSE: wait(mutex) ... wait(mutex)",
                    "Busy-waiting vs blocking semaphore");
            if (c == 0) return;
            switch (c) {
                case 1: {
                    int t = in.readInt("Threads", 4, 2, 64);
                    if (in.yesNo("Show a short trace first", true))
                        new CSHarness(new Locks.SemaphoreLock(), t, 3, 0, false, null).withTrace().run().report();
                    new CSHarness(new Locks.SemaphoreLock(), t, 0, 1000, true, null).run().report();
                    break;
                }
                case 2: SemaphoreDemos.ordering(in.readInt("Delay before P1 runs S1 (ms)", 500, 0, 10_000)); break;
                case 3: SemaphoreDemos.counting(in.readInt("Printers (initial value)", 3, 1, 20),
                        in.readInt("Threads", 6, 1, 50), 300); break;
                case 4: new CSHarness(new Locks.SignalThenWait(), in.readInt("Threads", 4, 2, 64), 0, 1000, true, null)
                        .run().report(); break;
                case 5: SemaphoreDemos.doubleWait(); break;
                case 6: SemaphoreDemos.busyVsBlocking(in.readInt("Threads", 4, 2, 32), in.readInt("Iterations", 200, 1, 100_000)); break;
                default: break;
            }
            in.pause();
        }
    }

    private void inversion() {
        int m = in.readInt("Length of M's work (ticks)", 6, 1, 100);
        System.out.println("\n--- WITHOUT priority inheritance ---");
        Liveness.priorityInversion(false, m);
        System.out.println("\n--- WITH priority inheritance ---");
        Liveness.priorityInversion(true, m);
    }

    private void compareAll() {
        int threads = in.readInt("Threads (Peterson and strict alternation always use 2)", 4, 2, 64);
        long ms = in.readInt("Test length per lock (ms)", 700, 100, 60_000);
        CSLock[] locks = {new Locks.NoLock(), new Locks.StrictAlternation(), new Locks.Peterson(),
                new Locks.TASLock(), new Locks.CASLock(), new Locks.BoundedCASLock(threads),
                new Locks.SpinMutex(), new Locks.SemaphoreLock()};
        TablePrinter t = new TablePrinter("Lock", "Threads", "Mutual excl.", "Counter OK", "Total entries",
                "Min / max entries").alignRight(1, 4);
        for (CSLock lock : locks) {
            int n = (lock instanceof Locks.Peterson || lock instanceof Locks.StrictAlternation) ? 2 : threads;
            System.out.println("Testing " + lock.name() + "...");
            CSHarness h = new CSHarness(lock, n, 0, ms, true, null).run();
            t.addRow(lock.name(), n, h.maxInCS() <= 1 ? "OK" : "VIOLATED", h.counter() == h.expected() ? "yes" : "NO",
                    h.expected(), h.minMaxEntries());
        }
        System.out.println();
        t.print();
        System.out.println("Uneven min/max = unfair: a thread can keep losing the race (no bounded waiting).");
    }
}
