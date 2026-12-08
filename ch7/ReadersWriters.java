package ch7;

import ch6.BlockingSemaphore;
import common.TablePrinter;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * First readers-writers problem (readers have priority):
 *   writer: wait(rw_mutex); write; signal(rw_mutex)
 *   reader: wait(mutex); read_count++; if (read_count == 1) wait(rw_mutex); signal(mutex)
 *           read
 *           wait(mutex); read_count--; if (read_count == 0) signal(rw_mutex); signal(mutex)
 * Writers can starve while readers keep arriving. Option: Java's fair ReentrantReadWriteLock for comparison.
 */
public class ReadersWriters {

    interface RWLock {
        void startRead(String who);
        void endRead(String who);
        void startWrite(String who);
        void endWrite(String who);
        String name();
    }

    /** The textbook semaphore solution. */
    static class SemaphoreRW implements RWLock {
        private final BlockingSemaphore rwMutex = new BlockingSemaphore("rw_mutex", 1);
        private final BlockingSemaphore mutex = new BlockingSemaphore("mutex", 1);
        private int readCount = 0;

        public void startRead(String who) {
            mutex.P();
            readCount++;
            if (readCount == 1) rwMutex.P();    // first reader locks out writers
            mutex.V();
        }

        public void endRead(String who) {
            mutex.P();
            readCount--;
            if (readCount == 0) rwMutex.V();    // last reader lets writers in
            mutex.V();
        }

        public void startWrite(String who) {
            rwMutex.P();
        }

        public void endWrite(String who) {
            rwMutex.V();
        }

        public String name() {
            return "Semaphores (first readers-writers: readers preferred)";
        }
    }

    /** Java's library lock in fair mode: arrival order, so writers do not starve. */
    static class FairRW implements RWLock {
        private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock(true);

        public void startRead(String who) {
            lock.readLock().lock();
        }

        public void endRead(String who) {
            lock.readLock().unlock();
        }

        public void startWrite(String who) {
            lock.writeLock().lock();
        }

        public void endWrite(String who) {
            lock.writeLock().unlock();
        }

        public String name() {
            return "ReentrantReadWriteLock(fair = true)";
        }
    }

    private final RWLock lock;
    private final Set<String> reading = ConcurrentHashMap.newKeySet();
    private final Set<String> writing = ConcurrentHashMap.newKeySet();
    private final Set<String> waitingWriters = ConcurrentHashMap.newKeySet();
    private final AtomicInteger violations = new AtomicInteger();
    private final boolean show;

    ReadersWriters(RWLock lock, boolean show) {
        this.lock = lock;
        this.show = show;
    }

    private synchronized void event(String e) {
        if (writing.size() > 1 || (!writing.isEmpty() && !reading.isEmpty())) {
            violations.incrementAndGet();
            e += "   <- VIOLATION";
        }
        if (show) {
            System.out.printf("%-16s READING: %-20s WRITING: %-4s waiting writers: %s%n", e,
                    reading.isEmpty() ? "-" : String.join(" ", new java.util.TreeSet<>(reading)),
                    writing.isEmpty() ? "-" : String.join(" ", writing),
                    waitingWriters.isEmpty() ? "-" : String.join(" ", new java.util.TreeSet<>(waitingWriters)));
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void demo(boolean fair, int readers, int writers, int rounds,
                            long readMs, long writeMs, long readerGapMs, boolean show) {
        ReadersWriters rw = new ReadersWriters(fair ? new FairRW() : new SemaphoreRW(), show);
        List<Thread> ts = new ArrayList<>();
        long[][] writerWaits = new long[writers][rounds];
        for (int r = 1; r <= readers; r++) {
            final String name = "R" + r;
            final long offset = r * readMs / Math.max(1, readers);   // stagger so reads overlap
            ts.add(new Thread(() -> {
                sleep(offset);
                for (int k = 0; k < rounds * 3; k++) {
                    rw.lock.startRead(name);
                    rw.reading.add(name);
                    rw.event(name + " starts read");
                    sleep(readMs);
                    rw.reading.remove(name);
                    rw.event(name + " ends read");
                    rw.lock.endRead(name);
                    sleep(readerGapMs);
                }
            }, name));
        }
        for (int w = 1; w <= writers; w++) {
            final String name = "W" + w;
            final int idx = w - 1;
            ts.add(new Thread(() -> {
                sleep(readMs / 2 + 10L * idx);
                for (int k = 0; k < rounds; k++) {
                    rw.waitingWriters.add(name);
                    rw.event(name + " wants write");
                    long t0 = System.nanoTime();
                    rw.lock.startWrite(name);
                    writerWaits[idx][k] = (System.nanoTime() - t0) / 1_000_000;
                    rw.waitingWriters.remove(name);
                    rw.writing.add(name);
                    rw.event(name + " starts write");
                    sleep(writeMs);
                    rw.writing.remove(name);
                    rw.event(name + " ends write");
                    rw.lock.endWrite(name);
                    sleep(readMs);
                }
            }, name));
        }
        System.out.println("Using: " + rw.lock.name());
        for (Thread t : ts) t.start();
        for (Thread t : ts) {
            try {
                t.join(120_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        System.out.println();
        System.out.println("Violations (writer together with anyone): " + rw.violations.get());
        TablePrinter t = new TablePrinter("Writer", "Wait per write (ms)", "Longest wait (ms)").alignRight(2);
        for (int w = 0; w < writers; w++) {
            StringBuilder sb = new StringBuilder();
            long max = 0;
            for (long v : writerWaits[w]) {
                sb.append(v).append(' ');
                max = Math.max(max, v);
            }
            t.addRow("W" + (w + 1), sb.toString().trim(), max);
        }
        t.print();
        System.out.println(fair ? "Fair lock: a writer waits only for the readers already inside."
                : "Readers preferred: while readers overlap, read_count never drops to 0, so writers wait (starvation).");
    }
}
