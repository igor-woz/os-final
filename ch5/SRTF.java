package ch5;

import common.Process;

import java.util.Comparator;
import java.util.List;

/** Shortest-Remaining-Time-First (preemptive SJF). */
public class SRTF extends Scheduler {

    public SRTF(List<Process> input) {
        super("SRTF (preemptive SJF)", input);
    }

    @Override
    protected Process pickNext(int time) {
        return removeBest(Comparator.<Process>comparingInt(p -> p.remaining)
                .thenComparingInt(p -> p.arrival));
    }

    @Override
    protected boolean shouldPreempt(int time) {
        for (Process p : ready) {
            if (p.remaining < running.remaining) {          // strictly shorter: preempt
                log(time, p.id + " needs " + p.remaining + " < " + running.id + " remaining "
                        + running.remaining + " -> PREEMPT " + running.id);
                return true;
            }
        }
        return false;
    }
}
