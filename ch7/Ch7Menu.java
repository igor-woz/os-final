package ch7;

import common.Input;

/** Chapter 7 menu: classic synchronization problems (textbook Section 6.6, 8th ed.). */
public final class Ch7Menu {

    private final Input in;

    public Ch7Menu(Input in) {
        this.in = in;
    }

    public void run() {
        while (true) {
            int c = in.menu("Chapter 7: Classic Synchronization Problems",
                    "Bounded buffer (producer-consumer)",
                    "Bounded buffer with the WRONG wait order (deadlock)",
                    "Readers-writers (first problem: readers preferred)",
                    "Readers-writers with a fair lock (comparison)",
                    "Dining philosophers A: chopstick semaphores (deadlock)",
                    "Dining philosophers B: at most n-1 seated",
                    "Dining philosophers C: asymmetric pick-up order",
                    "Dining philosophers D: monitor");
            if (c == 0) return;
            try {
                switch (c) {
                    case 1: buffer(false); break;
                    case 2: buffer(true); break;
                    case 3: readersWriters(false); break;
                    case 4: readersWriters(true); break;
                    case 5: dining('A'); break;
                    case 6: dining('B'); break;
                    case 7: dining('C'); break;
                    case 8: dining('D'); break;
                    default: break;
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Input problem: " + e.getMessage());
            }
            in.pause();
        }
    }

    private void buffer(boolean buggy) {
        int size = in.readInt("Buffer size", 5, 1, 50);
        int prod = in.readInt("Producers", buggy ? 1 : 1, 1, 10);
        int cons = in.readInt("Consumers", 1, 1, 10);
        int items = in.readInt("Items per producer", buggy ? 10 : 10, 1, 1000);
        long pMs = in.readInt("Producer delay per item (ms)", buggy ? 0 : 20, 0, 5000);
        long cMs = in.readInt("Consumer delay per item (ms)", buggy ? 100 : 80, 0, 5000);
        System.out.println(pMs < cMs ? "Fast producer: the buffer fills and producers block on 'empty'."
                : "Fast consumer: the buffer drains and consumers block on 'full'.");
        BoundedBuffer.demo(size, prod, cons, items, pMs, cMs, buggy, in.yesNo("Show the buffer after every step", true));
    }

    private void readersWriters(boolean fair) {
        int r = in.readInt("Readers", 4, 1, 20);
        int w = in.readInt("Writers", 1, 1, 10);
        int rounds = in.readInt("Writes per writer", 2, 1, 50);
        long readMs = in.readInt("Read time (ms)", 100, 1, 5000);
        long writeMs = in.readInt("Write time (ms)", 50, 1, 5000);
        long gap = in.readInt("Reader pause between reads (ms)", 10, 0, 5000);
        ReadersWriters.demo(fair, r, w, rounds, readMs, writeMs, gap, in.yesNo("Show every event", true));
    }

    private void dining(char v) {
        int n = in.readInt("Philosophers", 5, 2, 20);
        int meals = in.readInt("Meals each", v == 'A' ? 3 : 3, 1, 1000);
        long think = in.readInt("Thinking time (ms)", 10, 0, 5000);
        long eat = in.readInt("Eating time (ms)", 30, 0, 5000);
        long gap = v == 'D' ? 0 : in.readInt("Pause between first and second chopstick (ms)", 50, 0, 5000);
        DiningPhilosophers.demo(v, n, meals, think, eat, gap, in.yesNo("Show every event", true));
    }
}
