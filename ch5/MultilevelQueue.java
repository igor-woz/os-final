package ch5;

import common.GanttChart;
import common.Process;

import java.util.ArrayDeque;
import java.util.List;

/**
 * Multilevel Queue: each process is permanently assigned to one queue.
 * Here the process's 'priority' field is its queue number (0 = top queue).
 *
 * Mode FIXED_PRIORITY: always serve the highest non-empty queue (lower queues can starve).
 * Mode TIME_SLICE:     in every 10-tick window, queue i owns shares[i] ticks
 *                      (if the owner has no work, the tick is lent to another queue).
 */
public class MultilevelQueue extends Scheduler {

    public enum Mode { FIXED_PRIORITY, TIME_SLICE }

    private final int[] quantum;          // per queue; Integer.MAX_VALUE = FCFS
    private final Mode mode;
    private final int[] shares;           // ticks per 10-tick window (TIME_SLICE only)
    private final ArrayDeque<Process>[] queues;
    private final int[] ticksPerQueue;
    private int runLevel = -1;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public MultilevelQueue(List<Process> input, int[] quantum, Mode mode, int[] shares) {
        super("Multilevel Queue (" + mode + ")", input);
        this.quantum = quantum;
        this.mode = mode;
        this.shares = shares;
        this.queues = new ArrayDeque[quantum.length];
        for (int i = 0; i < queues.length; i++) queues[i] = new ArrayDeque<>();
        this.ticksPerQueue = new int[quantum.length];
        if (mode == Mode.TIME_SLICE) {
            int sum = 0;
            for (int s : shares) sum += s;
            if (shares.length != quantum.length || sum != 10)
                throw new IllegalArgumentException("Need one share per queue, adding up to 10");
        }
    }

    private int queueOf(Process p) {
        return Math.max(0, Math.min(queues.length - 1, p.priority));
    }

    private boolean nonEmpty(int i) {
        return !queues[i].isEmpty() || (running != null && runLevel == i);
    }

    private int lowestNonEmpty() {
        for (int i = 0; i < queues.length; i++) if (nonEmpty(i)) return i;
        return -1;
    }

    private int chooseLevel(int time) {
        if (mode == Mode.FIXED_PRIORITY) return lowestNonEmpty();
        int slot = time % 10, acc = 0, owner = 0;
        for (int i = 0; i < shares.length; i++) {
            acc += shares[i];
            if (slot < acc) {
                owner = i;
                break;
            }
        }
        return nonEmpty(owner) ? owner : lowestNonEmpty();
    }

    @Override
    public Scheduler run() {
        int time = 0, next = 0, done = 0;
        running = null;
        while (done < procs.size()) {
            while (next < procs.size() && procs.get(next).arrival == time) {
                Process p = procs.get(next++);
                queues[queueOf(p)].addLast(p);
                log(time, p.id + " arrives -> Q" + queueOf(p) + " (fixed for life)");
            }
            int want = chooseLevel(time);
            if (running != null) {
                if (want != -1 && want != runLevel) {
                    log(time, "Q" + want + " gets the CPU -> " + running.id + " (Q" + runLevel + ") waits");
                    queues[runLevel].addFirst(running);       // keeps its place in its own queue
                    running = null;
                } else if (sliceUsed >= quantum[runLevel] && !queues[runLevel].isEmpty()) {
                    log(time, running.id + " used q=" + quantum[runLevel] + " in Q" + runLevel + " -> back of Q" + runLevel);
                    queues[runLevel].addLast(running);
                    running = null;
                } else if (sliceUsed >= quantum[runLevel]) {
                    sliceUsed = 0;
                }
            }
            if (running == null && want != -1) {
                running = queues[want].pollFirst();
                runLevel = want;
                sliceUsed = 0;
                if (running.start == -1) running.start = time;
            }
            if (running == null) {
                gantt.add(GanttChart.IDLE, time, time + 1);
            } else {
                gantt.add(running.id + "(Q" + runLevel + ")", time, time + 1);
                running.remaining--;
                sliceUsed++;
                ticksPerQueue[runLevel]++;
                if (running.remaining == 0) {
                    running.finish = time + 1;
                    log(time + 1, running.id + " finishes");
                    running = null;
                    done++;
                }
            }
            time++;
        }
        return this;
    }

    @Override
    protected Process pickNext(int time) {
        throw new UnsupportedOperationException("run() is overridden");
    }

    @Override
    public void printResults() {
        super.printResults();
        StringBuilder sb = new StringBuilder("CPU ticks per queue:");
        for (int i = 0; i < ticksPerQueue.length; i++) sb.append("  Q").append(i).append("=").append(ticksPerQueue[i]);
        System.out.println(sb);
    }
}
