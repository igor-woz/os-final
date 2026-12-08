package ch7;

import ch6.BlockingSemaphore;
import common.Watchdog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bounded buffer (producer-consumer) with three semaphores:
 *   mutex = 1   protects the buffer
 *   empty = N   counts empty slots
 *   full  = 0   counts full slots
 * buggyOrder = true makes producers do wait(mutex) BEFORE wait(empty): deadlock when the buffer is full.
 */
public class BoundedBuffer {

    private final Integer[] buffer;
    private final int n;
    private int in = 0;
    private int out = 0;
    private final BlockingSemaphore mutex = new BlockingSemaphore("mutex", 1);
    private final BlockingSemaphore empty;
    private final BlockingSemaphore full = new BlockingSemaphore("full", 0);
    private final boolean buggyOrder;
    private final boolean show;
    final AtomicLong progress = new AtomicLong();
    final List<Integer> consumed = Collections.synchronizedList(new ArrayList<>());

    public BoundedBuffer(int size, boolean buggyOrder, boolean show) {
        this.buffer = new Integer[size];
        this.n = size;
        this.empty = new BlockingSemaphore("empty", size);
        this.buggyOrder = buggyOrder;
        this.show = show;
    }

    public void insert(int item, String who) {
        if (buggyOrder) {
            mutex.P();
            empty.P();             // WRONG ORDER: may sleep while holding mutex
        } else {
            empty.P();             // wait for a free slot
            mutex.P();             // then lock the buffer
        }
        buffer[in] = item;
        in = (in + 1) % n;
        snapshot(who + " put  " + item);   // printed while holding mutex, so it is consistent
        mutex.V();
        full.V();
        progress.incrementAndGet();
    }

    public int remove(String who) {
        full.P();                  // wait for a full slot
        mutex.P();
        int item = buffer[out];
        buffer[out] = null;
        out = (out + 1) % n;
        snapshot(who + " took " + item);
        mutex.V();
        empty.V();
        consumed.add(item);
        progress.incrementAndGet();
        return item;
    }

    private void snapshot(String event) {
        if (!show) return;
        StringBuilder sb = new StringBuilder("[");
        int items = 0;
        for (int i = 0; i < n; i++) {
            if (i > 0) sb.append("|");
            String cell = buffer[i] == null ? "_" : String.valueOf(buffer[i]);
            if (buffer[i] != null) items++;
            sb.append(String.format("%4s", cell));
        }
        sb.append(" ]");
        // 'empty' and 'full' semaphores equal these counts once this step's signal() has run
        System.out.printf("%-14s %s  out=%d in=%d   empty slots=%d full slots=%d%n",
                event, sb, out, in, n - items, items);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Runs producers and consumers, then checks every item was consumed exactly once. */
    public static void demo(int size, int producers, int consumers, int itemsPerProducer,
                            long produceMs, long consumeMs, boolean buggyOrder, boolean show) {
        BoundedBuffer b = new BoundedBuffer(size, buggyOrder, show);
        int total = producers * itemsPerProducer;
        List<Thread> ts = new ArrayList<>();
        for (int p = 1; p <= producers; p++) {
            final int base = p * 100;
            final String name = "P" + p;
            ts.add(new Thread(() -> {
                for (int k = 1; k <= itemsPerProducer; k++) {
                    sleep(produceMs);
                    b.insert(base + k, name);      // items 101, 102... from P1; 201... from P2
                }
            }, name));
        }
        for (int c = 1; c <= consumers; c++) {
            final int count = total / consumers + (c <= total % consumers ? 1 : 0);
            final String name = "C" + c;
            ts.add(new Thread(() -> {
                for (int k = 0; k < count; k++) {
                    b.remove(name);
                    sleep(consumeMs);
                }
            }, name));
        }
        for (Thread t : ts) t.setDaemon(true);
        Watchdog dog = new Watchdog(2000, b.progress::get, () -> {
            System.out.println("    " + b.mutex.state());
            System.out.println("    " + b.empty.state());
            System.out.println("    " + b.full.state());
            if (buggyOrder) {
                System.out.println("    A producer holds mutex while sleeping on empty (buffer full);");
                System.out.println("    consumers sleep on mutex, so no one can ever free a slot.");
            }
        });
        System.out.printf("Buffer size %d, %d producer(s) x %d items, %d consumer(s)%s%n",
                size, producers, itemsPerProducer, consumers, buggyOrder ? ", WRONG wait order in producers" : "");
        dog.start();
        for (Thread t : ts) t.start();
        boolean finished = true;
        try {
            for (Thread t : ts) {
                t.join(Math.max(5000, (produceMs + consumeMs) * total * 2));
                if (t.isAlive()) finished = false;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (finished) {
            dog.stopWatching();
            Set<Integer> unique = new HashSet<>(b.consumed);
            System.out.println();
            System.out.println("Consumed " + b.consumed.size() + " items, " + unique.size() + " distinct, expected " + total
                    + (unique.size() == total && b.consumed.size() == total ? "   OK: nothing lost or duplicated" : "   PROBLEM"));
        } else {
            try {
                dog.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
