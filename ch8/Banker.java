package ch8;

import common.TablePrinter;

import java.util.ArrayList;
import java.util.List;

/**
 * Banker's algorithm: safety algorithm + resource-request algorithm.
 * Need = Max - Allocation.
 */
public class Banker {

    final String[] res;          // resource names A, B, C ...
    final int n;
    final int m;
    int[] available;
    int[][] allocation;
    int[][] max;
    int[][] need;

    public Banker(String[] res, int[] available, int[][] allocation, int[][] max) {
        this.res = res;
        this.n = allocation.length;
        this.m = available.length;
        this.available = Vec.copy(available);
        this.allocation = Vec.copy(allocation);
        this.max = Vec.copy(max);
        this.need = new int[n][];
        for (int i = 0; i < n; i++) {
            need[i] = Vec.sub(max[i], allocation[i]);
            for (int j = 0; j < m; j++) {
                if (need[i][j] < 0)
                    throw new IllegalArgumentException("T" + i + " holds more " + res[j] + " than its Max");
            }
        }
        for (int j = 0; j < m; j++)
            if (available[j] < 0) throw new IllegalArgumentException("Available " + res[j] + " is negative");
    }

    /** Builds the state from TOTAL instances instead of Available. */
    public static Banker fromTotals(String[] res, int[] total, int[][] allocation, int[][] max) {
        int[] avail = total.clone();
        for (int[] row : allocation) avail = Vec.sub(avail, row);
        return new Banker(res, avail, allocation, max);
    }

    public void printTable() {
        String letters = String.join(" ", res);
        TablePrinter t = new TablePrinter("Thread", "Allocation " + letters, "Max " + letters,
                "Need " + letters, "Available " + letters);
        for (int i = 0; i < n; i++) {
            t.addRow("T" + i, allocation[i], max[i], need[i], i == 0 ? available : "");
        }
        t.print();
    }

    /** Safety algorithm. Repeated passes over T0..Tn-1; any thread whose Need <= Work finishes. */
    public boolean isSafe(boolean show) {
        int[] work = Vec.copy(available);
        boolean[] finish = new boolean[n];
        List<Integer> seq = new ArrayList<>();
        if (show) System.out.println("Safety check, Work = Available = " + Vec.fmt(work));
        boolean found = true;
        while (found) {
            found = false;
            for (int i = 0; i < n; i++) {
                if (!finish[i] && Vec.le(need[i], work)) {
                    int[] newWork = Vec.add(work, allocation[i]);
                    if (show) System.out.printf("  T%d: Need %s <= Work %s -> finishes, Work = %s + %s = %s%n",
                            i, Vec.fmt(need[i]), Vec.fmt(work), Vec.fmt(work), Vec.fmt(allocation[i]), Vec.fmt(newWork));
                    work = newWork;
                    finish[i] = true;
                    seq.add(i);
                    found = true;
                }
            }
        }
        boolean safe = seq.size() == n;
        if (show) {
            if (safe) {
                System.out.println("SAFE. Safe sequence: <" + seqString(seq) + ">");
            } else {
                System.out.println("UNSAFE. No remaining thread fits Work = " + Vec.fmt(work) + ":");
                for (int i = 0; i < n; i++) {
                    if (!finish[i]) System.out.println("  T" + i + " Need " + Vec.fmt(need[i]) + "  fails: "
                            + Vec.whyNotLe(need[i], work, res));
                }
            }
        }
        return safe;
    }

    private static String seqString(List<Integer> seq) {
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < seq.size(); k++) {
            if (k > 0) sb.append(", ");
            sb.append("T").append(seq.get(k));
        }
        return sb.toString();
    }

    /** Resource-request algorithm. Returns true if granted. */
    public boolean request(int i, int[] req) {
        System.out.println("T" + i + " requests " + Vec.fmt(req));
        if (!Vec.le(req, need[i])) {
            System.out.println("ERROR: request exceeds T" + i + "'s remaining claim Need " + Vec.fmt(need[i])
                    + " (" + Vec.whyNotLe(req, need[i], res) + ")");
            return false;
        }
        System.out.println("  Request <= Need " + Vec.fmt(need[i]) + ": OK");
        if (!Vec.le(req, available)) {
            System.out.println("  Request > Available " + Vec.fmt(available) + " (" + Vec.whyNotLe(req, available, res)
                    + ") -> T" + i + " must WAIT: resources not available");
            return false;
        }
        System.out.println("  Request <= Available " + Vec.fmt(available) + ": OK -> pretend to allocate");
        int[] savedAvail = Vec.copy(available);
        int[] savedAlloc = Vec.copy(allocation[i]);
        int[] savedNeed = Vec.copy(need[i]);
        available = Vec.sub(available, req);
        allocation[i] = Vec.add(allocation[i], req);
        need[i] = Vec.sub(need[i], req);
        System.out.println("  Tentative state:");
        printTable();
        if (isSafe(true)) {
            System.out.println("=> GRANTED to T" + i);
            return true;
        }
        available = savedAvail;
        allocation[i] = savedAlloc;
        need[i] = savedNeed;
        System.out.println("=> DENIED (would be unsafe). Old state restored; T" + i + " must wait.");
        return false;
    }
}
