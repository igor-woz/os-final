package ch5;

import common.Process;

import java.util.Comparator;
import java.util.List;

/**
 * Priority scheduling (smaller number = higher priority).
 * preemptive = true  -> a higher-priority arrival takes the CPU at once
 * ageInterval > 0    -> every ageInterval ticks, each waiting process gains 1 priority level
 */
public class PriorityScheduler extends Scheduler {

    private final boolean preemptive;
    private final int ageInterval;

    public PriorityScheduler(List<Process> input, boolean preemptive, int ageInterval) {
        super("Priority" + (preemptive ? " (preemptive)" : " (nonpreemptive)")
                + (ageInterval > 0 ? " + aging every " + ageInterval : ""), input);
        this.preemptive = preemptive;
        this.ageInterval = ageInterval;
    }

    @Override
    protected Process pickNext(int time) {
        return removeBest(Comparator.<Process>comparingInt(p -> p.priority)
                .thenComparingInt(p -> p.arrival));
    }

    @Override
    protected boolean shouldPreempt(int time) {
        if (!preemptive) return false;
        for (Process p : ready) {
            if (p.priority < running.priority) {
                log(time, p.id + " (prio " + p.priority + ") preempts " + running.id
                        + " (prio " + running.priority + ")");
                return true;
            }
        }
        return false;
    }

    @Override
    protected void beforeTick(int time) {
        if (ageInterval <= 0 || time == 0 || time % ageInterval != 0) return;
        for (Process p : ready) {
            if (p.priority > 0) {
                p.priority--;
                log(time, p.id + " aged to priority " + p.priority);
            }
        }
    }
}
