package common;

import java.util.ArrayList;
import java.util.List;

/**
 * A process for the CPU-scheduling simulations (Chapter 5).
 * 'priority' is also used as the queue number in the Multilevel Queue demo.
 */
public class Process {

    public final String id;
    public final int arrival;
    public final int burst;
    public final int basePriority;   // priority as given; copy() restores it
    public int priority;             // not final: aging changes it
    public int remaining;
    public int start = -1;      // -1 = has not run yet
    public int finish = -1;     // -1 = not finished

    public Process(String id, int arrival, int burst, int priority) {
        if (burst <= 0) throw new IllegalArgumentException(id + ": burst must be > 0");
        if (arrival < 0) throw new IllegalArgumentException(id + ": arrival must be >= 0");
        this.id = id;
        this.arrival = arrival;
        this.burst = burst;
        this.basePriority = priority;
        this.priority = priority;
        this.remaining = burst;
    }

    public Process(String id, int arrival, int burst) {
        this(id, arrival, burst, 0);
    }

    /** Fresh copy: original priority, nothing run yet. */
    public Process copy() {
        return new Process(id, arrival, burst, basePriority);
    }

    public static List<Process> copyAll(List<Process> list) {
        List<Process> out = new ArrayList<>();
        for (Process p : list) out.add(p.copy());
        return out;
    }

    public boolean isDone() {
        return remaining == 0;
    }

    public int waiting() {
        requireFinished();
        return finish - arrival - burst;
    }

    public int turnaround() {
        requireFinished();
        return finish - arrival;
    }

    public int response() {
        if (start == -1) throw new IllegalStateException(id + " never ran");
        return start - arrival;
    }

    private void requireFinished() {
        if (finish == -1) throw new IllegalStateException(id + " has not finished");
    }

    @Override
    public String toString() {
        return id + "(arr=" + arrival + ", burst=" + burst + ", prio=" + priority + ")";
    }
}
