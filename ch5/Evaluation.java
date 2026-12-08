package ch5;

import common.Bars;
import common.Process;
import common.TablePrinter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Algorithm evaluation: deterministic modeling, Little's formula, simulation. */
public final class Evaluation {

    private Evaluation() {
    }

    /** Runs every scheduler on the same input and prints one comparison table. */
    public static void compare(List<Scheduler> schedulers, boolean showCharts) {
        TablePrinter t = new TablePrinter("Algorithm", "Avg wait", "Avg turnaround", "Avg response", "Switches")
                .alignRight(1, 2, 3, 4);
        List<Result> results = new ArrayList<>();
        for (Scheduler s : schedulers) {
            s.run();
            if (showCharts) s.printResults();
            results.add(s.results());
        }
        double best = Double.MAX_VALUE;
        for (Result r : results) best = Math.min(best, r.avgWait);
        for (Result r : results) {
            t.addRow(r.name + (r.avgWait == best ? "  <- best wait" : ""), r.avgWait, r.avgTurn, r.avgResp, r.switches);
        }
        System.out.println();
        t.print();
    }

    /** n = lambda x W. Pass NaN for the unknown. */
    public static void little(double n, double lambda, double w) {
        if (Double.isNaN(n)) {
            System.out.printf("n = lambda x W = %.3f x %.3f = %.3f processes in the queue%n", lambda, w, lambda * w);
        } else if (Double.isNaN(lambda)) {
            System.out.printf("lambda = n / W = %.3f / %.3f = %.3f arrivals per time unit%n", n, w, n / w);
        } else {
            System.out.printf("W = n / lambda = %.3f / %.3f = %.3f time units of waiting%n", n, lambda, n / lambda);
        }
    }

    /** Random workloads ("trace tapes") with exponential inter-arrival and burst times. */
    public static class WorkloadGenerator {
        private final Random rng;

        public WorkloadGenerator(long seed) {
            rng = new Random(seed);
        }

        double exponential(double mean) {
            return -mean * Math.log(1 - rng.nextDouble());
        }

        public List<Process> generate(int n, double meanInterarrival, double meanBurst) {
            List<Process> list = new ArrayList<>();
            int t = 0;
            for (int i = 1; i <= n; i++) {
                if (i > 1) t += (int) Math.round(exponential(meanInterarrival));
                int burst = Math.max(1, (int) Math.round(exponential(meanBurst)));
                list.add(new Process("P" + i, t, burst, rng.nextInt(5)));
            }
            return list;
        }
    }

    public static void simulate(long seed, int runs, int nProcs, double meanInterarrival, double meanBurst, int q) {
        WorkloadGenerator gen = new WorkloadGenerator(seed);
        Map<String, double[]> totals = new LinkedHashMap<>();    // name -> {wait, turnaround, response}
        for (int r = 1; r <= runs; r++) {
            List<Process> input = gen.generate(nProcs, meanInterarrival, meanBurst);
            List<Scheduler> list = List.of(new FCFS(input), new SJF(input), new SRTF(input),
                    new RoundRobin(input, q), new PriorityScheduler(input, true, 0));
            for (Scheduler s : list) {
                Result res = s.run().results();
                double[] acc = totals.computeIfAbsent(res.name, k -> new double[3]);
                acc[0] += res.avgWait;
                acc[1] += res.avgTurn;
                acc[2] += res.avgResp;
            }
        }
        System.out.printf("%d random workloads of %d processes (mean gap %.1f, mean burst %.1f, seed %d)%n%n",
                runs, nProcs, meanInterarrival, meanBurst, seed);
        TablePrinter t = new TablePrinter("Algorithm", "Mean avg wait", "Mean avg TAT", "Mean avg response")
                .alignRight(1, 2, 3);
        String[] labels = new String[totals.size()];
        double[] waits = new double[totals.size()];
        int i = 0;
        for (Map.Entry<String, double[]> e : totals.entrySet()) {
            double[] a = e.getValue();
            t.addRow(e.getKey(), a[0] / runs, a[1] / runs, a[2] / runs);
            labels[i] = e.getKey();
            waits[i++] = a[0] / runs;
        }
        t.print();
        System.out.println();
        System.out.println("Average waiting time:");
        Bars.print(labels, waits);
    }
}
