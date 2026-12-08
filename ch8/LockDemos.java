package ch8;

import common.Watchdog;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/** Deadlock with two locks, and prevention by lock ordering (breaking circular wait). */
public final class LockDemos {

    private LockDemos() {
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** T1 locks L1 then L2, T2 locks L2 then L1. */
    public static void deadlock(long gapMs) {
        ReentrantLock l1 = new ReentrantLock();
        ReentrantLock l2 = new ReentrantLock();
        Map<String, String> holds = new ConcurrentHashMap<>();
        Map<String, String> wants = new ConcurrentHashMap<>();
        AtomicLong progress = new AtomicLong();
        Thread t1 = new Thread(() -> twoLocks("T1", l1, "L1", l2, "L2", gapMs, holds, wants, progress), "T1");
        Thread t2 = new Thread(() -> twoLocks("T2", l2, "L2", l1, "L1", gapMs, holds, wants, progress), "T2");
        t1.setDaemon(true);
        t2.setDaemon(true);
        Watchdog dog = new Watchdog(2000, progress::get, () -> {
            for (String t : new String[]{"T1", "T2"})
                System.out.println("    " + t + " holds " + holds.getOrDefault(t, "-") + "  waiting for " + wants.getOrDefault(t, "-"));
            System.out.println("    Mutual exclusion : a ReentrantLock has one owner at a time");
            System.out.println("    Hold and wait    : each thread holds one lock while waiting for the other");
            System.out.println("    No preemption    : Java never takes a lock away from its owner");
            System.out.println("    Circular wait    : T1 -> L2 (held by T2) -> T2 -> L1 (held by T1) -> T1");
        });
        dog.start();
        t1.start();
        t2.start();
        try {
            dog.join(6000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!dog.hasFired()) System.out.println("Both finished (the timing avoided the deadlock this time).");
    }

    private static void twoLocks(String me, ReentrantLock a, String an, ReentrantLock b, String bn, long gap,
                                 Map<String, String> holds, Map<String, String> wants, AtomicLong progress) {
        a.lock();
        holds.put(me, an);
        System.out.println("  " + me + " locked " + an);
        progress.incrementAndGet();
        sleep(gap);
        wants.put(me, bn);
        System.out.println("  " + me + " tries " + bn + " ...");
        b.lock();
        wants.remove(me);
        System.out.println("  " + me + " locked " + bn);
        progress.incrementAndGet();
        b.unlock();
        a.unlock();
    }

    // ---------- prevention: lock ordering ----------

    /** A lock with a number. A thread must lock in increasing order, or it gets an error. */
    public static class OrderedLock {
        final int id;
        final ReentrantLock lock = new ReentrantLock();
        private static final ThreadLocal<Deque<Integer>> HELD = ThreadLocal.withInitial(ArrayDeque::new);

        public OrderedLock(int id) {
            this.id = id;
        }

        public void lock() {
            Deque<Integer> held = HELD.get();
            if (!held.isEmpty() && id < held.peek())
                throw new IllegalStateException("ORDER VIOLATION: tried lock " + id + " while holding " + held.peek());
            lock.lock();
            held.push(id);
        }

        public void unlock() {
            lock.unlock();
            HELD.get().remove(id);
        }

        /** Locks all of them in increasing id order. */
        public static void acquireAll(OrderedLock... ls) {
            OrderedLock[] sorted = ls.clone();
            java.util.Arrays.sort(sorted, (x, y) -> Integer.compare(x.id, y.id));
            for (OrderedLock l : sorted) l.lock();
        }
    }

    public static void ordering(int rounds) {
        OrderedLock first = new OrderedLock(1);
        OrderedLock second = new OrderedLock(5);
        AtomicLong done = new AtomicLong();
        Runnable job = () -> {
            for (int k = 0; k < rounds; k++) {
                OrderedLock.acquireAll(second, first);    // asked in "wrong" order; acquireAll sorts them
                done.incrementAndGet();
                second.unlock();
                first.unlock();
            }
        };
        Thread a = new Thread(job, "thread_one");
        Thread b = new Thread(job, "thread_two");
        a.start();
        b.start();
        try {
            a.join(20_000);
            b.join(20_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println("first_mutex = 1, second_mutex = 5. Both threads always lock 1 before 5.");
        System.out.println("Completed " + done.get() + " of " + 2L * rounds + " lock-both rounds with no deadlock.");
        System.out.println();
        System.out.println("Now a thread breaks the rule (locks 5, then 1):");
        try {
            second.lock();
            try {
                first.lock();
                first.unlock();
            } finally {
                second.unlock();
            }
        } catch (IllegalStateException e) {
            System.out.println("  " + e.getMessage() + "  <- caught before it could deadlock");
        }
    }
}
