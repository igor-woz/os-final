package ch5;

import common.Process;

import java.util.Comparator;
import java.util.List;

/** Shortest-Job-First, nonpreemptive: pick the smallest burst; never preempt. */
public class SJF extends Scheduler {

    public SJF(List<Process> input) {
        super("SJF (nonpreemptive)", input);
    }

    @Override
    protected Process pickNext(int time) {
        return removeBest(Comparator.<Process>comparingInt(p -> p.burst)
                .thenComparingInt(p -> p.arrival));
    }
}
