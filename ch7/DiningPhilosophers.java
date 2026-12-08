package ch7;

import ch6.BlockingSemaphore;
import common.Bars;
import common.Watchdog;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Dining philosophers, four versions:
 *   A  each chopstick is a semaphore; pick left then right  -> can DEADLOCK
 *   B  as A, plus a 'seats' semaphore: at most n-1 sit at once
 *   C  asymmetric: odd philosophers pick left first, even pick right first
 *   D  monitor with states THINKING / HUNGRY / EATING (pick both or none)
 */
public final class DiningPhilosophers {

    private DiningPhilosophers() {
    }

    enum State { THINKING, HUNGRY, EATING }

    abstract static class Table {
        final int n;
        final State[] state;
        final int[] eats;
        final String[] holding;          // for the picture: which chopsticks each one holds
        final AtomicLong progress = new AtomicLong();
        boolean show = true;
        int violations = 0;

        Table(int n) {
            this.n = n;
            state = new State[n];
            eats = new int[n];
            holding = new String[n];
            for (int i = 0; i < n; i++) {
                state[i] = State.THINKING;
                holding[i] = "";
            }
        }

        int left(int i) {
            return i;
        }

        int right(int i) {
            return (i + 1) % n;
        }

        abstract void pickup(int i);

        abstract void putdown(int i);

        abstract String name();

        synchronized void picture(String event) {
            for (int i = 0; i < n; i++) {
                if (state[i] == State.EATING && state[(i + 1) % n] == State.EATING) {
                    violations++;
                    event += "  <- NEIGHBOURS BOTH EATING";
                }
            }
            if (!show) return;
            StringBuilder sb = new StringBuilder(String.format("%-22s", event));
            for (int i = 0; i < n; i++) sb.append(" P").append(i).append("(").append(state[i].name().charAt(0)).append(")");
            sb.append("   held:");
            for (int i = 0; i < n; i++) if (!holding[i].isEmpty()) sb.append(" P").append(i).append("[").append(holding[i]).append("]");
            System.out.println(sb);
        }
    }

    /** Version A: chopstick semaphores, everyone picks left then right. */
    static class NaiveTable extends Table {
        final BlockingSemaphore[] chopstick;
        final long gapMs;

        NaiveTable(int n, long gapMs) {
            super(n);
            this.gapMs = gapMs;
            chopstick = new BlockingSemaphore[n];
            for (int i = 0; i < n; i++) chopstick[i] = new BlockingSemaphore("c" + i, 1);
        }

        int first(int i) {
            return left(i);
        }

        int second(int i) {
            return right(i);
        }

        void pickup(int i) {
            state[i] = State.HUNGRY;
            picture("P" + i + " hungry");
            chopstick[first(i)].P();
            holding[i] = String.valueOf(first(i));
            picture("P" + i + " took c" + first(i));
            sleep(gapMs);                                   // makes the deadlock likely
            chopstick[second(i)].P();
            holding[i] = first(i) + "," + second(i);
            state[i] = State.EATING;
        }

        void putdown(int i) {
            state[i] = State.THINKING;
            holding[i] = "";
            chopstick[first(i)].V();
            chopstick[second(i)].V();
        }

        String name() {
            return "A: chopstick semaphores, left then right";
        }
    }

    /** Version B: at most n-1 philosophers at the table. */
    static class SeatLimitTable extends NaiveTable {
        final BlockingSemaphore seats;

        SeatLimitTable(int n, long gapMs) {
            super(n, gapMs);
            seats = new BlockingSemaphore("seats", n - 1);
        }

        @Override
        void pickup(int i) {
            seats.P();
            super.pickup(i);
        }

        @Override
        void putdown(int i) {
            super.putdown(i);
            seats.V();
        }

        @Override
        String name() {
            return "B: at most n-1 seated";
        }
    }

    /** Version C: odd picks left first, even picks right first. */
    static class AsymmetricTable extends NaiveTable {
        AsymmetricTable(int n, long gapMs) {
            super(n, gapMs);
        }

        @Override
        int first(int i) {
            return i % 2 == 1 ? left(i) : right(i);
        }

        @Override
        int second(int i) {
            return i % 2 == 1 ? right(i) : left(i);
        }

        @Override
        String name() {
            return "C: asymmetric (odd left-first, even right-first)";
        }
    }

    /** Version D: the textbook monitor. A philosopher eats only if neither neighbour is eating. */
    static class MonitorTable extends Table {
        final ReentrantLock lock = new ReentrantLock();
        final Condition[] self;

        MonitorTable(int n) {
            super(n);
            self = new Condition[n];
            for (int i = 0; i < n; i++) self[i] = lock.newCondition();
        }

        void test(int i) {
            if (state[(i + n - 1) % n] != State.EATING && state[i] == State.HUNGRY
                    && state[(i + 1) % n] != State.EATING) {
                state[i] = State.EATING;
                holding[i] = left(i) + "," + right(i);
                self[i].signal();
            }
        }

        void pickup(int i) {
            lock.lock();
            try {
                state[i] = State.HUNGRY;
                picture("P" + i + " hungry");
                test(i);
                while (state[i] != State.EATING) self[i].awaitUninterruptibly();   // while, not if
            } finally {
                lock.unlock();
            }
        }

        void putdown(int i) {
            lock.lock();
            try {
                state[i] = State.THINKING;
                holding[i] = "";
                test((i + n - 1) % n);      // left neighbour may eat now
                test((i + 1) % n);          // right neighbour may eat now
            } finally {
                lock.unlock();
            }
        }

        String name() {
            return "D: monitor (pick up both or none)";
        }
    }

    static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void demo(char version, int n, int meals, long thinkMs, long eatMs, long gapMs, boolean show) {
        Table t;
        switch (version) {
            case 'A': t = new NaiveTable(n, gapMs); break;
            case 'B': t = new SeatLimitTable(n, gapMs); break;
            case 'C': t = new AsymmetricTable(n, gapMs); break;
            default: t = new MonitorTable(n); break;
        }
        t.show = show;
        System.out.println("Version " + t.name() + ", " + n + " philosophers, " + meals + " meals each");
        System.out.println("States: T = thinking, H = hungry, E = eating");
        List<Thread> ts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int id = i;
            Thread th = new Thread(() -> {
                for (int m = 0; m < meals; m++) {
                    sleep(thinkMs);
                    t.pickup(id);
                    t.eats[id]++;
                    t.picture("P" + id + " EATS");
                    t.progress.incrementAndGet();
                    sleep(eatMs);
                    t.putdown(id);
                    t.picture("P" + id + " done");
                }
            }, "P" + i);
            th.setDaemon(true);
            ts.add(th);
        }
        Watchdog dog = new Watchdog(2000, t.progress::get, () -> {
            StringBuilder sb = new StringBuilder("    Circular wait:");
            for (int i = 0; i < n; i++) sb.append(" P").append(i).append(" holds [").append(t.holding[i]).append("]");
            System.out.println(sb);
            System.out.println("    Each holds one chopstick and waits for the next one: DEADLOCK.");
        });
        dog.start();
        for (Thread th : ts) th.start();
        boolean finished = true;
        for (Thread th : ts) {
            try {
                th.join((thinkMs + eatMs + gapMs + 50) * meals * n + 5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (th.isAlive()) finished = false;
        }
        if (finished) {
            dog.stopWatching();
        } else {
            try {
                dog.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        System.out.println();
        System.out.println(finished ? "Everyone finished." : "Did not finish (deadlocked).");
        System.out.println("Neighbours eating at the same time: " + t.violations);
        String[] labels = new String[n];
        int[] eats = new int[n];
        for (int i = 0; i < n; i++) {
            labels[i] = "P" + i;
            eats[i] = t.eats[i];
        }
        System.out.println("Meals eaten:");
        Bars.print(labels, eats);
    }
}
