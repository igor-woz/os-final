package ch9;

import common.TablePrinter;

import java.util.HashMap;
import java.util.Map;

/** Structures of the page table: two-level (hierarchical), hashed, and inverted. */
public final class PageTables {

    private PageTables() {
    }

    // ------------------------------------------------------------ two-level

    public static class TwoLevel {
        final int p1Bits, p2Bits, offsetBits;
        final long[][] outer;            // null = no inner table for that region yet
        int innerTables = 0;

        public TwoLevel(int p1Bits, int p2Bits, int offsetBits) {
            this.p1Bits = p1Bits;
            this.p2Bits = p2Bits;
            this.offsetBits = offsetBits;
            outer = new long[1 << p1Bits][];
        }

        public void map(long vpn, long frame) {
            int p1 = (int) (vpn >>> p2Bits);
            int p2 = (int) (vpn & Bits.mask(p2Bits));
            if (outer[p1] == null) {
                outer[p1] = new long[1 << p2Bits];
                java.util.Arrays.fill(outer[p1], -1);
                innerTables++;
            }
            outer[p1][p2] = frame;
        }

        public long translate(long addr) {
            int p1 = (int) ((addr >>> (p2Bits + offsetBits)) & Bits.mask(p1Bits));
            int p2 = (int) ((addr >>> offsetBits) & Bits.mask(p2Bits));
            long d = addr & Bits.mask(offsetBits);
            System.out.printf("  addr %d (0x%X) = %s | %s | %s   p1=%d p2=%d d=%d%n", addr, addr,
                    Bits.bin(p1, p1Bits), Bits.bin(p2, p2Bits), Bits.bin(d, offsetBits), p1, p2, d);
            if (outer[p1] == null) {
                System.out.println("    outer[" + p1 + "] is empty -> TRAP (no inner table: page not mapped)   1 memory access");
                return -1;
            }
            long f = outer[p1][p2];
            if (f < 0) {
                System.out.println("    outer[" + p1 + "] -> inner[" + p2 + "] is invalid -> TRAP   2 memory accesses");
                return -1;
            }
            long phys = (f << offsetBits) | d;
            System.out.printf("    outer[%d] -> inner table #%d [%d] -> frame %d -> physical %d (0x%X)   3 memory accesses%n",
                    p1, p1, p2, f, phys, phys);
            return phys;
        }

        public long bytesUsed() {
            return (outer.length + (long) innerTables * (1 << p2Bits)) * 4L;
        }

        public long flatBytes() {
            return (1L << (p1Bits + p2Bits)) * 4L;
        }
    }

    public static void twoLevelDemo(long[] addresses) {
        TwoLevel t = new TwoLevel(10, 10, 12);
        long[] vpns = {0, 1, 2, 5000, 1048575};       // code, heap, top of stack
        long[] frames = {7, 8, 9, 42, 99};
        System.out.println("32-bit addresses, 4 KB pages: | p1: 10 | p2: 10 | d: 12 |");
        System.out.println("Mapped pages (vpn -> frame): 0->7, 1->8, 2->9 (code), 5000->42 (heap), 1048575->99 (stack top)");
        for (int i = 0; i < vpns.length; i++) t.map(vpns[i], frames[i]);
        System.out.println();
        for (long a : addresses) t.translate(a);
        System.out.println();
        System.out.println("Inner tables created: " + t.innerTables + " (only where something is mapped)");
        System.out.printf("Two-level tables use %,d bytes  vs  one flat table %,d bytes%n", t.bytesUsed(), t.flatBytes());
        System.out.println();
        System.out.println("64-bit addresses, 4 KB pages, 4-byte entries:");
        System.out.println("  2-level: | p1: 42 | p2: 10 | d: 12 |            outer table = 2^42 entries = 2^44 bytes (16 TB)");
        System.out.println("  3-level: | p1: 32 | p2: 10 | p3: 10 | d: 12 |   2nd outer  = 2^32 entries = 2^34 bytes (16 GB)");
        System.out.println("  (42+10+12 = 64 and 32+10+10+12 = 64; a TLB miss costs 4 memory accesses with 3 levels)");
    }

    // ------------------------------------------------------------ hashed

    public static class Hashed {
        static class Node {
            final long vpn;
            final long frame;
            final Node next;

            Node(long vpn, long frame, Node next) {
                this.vpn = vpn;
                this.frame = frame;
                this.next = next;
            }
        }

        final Node[] table;

        public Hashed(int buckets) {
            table = new Node[buckets];
        }

        int hash(long vpn) {
            return (int) (vpn % table.length);
        }

        public void map(long vpn, long frame) {
            int h = hash(vpn);
            table[h] = new Node(vpn, frame, table[h]);     // add to the front of the chain
        }

        public long lookup(long vpn) {
            int h = hash(vpn);
            int compared = 0;
            for (Node e = table[h]; e != null; e = e.next) {
                compared++;
                if (e.vpn == vpn) {
                    System.out.printf("  vpn %d -> hash %d -> found after %d comparison(s) -> frame %d%n", vpn, h, compared, e.frame);
                    return e.frame;
                }
            }
            System.out.printf("  vpn %d -> hash %d -> not in chain (%d comparisons) -> page fault%n", vpn, h, compared);
            return -1;
        }

        public void print() {
            for (int b = 0; b < table.length; b++) {
                StringBuilder sb = new StringBuilder(String.format("  [%d]", b));
                for (Node e = table[b]; e != null; e = e.next) sb.append(" -> (vpn ").append(e.vpn).append(", f ").append(e.frame).append(")");
                System.out.println(sb.append(" -> null"));
            }
        }
    }

    public static void hashedDemo(int buckets, long[] vpns, long[] lookups) {
        Hashed h = new Hashed(buckets);
        for (int i = 0; i < vpns.length; i++) h.map(vpns[i], 100 + i);
        System.out.println("hash(vpn) = vpn mod " + buckets + ". Each entry: (virtual page, frame, next).");
        h.print();
        System.out.println();
        for (long v : lookups) h.lookup(v);
    }

    // ------------------------------------------------------------ inverted

    public static class Inverted {
        final int[] pid;
        final long[] page;
        final Map<String, Integer> index;     // optional hash: "pid:page" -> frame

        public Inverted(int frames, boolean useHash) {
            pid = new int[frames];
            page = new long[frames];
            java.util.Arrays.fill(pid, -1);
            index = useHash ? new HashMap<>() : null;
        }

        public void place(int frame, int p, long pg) {
            pid[frame] = p;
            page[frame] = pg;
            if (index != null) index.put(p + ":" + pg, frame);
        }

        public int lookup(int p, long pg) {
            if (index != null) {
                Integer f = index.get(p + ":" + pg);
                System.out.printf("  <pid %d, page %d> -> hash -> %s   (1 probe)%n", p, pg, f == null ? "not found: page fault" : "frame " + f);
                return f == null ? -1 : f;
            }
            for (int f = 0; f < pid.length; f++) {
                if (pid[f] == p && page[f] == pg) {
                    System.out.printf("  <pid %d, page %d> -> scanned %d entries -> frame %d%n", p, pg, f + 1, f);
                    return f;
                }
            }
            System.out.printf("  <pid %d, page %d> -> scanned all %d entries -> not found: page fault%n", p, pg, pid.length);
            return -1;
        }

        public void print() {
            TablePrinter t = new TablePrinter("Frame", "PID", "Page").alignRight(0, 1, 2);
            for (int f = 0; f < pid.length; f++) t.addRow(f, pid[f] < 0 ? "-" : pid[f], pid[f] < 0 ? "-" : page[f]);
            t.print();
        }
    }

    public static void invertedDemo(int frames, int processes, int pagesPerProcess, int[][] lookups, long seed) {
        java.util.Random rng = new java.util.Random(seed);
        Inverted plain = new Inverted(frames, false);
        Inverted hashed = new Inverted(frames, true);
        int f = 0;
        for (int p = 1; p <= processes && f < frames; p++) {
            for (int pg = 0; pg < pagesPerProcess && f < frames; pg++) {
                if (rng.nextInt(4) == 0) continue;           // some pages are not in memory
                plain.place(f, p, pg);
                hashed.place(f, p, pg);
                f++;
            }
        }
        System.out.println("One table for the whole system, one row per physical frame:");
        plain.print();
        System.out.println();
        System.out.println("Lookups without a hash (search every row):");
        for (int[] l : lookups) plain.lookup(l[0], l[1]);
        System.out.println("Lookups with a hash table:");
        for (int[] l : lookups) hashed.lookup(l[0], l[1]);
        System.out.println();
        System.out.println("Size: inverted table = " + frames + " entries in total;");
        System.out.println("per-process tables = " + processes + " x " + pagesPerProcess + " = "
                + processes * pagesPerProcess + " entries (and with real 32-bit spaces, 2^20 per process).");
    }

    // ------------------------------------------------------------ swapping

    public static void swapDemo(double sizeMB, double inMB, double rateMBps, double usedMB) {
        double out = sizeMB / rateMBps * 1000;
        double in = inMB / rateMBps * 1000;
        System.out.printf("Swap out %.0f MB at %.0f MB/s = %.0f ms%n", sizeMB, rateMBps, out);
        System.out.printf("Swap in  %.0f MB at %.0f MB/s = %.0f ms%n", inMB, rateMBps, in);
        System.out.printf("Context switch with swapping: %.0f ms (%.1f s)%n", out + in, (out + in) / 1000);
        int scale = 250;
        System.out.println("[" + "O".repeat((int) Math.max(1, out / scale)) + "][" + "I".repeat((int) Math.max(1, in / scale))
                + "][run]   (each character = " + scale + " ms)");
        double partial = usedMB / rateMBps * 1000 * 2;
        System.out.printf("If only the %.0f MB actually in use were swapped each way: %.0f ms%n", usedMB, partial);
    }
}
