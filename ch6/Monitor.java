package ch6;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 6.12 A monitor built from semaphores, exactly as on the slides (signal-and-wait):
 *   mutex = 1   only one thread active inside
 *   next  = 0   a thread that signalled waits here until the signalled thread leaves
 * The lists and 'inside' exist only to print the box picture.
 */
public class Monitor {

    private final BlockingSemaphore mutex = new BlockingSemaphore("mutex", 1);
    private final BlockingSemaphore next = new BlockingSemaphore("next", 0);
    private int nextCount = 0;

    private volatile String inside = "-";
    private final List<String> entryQueue = new CopyOnWriteArrayList<>();
    private final List<String> nextQueue = new CopyOnWriteArrayList<>();
    private final List<Condition> conditions = new CopyOnWriteArrayList<>();
    private volatile boolean showBox = true;

    public void setShowBox(boolean on) {
        showBox = on;
    }

    /** Runs 'body' as a monitor procedure. */
    public void procedure(String who, Runnable body) {
        entryQueue.add(who);
        box(who + " calls a procedure");
        mutex.P();                                       // wait(mutex)
        entryQueue.remove(who);
        inside = who;
        box(who + " is inside");
        body.run();
        inside = "-";
        if (nextCount > 0) next.V();                     // let a signaller back in first
        else mutex.V();                                  // or open the monitor
        box(who + " leaves");
    }

    public Condition newCondition(String name) {
        Condition c = new Condition(name);
        conditions.add(c);
        return c;
    }

    public class Condition {
        private final String name;
        private final BlockingSemaphore xSem;
        private int xCount = 0;
        private final List<String> waiting = new CopyOnWriteArrayList<>();

        Condition(String name) {
            this.name = name;
            this.xSem = new BlockingSemaphore(name, 0);
        }

        /** x.wait(): give up the monitor and sleep until x.signal(). */
        public void await(String who) {
            xCount++;
            waiting.add(who);
            inside = "-";
            box(who + " " + name + ".wait()");
            if (nextCount > 0) next.V();
            else mutex.V();
            xSem.P();
            waiting.remove(who);
            xCount--;
            inside = who;
            box(who + " resumes after " + name + ".wait()");
        }

        /** x.signal(): wake one waiter (if any) and wait on 'next' until it leaves. No waiter: no effect. */
        public void signal(String who) {
            if (xCount > 0) {
                nextCount++;
                nextQueue.add(who);
                inside = "-";
                box(who + " " + name + ".signal() -> hands over, waits on next");
                xSem.V();
                next.P();
                nextQueue.remove(who);
                nextCount--;
                inside = who;
                box(who + " back inside");
            } else {
                box(who + " " + name + ".signal() with no waiter -> no effect");
            }
        }
    }

    private void box(String event) {
        if (!showBox) return;
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-44s [ENTRY: %s] [INSIDE: %s]", event,
                entryQueue.isEmpty() ? "-" : String.join(",", entryQueue), inside));
        for (Condition c : conditions) {
            sb.append(" [").append(c.name).append(": ")
                    .append(c.waiting.isEmpty() ? "-" : String.join(",", c.waiting)).append("]");
        }
        sb.append(" [next: ").append(nextQueue.isEmpty() ? "-" : String.join(",", nextQueue)).append("]");
        synchronized (System.out) {
            System.out.println(sb);
        }
    }

    // ---------- slide example: S1 before S2 using a monitor ----------

    public static void orderingDemo(boolean p2First) {
        Monitor m = new Monitor();
        Condition x = m.newCondition("x");
        boolean[] done = {false};
        Thread p1 = new Thread(() -> m.procedure("P1", () -> {     // F1
            System.out.println("    P1: S1");
            done[0] = true;
            x.signal("P1");
        }), "P1");
        Thread p2 = new Thread(() -> m.procedure("P2", () -> {     // F2
            if (!done[0]) x.await("P2");
            System.out.println("    P2: S2");
        }), "P2");
        Thread first = p2First ? p2 : p1;
        Thread second = p2First ? p1 : p2;
        first.start();
        try {
            Thread.sleep(200);
            second.start();
            p1.join(5000);
            p2.join(5000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
