package ch9;

import common.TablePrinter;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TLB (a small cache of page -> frame) with LRU replacement, and Effective Access Time.
 * Without ASIDs, the TLB must be flushed at every context switch.
 */
public class TLBSim {

    private final int capacity;
    private final boolean useASID;
    private final LinkedHashMap<String, Long> tlb = new LinkedHashMap<>(16, 0.75f, true);   // access order = LRU
    private int hits = 0;
    private int misses = 0;
    private int memAccesses = 0;
    private String currentPid = null;

    public TLBSim(int capacity, boolean useASID) {
        this.capacity = capacity;
        this.useASID = useASID;
    }

    private String key(String pid, long page) {
        return useASID ? pid + ":" + page : String.valueOf(page);
    }

    /** Frame of a page for a process: a made-up page table (frame = page*3 + pid letter offset). */
    static long frameOf(String pid, long page) {
        return page * 3 + (pid.charAt(0) - 'A') + 1;
    }

    /** One memory reference. Returns a row for the trace table. */
    Object[] access(String pid, long page) {
        String note = "";
        if (currentPid != null && !pid.equals(currentPid)) {
            if (!useASID) {
                tlb.clear();
                note = "context switch -> FLUSH TLB; ";
            } else {
                note = "context switch (ASIDs: keep TLB); ";
            }
        }
        currentPid = pid;
        String k = key(pid, page);
        Long f = tlb.get(k);
        String result;
        if (f != null) {
            hits++;
            memAccesses += 1;
            result = "HIT";
        } else {
            misses++;
            memAccesses += 2;                    // page table in memory + the data
            f = frameOf(pid, page);
            if (tlb.size() >= capacity) {
                Iterator<Map.Entry<String, Long>> it = tlb.entrySet().iterator();
                String evicted = it.next().getKey();
                it.remove();
                note += "evict " + evicted + " (LRU); ";
            }
            tlb.put(k, f);
            result = "miss";
        }
        return new Object[]{pid, page, result, f, contents(), note};
    }

    private String contents() {
        StringBuilder sb = new StringBuilder("[");
        for (Map.Entry<String, Long> e : tlb.entrySet()) {
            if (sb.length() > 1) sb.append(" ");
            sb.append(e.getKey()).append("->").append(e.getValue());
        }
        return sb.append("]").toString();
    }

    /** refs like "A:1 A:2 B:1": process letter and page number. */
    public static void run(String[] refs, int capacity, boolean useASID, double memNs) {
        TLBSim s = new TLBSim(capacity, useASID);
        TablePrinter t = new TablePrinter("Proc", "Page", "TLB", "Frame", "TLB contents (LRU first)", "Note");
        for (String r : refs) {
            String[] p = r.split(":");
            String pid = p.length > 1 ? p[0].toUpperCase() : "A";
            long page = Long.parseLong(p[p.length - 1]);
            t.addRow(s.access(pid, page));
        }
        System.out.println("TLB size " + capacity + (useASID ? ", entries tagged with ASIDs" : ", no ASIDs"));
        t.print();
        int total = s.hits + s.misses;
        double ratio = s.hits / (double) total;
        System.out.printf("Hits %d, misses %d -> hit ratio %.1f%%%n", s.hits, s.misses, ratio * 100);
        System.out.printf("Memory accesses: %d (1 per hit, 2 per miss) -> measured EAT = %.2f ns (memory %.0f ns)%n",
                s.memAccesses, s.memAccesses * memNs / total, memNs);
    }

    public static double eat(double hitRatio, double memNs) {
        return hitRatio * memNs + (1 - hitRatio) * 2 * memNs;
    }

    public static void eatTable(double memNs, double[] ratios) {
        TablePrinter t = new TablePrinter("Hit ratio", "EAT (ns)", "Slowdown", "Work").alignRight(1, 2);
        for (double r : ratios) {
            double e = eat(r, memNs);
            t.addRow(String.format("%.0f%%", r * 100), e, String.format("%.1f%%", (e / memNs - 1) * 100),
                    String.format("%.2f x %.0f + %.2f x %.0f", r, memNs, 1 - r, 2 * memNs));
        }
        t.print();
    }
}
