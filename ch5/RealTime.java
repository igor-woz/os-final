package ch5;

import common.GanttChart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Real-time scheduling of periodic tasks: Rate Monotonic and Earliest Deadline First.
 * Each task (period p, burst t) releases a job every p time units; the job's deadline
 * is the next release. A job still unfinished at its deadline is a MISS and is dropped.
 */
public final class RealTime {

    private RealTime() {
    }

    public static class Task {
        public final String id;
        public final int period;
        public final int burst;

        public Task(String id, int period, int burst) {
            if (burst <= 0 || period <= 0 || burst > period)
                throw new IllegalArgumentException(id + ": need 0 < burst <= period");
            this.id = id;
            this.period = period;
            this.burst = burst;
        }

        double utilization() {
            return (double) burst / period;
        }
    }

    static class Job {
        final Task task;
        final int release;
        final int absDeadline;
        int remaining;

        Job(Task task, int release) {
            this.task = task;
            this.release = release;
            this.absDeadline = release + task.period;
            this.remaining = task.burst;
        }
    }

    public abstract static class RTScheduler {
        final String name;
        final List<Task> tasks;
        final GanttChart gantt = new GanttChart(1);
        final List<String> misses = new ArrayList<>();
        final Map<Task, StringBuilder> timeline = new LinkedHashMap<>();
        Job lastRun;
        boolean trace;

        RTScheduler(String name, List<Task> tasks) {
            this.name = name;
            this.tasks = tasks;
        }

        public RTScheduler setTrace(boolean on) {
            trace = on;
            return this;
        }

        abstract Job pick(List<Job> ready, int time);

        void log(int time, String msg) {
            if (trace) System.out.printf("t=%-4d %s%n", time, msg);
        }

        public double utilization() {
            double u = 0;
            for (Task t : tasks) u += t.utilization();
            return u;
        }

        public static double rmBound(int n) {
            return n * (Math.pow(2, 1.0 / n) - 1);
        }

        int hyperperiod() {
            int h = 1;
            for (Task t : tasks) h = lcm(h, t.period);
            return h;
        }

        public RTScheduler run(int horizon) {
            Map<Task, Job> active = new LinkedHashMap<>();
            for (Task t : tasks) timeline.put(t, new StringBuilder());
            for (int time = 0; time < horizon; time++) {
                for (Task k : tasks) {
                    if (time % k.period == 0) {
                        Job old = active.get(k);
                        if (old != null && old.remaining > 0) {
                            misses.add(k.id + " missed its deadline at t=" + time
                                    + " (" + old.remaining + " units unfinished)");
                            log(time, "DEADLINE MISS: " + k.id + " still needs " + old.remaining);
                            markMiss(k);
                        }
                        active.put(k, new Job(k, time));
                        log(time, k.id + " releases a job, deadline " + (time + k.period));
                    }
                }
                List<Job> ready = new ArrayList<>();
                for (Job j : active.values()) if (j.remaining > 0) ready.add(j);
                Job j = pick(ready, time);
                for (Task k : tasks) {
                    char c = (j != null && j.task == k) ? '#' : (time % k.period == 0 ? '|' : '.');
                    if (j != null && j.task == k && time % k.period == 0) c = '#';
                    timeline.get(k).append(c);
                }
                if (j == null) {
                    gantt.add(GanttChart.IDLE, time, time + 1);
                } else {
                    gantt.add(j.task.id, time, time + 1);
                    j.remaining--;
                    lastRun = j;
                    if (j.remaining == 0) log(time + 1, j.task.id + " job done (deadline " + j.absDeadline + ")");
                }
            }
            for (Job j : active.values()) {
                if (j.remaining > 0 && j.absDeadline <= horizon) {
                    misses.add(j.task.id + " missed its deadline at t=" + j.absDeadline);
                    markMiss(j.task);
                }
            }
            return this;
        }

        private void markMiss(Task k) {
            StringBuilder sb = timeline.get(k);
            if (sb.length() > 0) sb.setCharAt(sb.length() - 1, 'X');
        }

        public void printResults(int horizon) {
            System.out.println();
            System.out.println("----- " + name + " -----");
            double u = utilization();
            double bound = rmBound(tasks.size());
            System.out.printf("CPU utilization U = %.2f%%   RM bound for N=%d is %.2f%%   EDF bound is 100%%%n",
                    u * 100, tasks.size(), bound * 100);
            if (this instanceof RateMonotonic) {
                System.out.println(u <= bound ? "RM: U <= bound -> all deadlines GUARANTEED"
                        : "RM: U > bound -> NOT guaranteed (may still work)");
            } else {
                System.out.println(u <= 1.0 ? "EDF: U <= 100% -> all deadlines GUARANTEED"
                        : "EDF: U > 100% -> overloaded, misses are certain");
            }
            System.out.println();
            gantt.print();
            System.out.println();
            System.out.println("Timeline (1 char = 1 time unit; # = running, | = new period starts, X = deadline missed):");
            int step = Math.max(1, (horizon + 99) / 100);
            for (Map.Entry<Task, StringBuilder> e : timeline.entrySet()) {
                String row = e.getValue().toString();
                if (step > 1) row = compress(row, step);
                System.out.printf("%-4s %s%n", e.getKey().id, row);
            }
            if (step > 1) System.out.println("(compressed: 1 char = " + step + " time units)");
            System.out.println();
            if (misses.isEmpty()) System.out.println("All deadlines met up to t=" + horizon + ".");
            else for (String m : misses) System.out.println("MISS: " + m);
        }

        private static String compress(String row, int step) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < row.length(); i += step) {
                String chunk = row.substring(i, Math.min(row.length(), i + step));
                sb.append(chunk.contains("X") ? 'X' : chunk.contains("#") ? '#' : chunk.contains("|") ? '|' : '.');
            }
            return sb.toString();
        }
    }

    /** Rate Monotonic: static priority, shorter period = higher priority. */
    public static class RateMonotonic extends RTScheduler {
        public RateMonotonic(List<Task> tasks) {
            super("Rate Monotonic", tasks);
        }

        @Override
        Job pick(List<Job> ready, int time) {
            Job best = null;
            for (Job j : ready) {
                if (best == null || j.task.period < best.task.period) best = j;
            }
            if (best != null && lastRun != null && lastRun != best && lastRun.remaining > 0) {
                log(time, best.task.id + " (period " + best.task.period + ") preempts "
                        + lastRun.task.id + " (period " + lastRun.task.period + ")");
            }
            return best;
        }
    }

    /** Earliest Deadline First: dynamic priority, earliest absolute deadline runs. */
    public static class EDF extends RTScheduler {
        public EDF(List<Task> tasks) {
            super("Earliest Deadline First", tasks);
        }

        @Override
        Job pick(List<Job> ready, int time) {
            Job best = null;
            for (Job j : ready) {
                if (best == null || j.absDeadline < best.absDeadline) best = j;
                else if (j.absDeadline == best.absDeadline && j == lastRun) best = j;   // tie: don't switch
            }
            if (best != null && lastRun != null && lastRun != best && lastRun.remaining > 0) {
                log(time, best.task.id + " deadline " + best.absDeadline + " < " + lastRun.task.id
                        + " deadline " + lastRun.absDeadline + " -> preempt");
            } else if (best != null && lastRun == best && trace) {
                for (Job j : ready) {
                    if (j != best && j.release == time) {
                        log(time, best.task.id + " deadline " + best.absDeadline + " <= " + j.task.id
                                + " deadline " + j.absDeadline + " -> no preemption");
                    }
                }
            }
            return best;
        }
    }

    static int gcd(int a, int b) {
        while (b != 0) {
            int t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    static int lcm(int a, int b) {
        return a / gcd(a, b) * b;
    }

    public static int hyperperiodOf(List<Task> tasks) {
        int h = 1;
        for (Task t : tasks) h = lcm(h, t.period);
        return h;
    }
}
