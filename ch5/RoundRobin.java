package ch5;

import common.Process;

import java.util.List;

/** Round Robin with time quantum q. */
public class RoundRobin extends Scheduler {

    private final int q;

    public RoundRobin(List<Process> input, int q) {
        super("RR q=" + q, input);
        if (q <= 0) throw new IllegalArgumentException("q must be > 0");
        this.q = q;
    }

    @Override
    protected Process pickNext(int time) {
        return ready.remove(0);
    }

    @Override
    protected boolean shouldPreempt(int time) {
        if (sliceUsed < q) return false;
        if (ready.isEmpty()) {
            sliceUsed = 0;                                    // alone: timer fires, fresh quantum
            return false;
        }
        log(time, running.id + " used its quantum (" + q + ") -> back of queue, queue was " + queueSnapshot());
        return true;
    }
}
