package ch5;

import common.Bars;
import common.Input;
import common.Process;

import java.util.ArrayList;
import java.util.List;

/** Chapter 5 menu: every scheduling algorithm, with slide examples or your own input. */
public final class Ch5Menu {

    private final Input in;

    public Ch5Menu(Input in) {
        this.in = in;
    }

    public void run() {
        while (true) {
            int c = in.menu("Chapter 5: CPU Scheduling",
                    "FCFS",
                    "SJF (nonpreemptive)",
                    "SRTF (preemptive SJF) vs SJF",
                    "Round Robin",
                    "Round Robin: quantum sweep (turnaround vs q)",
                    "Priority (nonpreemptive / preemptive, optional aging)",
                    "Priority + Round Robin",
                    "Exponential averaging (predict next CPU burst)",
                    "Multilevel Queue",
                    "Multilevel Feedback Queue",
                    "Rate Monotonic (real-time)",
                    "Earliest Deadline First (real-time)",
                    "Proportional share: stride scheduling + admission control",
                    "Compare algorithms on one workload (deterministic modeling)",
                    "Little's formula",
                    "Simulation with random workloads");
            if (c == 0) return;
            try {
                switch (c) {
                    case 1: fcfs(); break;
                    case 2: single(new SJFFactory(), "bursts 6, 8, 7, 3 at t=0", slideSJF(), false); break;
                    case 3: srtf(); break;
                    case 4: rr(); break;
                    case 5: sweep(); break;
                    case 6: priority(); break;
                    case 7: priorityRR(); break;
                    case 8: expAvg(); break;
                    case 9: mlq(); break;
                    case 10: mlfq(); break;
                    case 11: realTime(true); break;
                    case 12: realTime(false); break;
                    case 13: stride(); break;
                    case 14: compare(); break;
                    case 15: little(); break;
                    case 16: simulation(); break;
                    default: break;
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Input problem: " + e.getMessage());
            }
            in.pause();
        }
    }

    // ---------- slide data ----------

    static List<Process> procs(int[][] rows) {      // each row: arrival, burst[, priority]
        List<Process> list = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            int[] r = rows[i];
            list.add(new Process("P" + (i + 1), r[0], r[1], r.length > 2 ? r[2] : 0));
        }
        return list;
    }

    static List<Process> slideFCFS() { return procs(new int[][]{{0, 24}, {0, 3}, {0, 3}}); }
    static List<Process> slideSJF() { return procs(new int[][]{{0, 6}, {0, 8}, {0, 7}, {0, 3}}); }
    static List<Process> slideSRTF() { return procs(new int[][]{{0, 8}, {1, 4}, {2, 9}, {3, 5}}); }
    static List<Process> slideSweep() { return procs(new int[][]{{0, 6}, {0, 3}, {0, 1}, {0, 7}}); }
    static List<Process> slidePriority() {
        return procs(new int[][]{{0, 10, 3}, {0, 1, 1}, {0, 2, 4}, {0, 1, 5}, {0, 5, 2}});
    }
    static List<Process> slidePriorityRR() {
        return procs(new int[][]{{0, 4, 3}, {0, 5, 2}, {0, 8, 2}, {0, 7, 1}, {0, 3, 3}});
    }
    static List<Process> slideEvaluation() {
        return procs(new int[][]{{0, 10}, {0, 29}, {0, 3}, {0, 7}, {0, 12}});
    }

    private List<Process> getProcs(String exampleName, List<Process> example, boolean withPriority) {
        if (in.useExample(exampleName)) return example;
        return in.readProcesses(withPriority, example);
    }

    private boolean askTrace() {
        return in.yesNo("Show a step-by-step trace", true);
    }

    // ---------- demos ----------

    private interface Factory {
        Scheduler make(List<Process> p);
    }

    private static class SJFFactory implements Factory {
        public Scheduler make(List<Process> p) { return new SJF(p); }
    }

    private void single(Factory f, String exampleName, List<Process> example, boolean withPriority) {
        List<Process> p = getProcs(exampleName, example, withPriority);
        boolean tr = askTrace();
        Scheduler s = f.make(p).setTrace(tr);
        s.run();
        s.printResults();
    }

    private void fcfs() {
        if (in.useExample("P1=24, P2=3, P3=3, in both arrival orders")) {
            System.out.println("Order P1, P2, P3 (slide: average wait 17):");
            new FCFS(slideFCFS()).run().printResults();
            System.out.println();
            System.out.println("Order P2, P3, P1 (slide: average wait 3) -- the convoy effect is gone:");
            new FCFS(procs(new int[][]{{0, 3}, {0, 3}, {0, 24}})).run().printResults();
            return;
        }
        List<Process> p = in.readProcesses(false, slideFCFS());
        new FCFS(p).setTrace(askTrace()).run().printResults();
    }

    private void srtf() {
        List<Process> p = getProcs("arrivals 0,1,2,3 bursts 8,4,9,5", slideSRTF(), false);
        boolean tr = askTrace();
        new SRTF(p).setTrace(tr).run().printResults();
        System.out.println();
        System.out.println("Same input under nonpreemptive SJF for comparison:");
        new SJF(p).run().printResults();
    }

    private void rr() {
        List<Process> p = getProcs("bursts 24, 3, 3 with q=4", slideFCFS(), false);
        int q = in.readInt("Time quantum q", 4, 1, 1000);
        new RoundRobin(p, q).setTrace(askTrace()).run().printResults();
    }

    private void sweep() {
        List<Process> p = getProcs("bursts 6, 3, 1, 7 at t=0", slideSweep(), false);
        int from = in.readInt("Smallest q", 1, 1, 1000);
        int to = in.readInt("Largest q", 7, from, 1000);
        double s = in.readDouble("Context-switch cost s (for overhead %)", 0.1);
        int n = to - from + 1;
        String[] labels = new String[n];
        double[] tat = new double[n];
        double[] sw = new double[n];
        for (int q = from; q <= to; q++) {
            Result r = new RoundRobin(p, q).run().results();
            labels[q - from] = "q=" + q;
            tat[q - from] = r.avgTurn;
            sw[q - from] = r.switches;
        }
        System.out.println();
        System.out.println("Average turnaround time:");
        Bars.print(labels, tat);
        System.out.println();
        System.out.println("Context switches:");
        Bars.print(labels, sw);
        System.out.println();
        System.out.println("Switch overhead s/(q+s):");
        for (int q = from; q <= to; q++) {
            System.out.printf("  q=%-4d %.1f%%%n", q, 100 * s / (q + s));
        }
        System.out.println("Slide answer for 6,3,1,7: 11, 11.5, 10.75, 11.5, 12.25, 10.5, 10.5");
    }

    private void priority() {
        List<Process> p = getProcs("bursts 10,1,2,1,5 priorities 3,1,4,5,2", slidePriority(), true);
        boolean pre = in.yesNo("Preemptive", false);
        int age = in.readInt("Aging interval (0 = no aging)", 0, 0, 10000);
        new PriorityScheduler(p, pre, age).setTrace(askTrace()).run().printResults();
        System.out.println("(Slide: nonpreemptive, no aging -> average wait 8.2)");
    }

    private void priorityRR() {
        List<Process> p = getProcs("bursts 4,5,8,7,3 priorities 3,2,2,1,3", slidePriorityRR(), true);
        int q = in.readInt("Time quantum q", 2, 1, 1000);
        new PriorityRR(p, q).setTrace(askTrace()).run().printResults();
    }

    private void expAvg() {
        double alpha = 0.5, tau0 = 10;
        int[] bursts = {6, 4, 6, 4};
        if (!in.useExample("alpha 0.5, tau0 10, bursts 6 4 6 4 -> 8, 6, 6, 5")) {
            alpha = in.readDouble("alpha (0..1)", 0.5);
            tau0 = in.readDouble("Initial guess tau0", 10);
            bursts = in.readInts("Actual bursts", bursts);
        }
        BurstPredictor.demo(alpha, tau0, bursts);
    }

    private void mlq() {
        List<Process> ex = procs(new int[][]{{0, 10, 1}, {1, 3, 0}, {2, 4, 0}, {3, 8, 1}, {4, 2, 0}});
        System.out.println("Here 'priority' = queue number (0 = interactive/top queue).");
        List<Process> p = getProcs("Q0 = RR q=4 (P2,P3,P5), Q1 = FCFS batch (P1,P4)", ex, true);
        int k = 2;
        int[] quanta = {4, Integer.MAX_VALUE};
        if (!in.useExample("2 queues: Q0 RR q=4, Q1 FCFS")) {
            k = in.readInt("Number of queues", 2, 1, 6);
            quanta = new int[k];
            for (int i = 0; i < k; i++) {
                int qv = in.readInt("Quantum for Q" + i + " (0 = FCFS)", i == k - 1 ? 0 : 4, 0, 1000);
                quanta[i] = qv == 0 ? Integer.MAX_VALUE : qv;
            }
        }
        boolean slice = in.yesNo("Use time slicing between queues (n = fixed priority)", false);
        int[] shares = null;
        if (slice) {
            int[] def = k == 2 ? new int[]{8, 2} : evenShares(k);
            shares = in.readInts("Ticks per 10-tick window for each queue (must add to 10)", def, k);
        }
        new MultilevelQueue(p, quanta, slice ? MultilevelQueue.Mode.TIME_SLICE : MultilevelQueue.Mode.FIXED_PRIORITY, shares)
                .setTrace(askTrace()).run().printResults();
    }

    private static int[] evenShares(int k) {
        int[] s = new int[k];
        for (int i = 0; i < 10; i++) s[i % k]++;
        return s;
    }

    private void mlfq() {
        List<Process> ex = procs(new int[][]{{0, 40}, {2, 3}, {5, 3}, {20, 3}, {35, 10}});
        List<Process> p = getProcs("P1 CPU-bound (40), short jobs P2-P4 (3), P5 (10)", ex, false);
        int[] quanta = {8, 16, MLFQ.FCFS};
        if (!in.useExample("Q0 RR q=8, Q1 RR q=16, Q2 FCFS")) {
            int k = in.readInt("Number of queues", 3, 1, 6);
            quanta = new int[k];
            for (int i = 0; i < k; i++) {
                int qv = in.readInt("Quantum for Q" + i + " (0 = FCFS)", i == k - 1 ? 0 : 8 << i, 0, 1000);
                quanta[i] = qv == 0 ? MLFQ.FCFS : qv;
            }
        }
        int age = in.readInt("Aging limit: promote after waiting this long (0 = off)", 0, 0, 100000);
        new MLFQ(p, quanta, age).setTrace(askTrace()).run().printResults();
    }

    private void realTime(boolean rm) {
        List<RealTime.Task> tasks = new ArrayList<>();
        int choice = in.readInt("Example: 1 = P1(50,20) P2(100,35) [U=75%]   2 = P1(50,25) P2(80,35) [U=93.75%]   3 = type your own",
                rm ? 2 : 2, 1, 3);
        if (choice == 1) {
            tasks.add(new RealTime.Task("P1", 50, 20));
            tasks.add(new RealTime.Task("P2", 100, 35));
        } else if (choice == 2) {
            tasks.add(new RealTime.Task("P1", 50, 25));
            tasks.add(new RealTime.Task("P2", 80, 35));
        } else {
            int n = in.readInt("How many tasks", 2, 1, 10);
            System.out.println("  Enter each task as: period burst");
            for (int i = 1; i <= n; i++) {
                int[] v = in.readInts("  P" + i, new int[]{50 * i, 10 * i}, 2);
                tasks.add(new RealTime.Task("P" + i, v[0], v[1]));
            }
        }
        int h = RealTime.hyperperiodOf(tasks);
        int horizon = in.readInt("Simulate up to time (hyperperiod = " + h + ")", Math.min(h, 2000), 1, 100000);
        boolean tr = askTrace();
        RealTime.RTScheduler s = rm ? new RealTime.RateMonotonic(tasks) : new RealTime.EDF(tasks);
        s.setTrace(tr).run(horizon).printResults(horizon);
    }

    private void stride() {
        StrideScheduler s;
        int quanta = 85;
        if (in.useExample("A=50, B=15, C=20 shares of 100, stride constant 300; then D asks for 30 and 10")) {
            s = new StrideScheduler(100, 300);
            s.admit("A", 50);
            s.admit("B", 15);
            s.admit("C", 20);
            s.run(quanta, in.yesNo("Show pass values for each quantum", false));
            System.out.println();
            System.out.println("Admission control:");
            s.admit("D", 30);
            s.admit("D", 10);
            return;
        }
        int total = in.readInt("Total shares T", 100, 1, 100000);
        int big = in.readInt("Stride constant (BIG)", 300, 1, 1000000);
        s = new StrideScheduler(total, big);
        int n = in.readInt("How many clients", 3, 1, 26);
        for (int i = 0; i < n; i++) {
            String name = String.valueOf((char) ('A' + i));
            s.admit(name, in.readInt("Shares for " + name, 10, 1, 100000));
        }
        quanta = in.readInt("How many quanta to run", 85, 1, 100000);
        s.run(quanta, in.yesNo("Show pass values for each quantum", false));
    }

    private void compare() {
        List<Process> p = getProcs("5 processes at t=0, bursts 10, 29, 3, 7, 12 (slide: 28 / 13 / 23)",
                slideEvaluation(), true);
        int q = in.readInt("Quantum for RR", 10, 1, 1000);
        boolean charts = in.yesNo("Show each Gantt chart", true);
        List<Scheduler> list = new ArrayList<>();
        list.add(new FCFS(p));
        list.add(new SJF(p));
        list.add(new RoundRobin(p, q));
        if (in.yesNo("Also include SRTF and preemptive priority", false)) {
            list.add(new SRTF(p));
            list.add(new PriorityScheduler(p, true, 0));
        }
        Evaluation.compare(list, charts);
    }

    private void little() {
        System.out.println("n = lambda x W   (n = avg queue length, lambda = arrival rate, W = avg wait)");
        int which = in.readInt("Which is unknown? 1 = n, 2 = lambda, 3 = W", 3, 1, 3);
        double n = Double.NaN, l = Double.NaN, w = Double.NaN;
        if (which != 1) n = in.readDouble("n (average number in queue)", 14);
        if (which != 2) l = in.readDouble("lambda (arrivals per second)", 7);
        if (which != 3) w = in.readDouble("W (average wait, seconds)", 2);
        Evaluation.little(n, l, w);
        System.out.println("(Slide: lambda = 7/s, n = 14 -> W = 2 s)");
    }

    private void simulation() {
        long seed = in.readInt("Random seed (same seed = same workloads)", 42);
        int runs = in.readInt("Number of workloads", 100, 1, 100000);
        int n = in.readInt("Processes per workload", 20, 1, 1000);
        double gap = in.readDouble("Mean time between arrivals", 4);
        double burst = in.readDouble("Mean CPU burst", 6);
        int q = in.readInt("Quantum for RR", 4, 1, 1000);
        Evaluation.simulate(seed, runs, n, gap, burst, q);
    }
}
