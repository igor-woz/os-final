package ch6;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 6.9 Atomic variables: increment() built from compare_and_swap, with no lock.
 *   do { temp = *v; } while (temp != compare_and_swap(v, temp, temp + 1));
 */
public final class AtomicCounterDemo {

    private AtomicCounterDemo() {
    }

    static class CASCounter {
        final AtomicInteger value = new AtomicInteger(0);
        final AtomicLong retries = new AtomicLong(0);

        void increment() {
            while (true) {
                int temp = value.get();
                if (value.compareAndExchange(temp, temp + 1) == temp) return;   // nobody interfered
                retries.incrementAndGet();                                       // someone did: retry
            }
        }
    }

    static int plain = 0;   // unprotected counter, for comparison

    public static void run(int threads, int increments) {
        CASCounter c = new CASCounter();
        plain = 0;
        Thread[] ts = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            ts[i] = new Thread(() -> {
                for (int k = 0; k < increments; k++) {
                    c.increment();
                    plain++;                  // read-modify-write: can lose updates
                }
            });
        }
        long t0 = System.nanoTime();
        for (Thread t : ts) t.start();
        for (Thread t : ts) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        long expected = (long) threads * increments;
        System.out.println(threads + " threads x " + increments + " increments = " + expected + " expected");
        System.out.println("CAS increment() : " + c.value.get() + (c.value.get() == expected ? "   OK" : "   WRONG"));
        System.out.println("plain count++   : " + plain + (plain == expected ? "   (got lucky)" : "   LOST " + (expected - plain)));
        System.out.println("CAS retries     : " + c.retries.get() + "   (times another thread changed the value first)");
        System.out.println("time            : " + ms + " ms");
    }
}
