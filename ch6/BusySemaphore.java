package ch6;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Slide definition with busy waiting:
 *   wait(S)   { while (S <= 0) ; S--; }
 *   signal(S) { S++; }
 * The test "S > 0" and the decrement must happen as ONE atomic step, done here with CAS.
 */
public class BusySemaphore implements MySemaphore {

    private final AtomicInteger s;
    private final AtomicInteger spins = new AtomicInteger();

    public BusySemaphore(int initial) {
        s = new AtomicInteger(initial);
    }

    @Override
    public void P() {
        while (true) {
            int v = s.get();
            if (v > 0 && s.compareAndSet(v, v - 1)) return;
            spins.incrementAndGet();
            Thread.onSpinWait();
        }
    }

    @Override
    public void V() {
        s.incrementAndGet();
    }

    @Override
    public int value() {
        return s.get();
    }

    public int spins() {
        return spins.get();
    }
}
