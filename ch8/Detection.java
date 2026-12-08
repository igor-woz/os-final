package ch8;

import common.TablePrinter;

import java.util.ArrayList;
import java.util.List;

/**
 * Deadlock detection for several instances per resource type, plus recovery by aborting victims.
 * Like the safety algorithm, but compares Request (what threads are waiting for NOW) with Work,
 * and a thread holding nothing starts as Finish = true.
 */
public class Detection {

    final String[] res;
    final String[] names;      // thread names, T0.. by default
    final int n;
    int[] available;
    final int[][] allocation;
    final int[][] request;

    public Detection(String[] res, int[] available, int[][] allocation, int[][] request) {
        this(res, common.Input.names("T", allocation.length, 0), available, allocation, request);
    }

    public Detection(String[] res, String[] names, int[] available, int[][] allocation, int[][] request) {
        this.res = res;
        this.names = names;
        this.n = allocation.length;
        this.available = Vec.copy(available);
        this.allocation = Vec.copy(allocation);
        this.request = Vec.copy(request);
    }

    public void printTable() {
        String letters = String.join(" ", res);
        TablePrinter t = new TablePrinter("Thread", "Allocation " + letters, "Request " + letters, "Available " + letters);
        for (int i = 0; i < n; i++) t.addRow(names[i], allocation[i], request[i], i == 0 ? available : "");
        t.print();
    }

    /** Returns the deadlocked threads (empty list = no deadlock). */
    public List<Integer> detect(boolean show) {
        int[] work = Vec.copy(available);
        boolean[] finish = new boolean[n];
        for (int i = 0; i < n; i++) {
            finish[i] = Vec.isZero(allocation[i]);
            if (finish[i] && show) System.out.println("  " + names[i] + " holds nothing -> Finish = true from the start");
        }
        List<Integer> seq = new ArrayList<>();
        if (show) System.out.println("Detection, Work = Available = " + Vec.fmt(work));
        boolean found = true;
        while (found) {
            found = false;
            for (int i = 0; i < n; i++) {
                if (!finish[i] && Vec.le(request[i], work)) {
                    int[] nw = Vec.add(work, allocation[i]);
                    if (show) System.out.printf("  %s: Request %s <= Work %s -> can finish, Work = %s%n",
                            names[i], Vec.fmt(request[i]), Vec.fmt(work), Vec.fmt(nw));
                    work = nw;
                    finish[i] = true;
                    seq.add(i);
                    found = true;
                }
            }
        }
        List<Integer> dead = new ArrayList<>();
        for (int i = 0; i < n; i++) if (!finish[i]) dead.add(i);
        if (show) {
            if (dead.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (int i : seq) sb.append(sb.length() > 0 ? ", " : "").append(names[i]);
                System.out.println("NO DEADLOCK. Order in which they can finish: <" + sb + ">");
            } else {
                System.out.println("DEADLOCK. Stuck with Work = " + Vec.fmt(work) + ":");
                for (int i : dead) System.out.println("  " + names[i] + " Request " + Vec.fmt(request[i]) + " fails: "
                        + Vec.whyNotLe(request[i], work, res));
                StringBuilder sb = new StringBuilder();
                for (int i : dead) sb.append(" ").append(names[i]);
                System.out.println("Deadlocked threads:" + sb);
            }
        }
        return dead;
    }

    // ---------- recovery: abort one victim at a time ----------

    /**
     * cost = wPrio*priority + wCpu*cpuUsed + wRes*resourcesHeld + wRoll*timesRolledBack
     * Lowest cost is aborted first. (priority: bigger number = less important = cheaper? No:
     * here a HIGHER priority value means MORE important, so it costs more to kill.)
     */
    public void recover(int[] priority, int[] cpuUsed, int[] rollbacks, double[] w) {
        int round = 1;
        List<Integer> dead = detect(false);
        while (!dead.isEmpty()) {
            System.out.println();
            System.out.println("Recovery round " + round++ + ": deadlocked =" + names(dead));
            TablePrinter t = new TablePrinter("Thread", "Priority", "CPU used", "Resources held", "Rollbacks", "Cost")
                    .alignRight(1, 2, 3, 4, 5);
            int victim = -1;
            double best = Double.MAX_VALUE;
            for (int i : dead) {
                int held = 0;
                for (int v : allocation[i]) held += v;
                double cost = w[0] * priority[i] + w[1] * cpuUsed[i] + w[2] * held + w[3] * rollbacks[i];
                t.addRow(names[i], priority[i], cpuUsed[i], held, rollbacks[i], cost);
                if (cost < best) {
                    best = cost;
                    victim = i;
                }
            }
            t.print();
            System.out.println("Abort " + names[victim] + " (lowest cost): it releases " + Vec.fmt(allocation[victim]));
            available = Vec.add(available, allocation[victim]);
            allocation[victim] = new int[res.length];
            request[victim] = new int[res.length];
            rollbacks[victim]++;
            dead = detect(false);
        }
        System.out.println();
        System.out.println("No deadlock left. State now:");
        printTable();
        detect(true);
    }

    private String names(List<Integer> ids) {
        StringBuilder sb = new StringBuilder();
        for (int i : ids) sb.append(" ").append(names[i]);
        return sb.toString();
    }
}
