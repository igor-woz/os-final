package ch6;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * Semaphore with no busy waiting (slide "Implementation with no Busy waiting"):
 *   wait:   value--; if (value < 0) { add this process to list; block(); }
 *   signal: value++; if (value <= 0) { remove a process P from list; wakeup(P); }
 * A negative value = the number of blocked threads.
 */
public class BlockingSemaphore implements MySemaphore {

    private final String name;
    private int value;
    private final ArrayDeque<Thread> list = new ArrayDeque<>();
    private final Set<Thread> woken = new HashSet<>();   // threads chosen by V() to continue
    private boolean verbose = false;

    public BlockingSemaphore(String name, int initial) {
        this.name = name;
        this.value = initial;
    }

    public BlockingSemaphore verbose(boolean on) {
        verbose = on;
        return this;
    }

    @Override
    public synchronized void P() {
        value--;
        Thread me = Thread.currentThread();
        if (value < 0) {
            list.addLast(me);
            show(me.getName() + " wait()   BLOCK");
            // Object.wait() releases this object's monitor while sleeping.
            // It can return without notify ("spurious wake-up"), so it sits in a loop.
            while (!woken.contains(me)) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    list.remove(me);
                    value++;
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(me.getName() + " interrupted while blocked on " + name);
                }
            }
            woken.remove(me);
            show(me.getName() + " resumes");
        } else {
            show(me.getName() + " wait()   continues");
        }
    }

    @Override
    public synchronized void V() {
        value++;
        if (value <= 0) {
            Thread p = list.pollFirst();
            woken.add(p);
            show(Thread.currentThread().getName() + " signal() WAKEUP " + p.getName());
            notifyAll();            // every sleeper wakes; only p finds itself in 'woken'
        } else {
            show(Thread.currentThread().getName() + " signal()");
        }
    }

    @Override
    public synchronized int value() {
        return value;
    }

    public synchronized String state() {
        StringBuilder q = new StringBuilder("[");
        boolean first = true;
        for (Thread t : list) {
            if (!first) q.append(", ");
            q.append(t.getName());
            first = false;
        }
        return name + ": value=" + value + " queue=" + q + "]";
    }

    private void show(String event) {
        if (verbose) System.out.printf("  %-28s %s%n", event, state());
    }
}
