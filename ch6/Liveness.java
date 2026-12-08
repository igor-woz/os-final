package ch6;

import common.GanttChart;
import common.Watchdog;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** 6.14 Liveness failures: deadlock with two semaphores, and priority inversion. */
public final class Liveness {

    private Liveness() {
    }

    // ---------- deadlock: P0 waits S then Q, P1 waits Q then S ----------

    public static void semaphoreDeadlock(long gapMs, boolean sameOrder) {
        BlockingSemaphore s = new BlockingSemaphore("S", 1);
        BlockingSemaphore q = new BlockingSemaphore("Q", 1);
        Map<String, List<String>> holds = new ConcurrentHashMap<>();
        Map<String, String> wants = new ConcurrentHashMap<>();
        AtomicLong progress = new AtomicLong();
        holds.put("P0", new CopyOnWriteArrayList<>());
        holds.put("P1", new CopyOnWriteArrayList<>());

        Thread p0 = worker("P0", s, "S", q, "Q", gapMs, holds, wants, progress);
        Thread p1 = sameOrder
                ? worker("P1", s, "S", q, "Q", gapMs, holds, wants, progress)
                : worker("P1", q, "Q", s, "S", gapMs, holds, wants, progress);
        Watchdog dog = new Watchdog(2000, progress::get, () -> {
            for (String name : List.of("P0", "P1")) {
                System.out.println("    " + name + " holds " + holds.get(name) + "  waiting for "
                        + wants.getOrDefault(name, "-"));
            }
            System.out.println("    Each waits for a signal() only the other can give: DEADLOCK.");
        });
        System.out.println(sameOrder ? "Both processes: wait(S) then wait(Q)" : "P0: wait(S), wait(Q)    P1: wait(Q), wait(S)");
        dog.start();
        p0.start();
        p1.start();
        try {
            p0.join(4000);
            p1.join(4000);
            if (!p0.isAlive() && !p1.isAlive()) {
                dog.stopWatching();
                System.out.println("Both finished: no deadlock.");
            } else {
                dog.join(3000);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static Thread worker(String name, BlockingSemaphore a, String aName, BlockingSemaphore b, String bName,
                                 long gapMs, Map<String, List<String>> holds, Map<String, String> wants,
                                 AtomicLong progress) {
        Thread t = new Thread(() -> {
            wants.put(name, aName);
            a.P();
            wants.remove(name);
            holds.get(name).add(aName);
            System.out.println("  " + name + " wait(" + aName + ") -> got it");
            progress.incrementAndGet();
            sleep(gapMs);
            System.out.println("  " + name + " wait(" + bName + ") ...");
            wants.put(name, bName);
            b.P();
            wants.remove(name);
            holds.get(name).add(bName);
            System.out.println("  " + name + " got " + bName + ", working");
            progress.incrementAndGet();
            b.V();
            a.V();
            holds.get(name).clear();
            System.out.println("  " + name + " signal(" + bName + "), signal(" + aName + ")");
            progress.incrementAndGet();
        }, name);
        t.setDaemon(true);
        return t;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ---------- priority inversion (deterministic simulation) ----------

    enum Step { WORK, LOCK, CS, UNLOCK }

    static class Task {
        final String name;
        final int priority;     // smaller = higher
        final int arrival;
        final Step[] steps;
        int pc = 0;
        boolean blocked = false;
        int finish = -1;

        Task(String name, int priority, int arrival, Step... steps) {
            this.name = name;
            this.priority = priority;
            this.arrival = arrival;
            this.steps = steps;
        }

        boolean done() {
            return pc >= steps.length;
        }
    }

    public static void priorityInversion(boolean inheritance, int mediumWork) {
        Step[] mSteps = new Step[mediumWork];
        java.util.Arrays.fill(mSteps, Step.WORK);
        Task low = new Task("L", 3, 0, Step.LOCK, Step.CS, Step.CS, Step.CS, Step.CS, Step.UNLOCK);
        Task high = new Task("H", 1, 1, Step.WORK, Step.LOCK, Step.CS, Step.CS, Step.UNLOCK);
        Task med = new Task("M", 2, 2, mSteps);
        List<Task> tasks = List.of(low, high, med);
        Task lockOwner = null;
        GanttChart g = new GanttChart(2);
        int time = 0;
        System.out.println("L (prio 3) holds a lock for 4 ticks; H (prio 1) needs it; M (prio 2) needs no lock.");
        System.out.println("Priority inheritance: " + (inheritance ? "ON" : "OFF"));
        int guard = 0;
        while (tasks.stream().anyMatch(t -> !t.done()) && guard++ < 1000) {
            List<Task> ready = new ArrayList<>();
            for (Task t : tasks) if (t.arrival <= time && !t.done() && !t.blocked) ready.add(t);
            if (ready.isEmpty()) {
                g.add(GanttChart.IDLE, time, time + 1);
                time++;
                continue;
            }
            Task r = null;
            int bestEff = Integer.MAX_VALUE;
            for (Task t : ready) {
                int eff = t.priority;
                if (inheritance && t == lockOwner) {
                    for (Task b : tasks) if (b.blocked) eff = Math.min(eff, b.priority);
                }
                if (eff < bestEff) {
                    bestEff = eff;
                    r = t;
                }
            }
            Step step = r.steps[r.pc];
            if (step == Step.LOCK) {
                if (lockOwner == null) {
                    lockOwner = r;
                    r.pc++;
                    System.out.println("t=" + time + "  " + r.name + " locks");
                } else {
                    r.blocked = true;
                    System.out.println("t=" + time + "  " + r.name + " blocked: lock held by " + lockOwner.name
                            + (inheritance ? " -> " + lockOwner.name + " inherits priority " + r.priority : ""));
                }
                continue;                              // locking takes no time: pick again
            }
            String label = r.name + (r == lockOwner && bestEff < r.priority ? "*" : "");
            g.add(label, time, time + 1);
            r.pc++;
            if (r.pc < r.steps.length && r.steps[r.pc] == Step.UNLOCK) {
                r.pc++;
                lockOwner = null;
                System.out.println("t=" + (time + 1) + "  " + r.name + " unlocks");
                for (Task b : tasks) b.blocked = false;
            }
            if (r.done()) r.finish = time + 1;
            time++;
        }
        System.out.println();
        g.print();
        System.out.println("(* = running with inherited priority)");
        System.out.println("H finished at t=" + high.finish + ", M at t=" + med.finish + ", L at t=" + low.finish);
    }
}
