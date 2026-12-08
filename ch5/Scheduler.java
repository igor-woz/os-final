package ch5;

import common.GanttChart;
import common.Process;
import common.TablePrinter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tick-by-tick CPU scheduling simulator. Each algorithm only decides:
 *   - which ready process runs next       (pickNext)
 *   - whether the running one is preempted (shouldPreempt)
 *
 * Order inside one tick (matters for Round Robin):
 *   1. processes arriving now join the ready queue
 *   2. beforeTick hook (aging)
 *   3. preemption check: a preempted process joins the queue AFTER the new arrivals
 *   4. if the CPU is free, pick the next process
 *   5. run one time unit
 */
public abstract class Scheduler {

    protected final String name;
    protected final List<Process> procs;
    protected final List<Process> ready = new ArrayList<>();   // the ready queue (FIFO order)
    protected final GanttChart gantt = new GanttChart();
    protected Process running;
    protected int sliceUsed;      // time units the running process has used in its current turn
    protected boolean trace;

    protected Scheduler(String name, List<Process> input) {
        this.name = name;
        this.procs = Process.copyAll(input);                 // never touch the caller's objects
        this.procs.sort(Comparator.comparingInt(p -> p.arrival));   // stable: input order on ties
    }

    public Scheduler setTrace(boolean on) {
        this.trace = on;
        return this;
    }

    public String name() {
        return name;
    }

    // ---------- the parts each algorithm decides ----------

    protected abstract Process pickNext(int time);

    protected boolean shouldPreempt(int time) {
        return false;                                       // nonpreemptive by default
    }

    protected void addReady(Process p) {
        ready.add(p);
    }

    protected boolean hasReady() {
        return !ready.isEmpty();
    }

    protected void beforeTick(int time) {
    }

    protected String queueSnapshot() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < ready.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(ready.get(i).id);
        }
        return sb.append("]").toString();
    }

    /** Removes and returns the ready process that is smallest by 'order' (first one on ties). */
    protected Process removeBest(Comparator<Process> order) {
        Process best = null;
        for (Process p : ready) {
            if (best == null || order.compare(p, best) < 0) best = p;
        }
        ready.remove(best);
        return best;
    }

    protected void log(int time, String msg) {
        if (trace) System.out.printf("t=%-4d %s%n", time, msg);
    }

    // ---------- the simulation ----------

    public Scheduler run() {
        int time = 0;
        int next = 0;                                        // index of next arrival in procs
        int done = 0;
        running = null;
        sliceUsed = 0;
        while (done < procs.size()) {
            while (next < procs.size() && procs.get(next).arrival == time) {
                Process p = procs.get(next++);
                addReady(p);
                log(time, p.id + " arrives (burst " + p.burst + ")");
            }
            beforeTick(time);
            if (running != null && shouldPreempt(time)) {
                addReady(running);
                running = null;
            }
            if (running == null && hasReady()) {
                running = pickNext(time);
                sliceUsed = 0;
                if (running.start == -1) running.start = time;
                log(time, "dispatch " + running.id + " (remaining " + running.remaining + ")  ready: " + queueSnapshot());
            }
            if (running == null) {
                gantt.add(GanttChart.IDLE, time, time + 1);
            } else {
                gantt.add(label(running), time, time + 1);
                running.remaining--;
                sliceUsed++;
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

    /** Text shown in the Gantt chart for a process (MLFQ adds the queue level). */
    protected String label(Process p) {
        return p.id;
    }

    // ---------- results ----------

    public Result results() {
        double w = 0, t = 0, r = 0;
        for (Process p : procs) {
            w += p.waiting();
            t += p.turnaround();
            r += p.response();
        }
        int n = procs.size();
        return new Result(name, w / n, t / n, r / n, gantt.contextSwitches(), gantt.endTime());
    }

    public void printResults() {
        System.out.println();
        System.out.println("----- " + name + " -----");
        gantt.print();
        System.out.println();
        TablePrinter t = new TablePrinter("ID", "Arrival", "Burst", "Prio", "Start", "Finish",
                "Waiting", "Turnaround", "Response").alignRight(1, 2, 3, 4, 5, 6, 7, 8);
        for (Process p : procs) {
            t.addRow(p.id, p.arrival, p.burst, p.basePriority, p.start, p.finish,
                    p.waiting(), p.turnaround(), p.response());
        }
        t.addAverageRow("Average", 6, 7, 8);
        t.print();
        System.out.println("Context switches: " + gantt.contextSwitches()
                + "    Finished at t = " + gantt.endTime());
    }

    public List<Process> processes() {
        return procs;
    }
}
