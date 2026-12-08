package ch5;

import common.Process;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Priority scheduling; processes with the same priority share the CPU round robin. */
public class PriorityRR extends Scheduler {

    private final int q;
    private final TreeMap<Integer, ArrayDeque<Process>> levels = new TreeMap<>();   // smallest key first

    public PriorityRR(List<Process> input, int q) {
        super("Priority + RR q=" + q, input);
        this.q = q;
    }

    @Override
    protected void addReady(Process p) {
        levels.computeIfAbsent(p.priority, k -> new ArrayDeque<>()).addLast(p);
    }

    @Override
    protected boolean hasReady() {
        return highestNonEmpty() != null;
    }

    private Integer highestNonEmpty() {
        for (Map.Entry<Integer, ArrayDeque<Process>> e : levels.entrySet()) {
            if (!e.getValue().isEmpty()) return e.getKey();
        }
        return null;
    }

    @Override
    protected Process pickNext(int time) {
        return levels.get(highestNonEmpty()).pollFirst();
    }

    @Override
    protected boolean shouldPreempt(int time) {
        Integer k = highestNonEmpty();
        if (k != null && k < running.priority) {
            log(time, "priority " + k + " is ready -> preempt " + running.id);
            return true;
        }
        if (sliceUsed >= q) {
            if (k != null && k == running.priority) {
                log(time, running.id + " used q=" + q + ", same-priority peers waiting -> rotate   " + queueSnapshot());
                return true;
            }
            sliceUsed = 0;                                   // alone at its level: fresh quantum
        }
        return false;
    }

    @Override
    protected String queueSnapshot() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, ArrayDeque<Process>> e : levels.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            sb.append("prio").append(e.getKey()).append(": [");
            boolean first = true;
            for (Process p : e.getValue()) {
                if (!first) sb.append(", ");
                sb.append(p.id);
                first = false;
            }
            sb.append("]  ");
        }
        return sb.length() == 0 ? "(empty)" : sb.toString().trim();
    }
}
