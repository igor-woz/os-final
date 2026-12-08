package ch6;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 6.13 Monitor that allocates one resource, using conditional wait x.wait(c):
 * when the resource is released, the waiter with the SMALLEST time c gets it.
 * One Condition per waiter so release() can wake exactly that thread.
 */
public class ResourceAllocator {

    private final ReentrantLock lock = new ReentrantLock();
    private boolean busy = false;
    private long arrivals = 0;
    private final PriorityQueue<Waiter> waiters = new PriorityQueue<>(
            (a, b) -> a.time != b.time ? Integer.compare(a.time, b.time) : Long.compare(a.order, b.order));
    private final List<String> grantOrder = Collections.synchronizedList(new ArrayList<>());

    private class Waiter {
        final int time;
        final long order;
        final String name;
        final Condition cond = lock.newCondition();
        boolean chosen = false;

        Waiter(int time, String name) {
            this.time = time;
            this.order = arrivals++;
            this.name = name;
        }
    }

    public void acquire(int time, String who) {
        lock.lock();
        try {
            if (busy) {
                Waiter w = new Waiter(time, who);
                waiters.add(w);
                System.out.println("  " + who + " acquire(" + time + "): busy -> waits.  Queue: " + queue());
                while (!w.chosen) w.cond.awaitUninterruptibly();
            }
            busy = true;
            grantOrder.add(who + "(" + time + ")");
            System.out.println("  " + who + " GETS the resource (time " + time + ")");
        } finally {
            lock.unlock();
        }
    }

    public void release(String who) {
        lock.lock();
        try {
            busy = false;
            Waiter w = waiters.poll();
            System.out.println("  " + who + " release()" + (w == null ? ", nobody waiting" : " -> wake " + w.name
                    + " (smallest time " + w.time + ")"));
            if (w != null) {
                w.chosen = true;
                w.cond.signal();
            }
        } finally {
            lock.unlock();
        }
    }

    private String queue() {
        List<Waiter> copy = new ArrayList<>(waiters);
        copy.sort((a, b) -> a.time != b.time ? Integer.compare(a.time, b.time) : Long.compare(a.order, b.order));
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < copy.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(copy.get(i).name).append(":").append(copy.get(i).time);
        }
        return sb.append("]").toString();
    }

    public static void demo(int[] times) {
        ResourceAllocator r = new ResourceAllocator();
        Thread holder = new Thread(() -> {
            r.acquire(0, "T0");
            sleep(300 + 50L * times.length);          // keep it busy while everyone queues up
            r.release("T0");
        }, "T0");
        holder.start();
        sleep(100);
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < times.length; i++) {
            final int time = times[i];
            final String name = "T" + (i + 1);
            Thread t = new Thread(() -> {
                r.acquire(time, name);
                sleep(30);
                r.release(name);
            }, name);
            ts.add(t);
            t.start();
            sleep(40);                                // arrive in input order
        }
        try {
            holder.join();
            for (Thread t : ts) t.join(10_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println();
        System.out.println("Grant order: " + r.grantOrder);
        System.out.println("Shortest planned time first, not arrival order.");
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
