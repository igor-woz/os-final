package ch5;

import common.GanttChart;
import common.Process;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Multilevel Feedback Queue (slide example: Q0 = RR q=8, Q1 = RR q=16, Q2 = FCFS).
 * - every new process starts in Q0
 * - using its whole quantum at a level without finishing -> demoted one level
 *   (time used before being preempted by a higher queue still counts)
 * - optional aging: waiting longer than ageLimit -> promoted one level
 * - a higher queue with work preempts a lower one
 */
public class MLFQ extends Scheduler {

    public static final int FCFS = Integer.MAX_VALUE;

    private final int[] quanta;
    private final int ageLimit;
    private final ArrayDeque<Process>[] levels;
    private final Map<Process, Integer> level = new HashMap<>();
    private final Map<Process, Integer> waitedSince = new HashMap<>();
    private final Map<Process, Integer> usedAtLevel = new HashMap<>();   // survives preemption

    @SuppressWarnings({"unchecked", "rawtypes"})
    public MLFQ(List<Process> input, int[] quanta, int ageLimit) {
        super("MLFQ", input);
        this.quanta = quanta;
        this.ageLimit = ageLimit;
        this.levels = new ArrayDeque[quanta.length];
        for (int i = 0; i < quanta.length; i++) levels[i] = new ArrayDeque<>();
    }

    private void enqueue(Process p, int lvl, int time) {
        Integer old = level.get(p);
        if (old == null || old != lvl) usedAtLevel.put(p, 0);   // new level: new allotment
        level.put(p, lvl);
        levels[lvl].addLast(p);
        waitedSince.put(p, time);
    }

    private int highestNonEmpty() {
        for (int i = 0; i < levels.length; i++) if (!levels[i].isEmpty()) return i;
        return -1;
    }

    private void promoteAged(int time) {
        if (ageLimit <= 0) return;
        for (int i = 1; i < levels.length; i++) {
            for (Process p : levels[i].toArray(new Process[0])) {
                if (time - waitedSince.get(p) > ageLimit) {
                    levels[i].remove(p);
                    enqueue(p, i - 1, time);
                    log(time, p.id + " waited > " + ageLimit + " -> aged up to Q" + (i - 1));
                }
            }
        }
    }

    @Override
    public Scheduler run() {
        int time = 0, next = 0, done = 0;
        running = null;
        while (done < procs.size()) {
            while (next < procs.size() && procs.get(next).arrival == time) {
                Process p = procs.get(next++);
                enqueue(p, 0, time);
                log(time, p.id + " arrives -> Q0");
            }
            promoteAged(time);
            if (running != null) {
                int lvl = level.get(running);
                int top = highestNonEmpty();
                if (quanta[lvl] != FCFS && usedAtLevel.get(running) >= quanta[lvl]) {
                    int newL = Math.min(lvl + 1, levels.length - 1);
                    log(time, running.id + " used full q=" + quanta[lvl] + " -> demoted to Q" + newL);
                    enqueue(running, newL, time);
                    running = null;
                } else if (top != -1 && top < lvl) {
                    log(time, "Q" + top + " has work -> preempt " + running.id + " (stays in Q" + lvl
                            + (quanta[lvl] == FCFS ? ", FCFS level)" : ", has used " + usedAtLevel.get(running) + " of " + quanta[lvl] + ")"));
                    enqueue(running, lvl, time);
                    running = null;
                }
            }
            if (running == null) {
                int top = highestNonEmpty();
                if (top != -1) {
                    running = levels[top].pollFirst();
                    sliceUsed = 0;
                    if (running.start == -1) running.start = time;
                }
            }
            if (running == null) {
                gantt.add(GanttChart.IDLE, time, time + 1);
            } else {
                gantt.add(label(running), time, time + 1);
                running.remaining--;
                usedAtLevel.merge(running, 1, Integer::sum);
                if (running.remaining == 0) {
                    running.finish = time + 1;
                    log(time + 1, running.id + " finishes in Q" + level.get(running));
                    running = null;
                    done++;
                }
            }
            time++;
        }
        return this;
    }

    @Override
    protected String label(Process p) {
        return p.id + "(Q" + level.get(p) + ")";
    }

    @Override
    protected Process pickNext(int time) {
        throw new UnsupportedOperationException("run() is overridden");
    }

    @Override
    public void printResults() {
        super.printResults();
        StringBuilder sb = new StringBuilder("Final queue of each process:");
        for (Process p : procs) sb.append("  ").append(p.id).append("=Q").append(level.get(p));
        System.out.println(sb);
    }
}
