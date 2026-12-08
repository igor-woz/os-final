package ch9;

import common.TablePrinter;

import java.util.ArrayDeque;

/** Paging: page tables, free-frame list, address translation, protection, shared pages, fragmentation. */
public final class Paging {

    private Paging() {
    }

    public static class Entry {
        long frame;
        boolean valid;
        String prot;          // "R", "RW", "RX"

        Entry(long frame, boolean valid, String prot) {
            this.frame = frame;
            this.valid = valid;
            this.prot = prot;
        }
    }

    public static class PageTable {
        final Entry[] entries;

        public PageTable(int pages) {
            entries = new Entry[pages];
            for (int i = 0; i < pages; i++) entries[i] = new Entry(-1, false, "RW");
        }

        public void set(int page, long frame, String prot) {
            entries[page] = new Entry(frame, true, prot);
        }

        public int length() {        // plays the role of the PTLR
            return entries.length;
        }

        public void print(String title) {
            TablePrinter t = new TablePrinter("Page", "Frame", "Valid", "Prot").alignRight(0, 1);
            for (int p = 0; p < entries.length; p++) {
                Entry e = entries[p];
                t.addRow(p, e.valid ? String.valueOf(e.frame) : "-", e.valid ? "v" : "i", e.prot);
            }
            System.out.println(title);
            t.print();
        }
    }

    public static class FrameManager {
        final ArrayDeque<Integer> free = new ArrayDeque<>();
        final String[] owner;

        public FrameManager(int frames) {
            owner = new String[frames];
            for (int f = 0; f < frames; f++) free.add(f);
        }

        public int allocate(String who) {
            Integer f = free.poll();
            if (f == null) throw new IllegalStateException("out of free frames");
            owner[f] = who;
            return f;
        }

        public void take(int f, String who) {     // place a page in a specific frame
            free.remove(f);
            owner[f] = who;
        }

        public void load(String pid, int pages, PageTable pt) {
            for (int p = 0; p < pages; p++) pt.set(p, allocate(pid + " page " + p), "RW");
        }

        public void print() {
            for (int f = 0; f < owner.length; f++) {
                System.out.printf("  frame %2d: %s%n", f, owner[f] == null ? "(free)" : owner[f]);
            }
            System.out.println("  free-frame list: " + free);
        }
    }

    /** Logical address of m bits, page size 2^n. */
    public static class MMU {
        final int m;
        final int n;
        final int physBits;      // bits of a physical address (frame bits = physBits - n)

        public MMU(int m, int n, int physBits) {
            if (n > m) throw new IllegalArgumentException("offset bits n cannot exceed address bits m");
            this.m = m;
            this.n = n;
            this.physBits = Math.max(physBits, n + 1);
        }

        public MMU(int m, int n) {
            this(m, n, m);
        }

        public long translate(PageTable pt, long logical, char access, boolean show) {
            long p = Bits.pageOf(logical, n);
            long d = Bits.offsetOf(logical, n);
            String split = Bits.bin(p, m - n) + "|" + Bits.bin(d, n);
            if (logical >= (1L << m)) {
                if (show) System.out.println("  " + logical + ": larger than a " + m + "-bit address");
                return -1;
            }
            if (p >= pt.length() || !pt.entries[(int) p].valid) {
                if (show) System.out.printf("  %-6d = %s -> p=%d d=%d -> TRAP: %s%n", logical, split, p, d,
                        p >= pt.length() ? "page " + p + " >= PTLR " + pt.length() : "page " + p + " is invalid (i)");
                return -1;
            }
            Entry e = pt.entries[(int) p];
            if (e.prot.indexOf(access) < 0) {
                if (show) System.out.printf("  %-6d = %s -> p=%d -> TRAP: protection (%c not allowed, page is %s)%n",
                        logical, split, p, access, e.prot);
                return -1;
            }
            long phys = Bits.join(e.frame, d, n);
            if (show) System.out.printf("  %-6d = %s -> p=%d d=%d -> PT[%d]=%d -> %s|%s = %d%n", logical, split, p, d, p,
                    e.frame, Bits.bin(e.frame, physBits - n), Bits.bin(d, n), phys);
            return phys;
        }
    }

    // ---------- the slide example ----------

    /** m = 4, n = 2, page table 5, 6, 1, 2; logical memory holds letters a..p. */
    public static void slideExample(int m, int n, long[] frames) {
        long maxF = 0;
        for (long f : frames) maxF = Math.max(maxF, f);
        int frameBits = Math.max(1, 64 - Long.numberOfLeadingZeros(maxF));
        MMU mmu = new MMU(m, n, n + frameBits);
        int pages = 1 << (m - n);
        int pageSize = 1 << n;
        PageTable pt = new PageTable(pages);
        for (int p = 0; p < pages && p < frames.length; p++) pt.set(p, frames[p], "RW");
        System.out.printf("Logical address: %d bits = page %d bits | offset %d bits.  Page size %d, %d pages.%n",
                m, m - n, n, pageSize, pages);
        pt.print("Page table:");
        System.out.println();
        System.out.println("Every logical address (logical memory holds the letters a, b, c, ...):");
        long maxFrame = 0;
        for (long f : frames) maxFrame = Math.max(maxFrame, f);
        char[] physical = new char[(int) ((maxFrame + 1) * pageSize)];
        java.util.Arrays.fill(physical, '.');
        for (long a = 0; a < (1L << m); a++) {
            long phys = mmu.translate(pt, a, 'R', true);
            if (phys >= 0) physical[(int) phys] = (char) ('a' + (a % 26));
        }
        System.out.println();
        System.out.println("Physical memory after loading:");
        for (int f = 0; f <= maxFrame; f++) {
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < pageSize; k++) sb.append(physical[f * pageSize + k]).append(' ');
            System.out.printf("  frame %d (addresses %2d-%2d): %s%n", f, f * pageSize, f * pageSize + pageSize - 1, sb);
        }
    }

    public static void translateList(int pageSize, long[] addresses) {
        int n = Bits.log2(pageSize);
        TablePrinter t = new TablePrinter("Logical", "Page number", "Offset", "Work").alignRight(0, 1, 2);
        for (long a : addresses) {
            t.addRow(a, Bits.pageOf(a, n), Bits.offsetOf(a, n),
                    a + " / " + pageSize + " = " + (a / pageSize) + " r " + (a % pageSize)
                            + "   (>>> " + n + ", & 0x" + Long.toHexString(Bits.mask(n)) + ")");
        }
        t.print();
    }

    // ---------- internal fragmentation ----------

    public static void fragmentation(long processSize, long pageSize) {
        long full = processSize / pageSize;
        long last = processSize % pageSize;
        long frames = full + (last > 0 ? 1 : 0);
        long waste = last == 0 ? 0 : pageSize - last;
        System.out.printf("Process %d bytes, page size %d bytes%n", processSize, pageSize);
        System.out.printf("= %d full pages + %d bytes  ->  needs %d frames%n", full, last, frames);
        System.out.printf("Internal fragmentation in the last frame: %d - %d = %d bytes%n", pageSize, last, waste);
        int show = (int) Math.min(full, 6);
        StringBuilder strip = new StringBuilder();
        for (int i = 0; i < show; i++) strip.append("[####]");
        if (full > show) strip.append(" ... ").append(full - show).append(" more full ... ");
        if (last > 0) {
            int filled = (int) Math.max(1, Math.round(4.0 * last / pageSize));
            strip.append("[").append("#".repeat(filled)).append(".".repeat(4 - filled)).append("]");
        }
        System.out.println(strip + "   (. = wasted)");
        System.out.println("Worst case waste: 1 frame - 1 byte = " + (pageSize - 1) + "; average about half a page = " + pageSize / 2);
        System.out.println();
        TablePrinter t = new TablePrinter("Page size", "Average waste per process", "Pages for this process")
                .alignRight(1, 2);
        for (long ps : new long[]{512, 2048, 8192, 4L << 20}) {
            t.addRow(ps >= 1 << 20 ? (ps >> 20) + " MB" : ps >= 1024 ? (ps >> 10) + " KB" : ps + " B",
                    ps / 2 + " B", (processSize + ps - 1) / ps);
        }
        t.print();
        System.out.println("Smaller pages waste less inside the last frame, but need more page-table entries.");
    }

    // ---------- shared pages ----------

    public static void sharedPages() {
        int n = 4;                                   // 16-byte pages
        MMU mmu = new MMU(6, n);                     // 4 pages per process
        FrameManager fm = new FrameManager(12);
        int[] code = {fm.allocate("editor code page 0 (shared)"), fm.allocate("editor code page 1 (shared)"),
                fm.allocate("editor code page 2 (shared)")};
        PageTable p1 = new PageTable(4);
        PageTable p2 = new PageTable(4);
        for (int p = 0; p < 3; p++) {
            p1.set(p, code[p], "RX");
            p2.set(p, code[p], "RX");
        }
        p1.set(3, fm.allocate("P1 data (private)"), "RW");
        p2.set(3, fm.allocate("P2 data (private)"), "RW");
        TablePrinter t = new TablePrinter("Page", "P1 frame", "P2 frame", "Prot");
        for (int p = 0; p < 4; p++) {
            boolean shared = p1.entries[p].frame == p2.entries[p].frame;
            t.addRow(p, p1.entries[p].frame + (shared ? "*" : ""), p2.entries[p].frame + (shared ? "*" : ""),
                    p1.entries[p].prot);
        }
        System.out.println("Two processes run the same editor. * = shared frame (read + execute only).");
        t.print();
        System.out.println();
        fm.print();
        System.out.println("Frames used: 5   (without sharing: 2 x 4 = 8)");
        System.out.println();
        System.out.println("P1 writes to its data page (page 3):");
        mmu.translate(p1, 3 * 16 + 5, 'W', true);
        System.out.println("P1 tries to write into the shared code (page 0):");
        mmu.translate(p1, 5, 'W', true);
    }
}
