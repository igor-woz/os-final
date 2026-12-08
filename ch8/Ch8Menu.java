package ch8;

import common.Input;

/** Chapter 8 menu: deadlocks. */
public final class Ch8Menu {

    private final Input in;

    public Ch8Menu(Input in) {
        this.in = in;
    }

    public void run() {
        while (true) {
            int c = in.menu("Chapter 8: Deadlocks",
                    "Deadlock with two locks (the four conditions)",
                    "Resource-allocation graph: cycles and verdict",
                    "Wait-for graph (single instance)",
                    "Avoidance with a resource-allocation graph (claim edges)",
                    "Banker's algorithm: safety check",
                    "Banker's algorithm: resource requests",
                    "Detection algorithm (several instances)",
                    "Recovery: abort victims by cost",
                    "Prevention: lock ordering");
            if (c == 0) return;
            try {
                switch (c) {
                    case 1: LockDemos.deadlock(in.readInt("Pause between the two locks (ms)", 100, 0, 5000)); break;
                    case 2: ragVerdict(); break;
                    case 3: waitFor(); break;
                    case 4: avoidance(); break;
                    case 5: bankerSafety(); break;
                    case 6: bankerRequests(); break;
                    case 7: detection(); break;
                    case 8: recovery(); break;
                    case 9: LockDemos.ordering(in.readInt("Rounds per thread", 10_000, 1, 10_000_000)); break;
                    default: break;
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Input problem: " + e.getMessage());
            }
            in.pause();
        }
    }

    // ---------- graphs ----------

    static RAG slideGraph(int which) {
        RAG g = new RAG();
        if (which == 3) {                       // cycle but no deadlock
            g.addResource("R1", 2);
            g.addResource("R2", 2);
            for (String e : new String[]{"T1 -> R1", "R1 -> T2", "R1 -> T3", "T3 -> R2", "R2 -> T1", "R2 -> T4"})
                g.addEdge(e);
            return g;
        }
        g.addResource("R1", 1);
        g.addResource("R2", 2);
        g.addResource("R3", 1);
        g.addResource("R4", 3);
        for (String e : new String[]{"T1 -> R1", "R2 -> T1", "R1 -> T2", "R2 -> T2", "T2 -> R3", "R3 -> T3"})
            g.addEdge(e);
        if (which == 2) g.addEdge("T3 -> R2");  // slide: T3 also requests R2 -> deadlock
        return g;
    }

    private RAG readGraph(int def) {
        int which = in.readInt("Graph: 1 = slide 8 (no cycle), 2 = slide 9 (deadlock), 3 = slide 10 (cycle, no deadlock), 4 = type your own",
                def, 1, 4);
        if (which != 4) return slideGraph(which);
        RAG g = new RAG();
        String rs = in.line("Resources with instance counts", "R1=1 R2=2 R3=1");
        for (String part : rs.trim().split("\\s+")) {
            String[] kv = part.split("=");
            g.addResource(kv[0].toUpperCase(), kv.length > 1 ? Integer.parseInt(kv[1]) : 1);
        }
        System.out.println("Enter edges one per line: 'T1 -> R1' (request), 'R1 -> T1' (assignment), 'T1 .> R1' (claim).");
        System.out.println("Empty line to finish.");
        while (true) {
            String e = in.line("  edge", "");
            if (e.isEmpty()) break;
            try {
                g.addEdge(e);
            } catch (IllegalArgumentException ex) {
                System.out.println("  " + ex.getMessage());
            }
        }
        return g;
    }

    private void ragVerdict() {
        RAG g = readGraph(2);
        g.print();
        System.out.println();
        g.verdict();
    }

    private void waitFor() {
        RAG g;
        if (in.useExample("T1->R1 held by T2, T2->R2 held by T3, T3->R3 held by T1")) {
            g = new RAG();
            g.addResource("R1", 1);
            g.addResource("R2", 1);
            g.addResource("R3", 1);
            for (String e : new String[]{"R1 -> T2", "R2 -> T3", "R3 -> T1", "T1 -> R1", "T2 -> R2", "T3 -> R3"})
                g.addEdge(e);
        } else {
            g = readGraph(4);
        }
        System.out.println("Resource-allocation graph:");
        g.print();
        System.out.println("Wait-for edges (remove the resource nodes):");
        g.waitForGraph();
    }

    private void avoidance() {
        RAG g = new RAG();
        g.addResource("R1", 1);
        g.addResource("R2", 1);
        for (String e : new String[]{"R1 -> T1", "T1 .> R2", "T2 -> R1", "T2 .> R2"}) g.addEdge(e);
        System.out.println("Slide example: T1 holds R1; T2 waits for R1; both have claim edges to R2.");
        System.out.println("Commands: 'T2 R2' = T2 requests R2,  'release T1 R1',  empty line = stop.");
        g.print();
        while (true) {
            String cmd = in.line("Command", in.isEof() ? "" : "");
            if (cmd.isEmpty()) break;
            String[] p = cmd.trim().split("\\s+");
            try {
                if (p[0].equalsIgnoreCase("release") && p.length == 3) g.release(p[1], p[2]);
                else if (p.length == 2) g.requestWithAvoidance(p[0], p[1]);
                else System.out.println("Use 'T2 R2' or 'release T1 R1'");
            } catch (IllegalArgumentException | NullPointerException e) {
                System.out.println("Unknown thread or resource.");
            }
            g.print();
        }
        if (in.isEof()) {   // non-interactive run: show the slide's two cases
            g.requestWithAvoidance("T2", "R2");
            g.requestWithAvoidance("T1", "R2");
        }
    }

    // ---------- Banker ----------

    static Banker slideBanker() {
        return new Banker(new String[]{"A", "B", "C"}, new int[]{3, 3, 2},
                new int[][]{{0, 1, 0}, {2, 0, 0}, {3, 0, 2}, {2, 1, 1}, {0, 0, 2}},
                new int[][]{{7, 5, 3}, {3, 2, 2}, {9, 0, 2}, {2, 2, 2}, {4, 3, 3}});
    }

    private Banker readBanker() {
        if (in.useExample("5 threads, A=10 B=5 C=7, Available 3 3 2")) return slideBanker();
        int n = in.readInt("Number of threads", 5, 1, 26);
        int m = in.readInt("Number of resource types", 3, 1, 10);
        String[] res = Vec.letters(m);
        String[] rows = common.Input.names("T", n, 0);
        boolean totals = in.yesNo("Do you know the TOTAL instances (n = you know Available)", false);
        int[] v = in.readInts(totals ? "Total instances" : "Available", new int[m], m);
        int[][] alloc = in.readMatrix("Allocation", rows, m, null);
        int[][] max = in.readMatrix("Max", rows, m, null);
        return totals ? Banker.fromTotals(res, v, alloc, max) : new Banker(res, v, alloc, max);
    }

    private void bankerSafety() {
        Banker b = readBanker();
        b.printTable();
        System.out.println();
        b.isSafe(true);
        System.out.println("(Any order that passes is a valid safe sequence; the slide lists <T1, T3, T4, T2, T0>.)");
    }

    private void bankerRequests() {
        Banker b = readBanker();
        b.printTable();
        System.out.println();
        b.isSafe(true);
        boolean slide = in.yesNo("Run the slide's requests: T1 (1,0,2), then T4 (3,3,0), then T0 (0,2,0)", true);
        if (slide) {
            int[][] reqs = {{1, 1, 0, 2}, {4, 3, 3, 0}, {0, 0, 2, 0}};
            for (int[] r : reqs) {
                System.out.println();
                b.request(r[0], java.util.Arrays.copyOfRange(r, 1, r.length));
            }
            return;
        }
        while (true) {
            System.out.println();
            int[] r = in.readInts("Request: thread number then " + b.m + " amounts (empty = stop)", new int[0]);
            if (r.length == 0) break;
            if (r.length != b.m + 1 || r[0] < 0 || r[0] >= b.n) {
                System.out.println("Enter e.g. '1 1 0 2' for T1 requesting (1,0,2).");
                continue;
            }
            b.request(r[0], java.util.Arrays.copyOfRange(r, 1, r.length));
        }
    }

    // ---------- detection / recovery ----------

    static Detection slideDetection(boolean t2Extra) {
        int[][] req = {{0, 0, 0}, {2, 0, 2}, {0, 0, 0}, {1, 0, 0}, {0, 0, 2}};
        if (t2Extra) req[2] = new int[]{0, 0, 1};
        return new Detection(new String[]{"A", "B", "C"}, new int[]{0, 0, 0},
                new int[][]{{0, 1, 0}, {2, 0, 0}, {3, 0, 3}, {2, 1, 1}, {0, 0, 2}}, req);
    }

    private Detection readDetection(boolean defaultExtra) {
        int choice = in.readInt("Example: 1 = slide snapshot, 2 = after T2 requests one more C, 3 = type your own",
                defaultExtra ? 2 : 1, 1, 3);
        if (choice != 3) return slideDetection(choice == 2);
        int n = in.readInt("Number of threads", 5, 1, 26);
        int m = in.readInt("Number of resource types", 3, 1, 10);
        String[] rows = common.Input.names("T", n, 0);
        int[] avail = in.readInts("Available", new int[m], m);
        int[][] alloc = in.readMatrix("Allocation", rows, m, null);
        int[][] req = in.readMatrix("Request", rows, m, null);
        return new Detection(Vec.letters(m), avail, alloc, req);
    }

    private void detection() {
        Detection d = readDetection(false);
        d.printTable();
        System.out.println();
        d.detect(true);
    }

    private void recovery() {
        Detection d = readDetection(true);
        d.printTable();
        System.out.println();
        if (d.detect(true).isEmpty()) return;
        int n = d.n;
        int[] prio = in.readInts("Priority of each thread (higher = more important)", fill(n, new int[]{3, 1, 2, 4, 1}), n);
        int[] cpu = in.readInts("CPU time used by each thread", fill(n, new int[]{10, 50, 20, 5, 40}), n);
        int[] rb = in.readInts("Times each was already rolled back", new int[n], n);
        double[] w = {1, 0.1, 1, 5};
        System.out.println("Cost = 1 x priority + 0.1 x CPU used + 1 x resources held + 5 x rollbacks");
        d.recover(prio, cpu, rb, w);
    }

    private static int[] fill(int n, int[] base) {
        int[] r = new int[n];
        for (int i = 0; i < n; i++) r[i] = base[i % base.length];
        return r;
    }
}
