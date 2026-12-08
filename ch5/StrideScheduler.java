package ch5;

import common.Bars;

import java.util.ArrayList;
import java.util.List;

/**
 * Proportional-share scheduling with stride scheduling and admission control.
 * stride = BIG / shares; always run the client with the smallest pass (tie: alphabetical),
 * then add its stride to its pass.
 */
public class StrideScheduler {

    public static class Client {
        final String name;
        final int shares;
        final int stride;
        int pass = 0;
        int count = 0;

        Client(String name, int shares, int big) {
            this.name = name;
            this.shares = shares;
            this.stride = big / shares;
        }
    }

    private final int totalShares;
    private final int big;
    private final List<Client> clients = new ArrayList<>();
    private int allocated = 0;

    public StrideScheduler(int totalShares, int big) {
        this.totalShares = totalShares;
        this.big = big;
    }

    /** Admission control: refuse if the shares would exceed the total. */
    public boolean admit(String name, int shares) {
        if (shares <= 0) {
            System.out.println("REJECT " + name + ": shares must be > 0");
            return false;
        }
        if (allocated + shares > totalShares) {
            System.out.println("REJECT " + name + " (" + shares + " shares): " + allocated + " + " + shares
                    + " = " + (allocated + shares) + " > " + totalShares);
            return false;
        }
        clients.add(new Client(name, shares, big));
        allocated += shares;
        System.out.println("ADMIT  " + name + " (" + shares + " shares, stride " + big / shares + ")   allocated now "
                + allocated + " / " + totalShares);
        return true;
    }

    private Client pickNext() {
        Client best = null;
        for (Client c : clients) {
            if (best == null || c.pass < best.pass
                    || (c.pass == best.pass && c.name.compareTo(best.name) < 0)) best = c;
        }
        return best;
    }

    public void run(int quanta, boolean showPasses) {
        if (clients.isEmpty()) {
            System.out.println("No clients admitted.");
            return;
        }
        StringBuilder seq = new StringBuilder();
        for (int i = 1; i <= quanta; i++) {
            Client c = pickNext();
            if (showPasses && i <= 30) {
                StringBuilder passes = new StringBuilder();
                for (Client x : clients) passes.append(x.name).append("=").append(x.pass).append(" ");
                System.out.printf("quantum %-3d passes: %-28s -> run %s%n", i, passes, c.name);
            }
            c.pass += c.stride;
            c.count++;
            if (i <= 40) seq.append(c.name).append(' ');
        }
        System.out.println();
        System.out.println("First " + Math.min(40, quanta) + " picks: " + seq.toString().trim());
        System.out.println();
        System.out.println("Counts after " + quanta + " quanta (expected = shares/allocated x quanta):");
        String[] labels = new String[clients.size()];
        int[] counts = new int[clients.size()];
        for (int i = 0; i < clients.size(); i++) {
            Client c = clients.get(i);
            labels[i] = c.name + String.format(" (exp %.1f)", (double) c.shares / allocated * quanta);
            counts[i] = c.count;
        }
        Bars.print(labels, counts);
    }
}
