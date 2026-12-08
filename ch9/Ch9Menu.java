package ch9;

import common.Input;

/** Chapter 9 menu: main memory. */
public final class Ch9Menu {

    private final Input in;

    public Ch9Menu(Input in) {
        this.in = in;
    }

    public void run() {
        while (true) {
            int c = in.menu("Chapter 9: Main Memory",
                    "Base/limit registers and the relocation register",
                    "Address binding: compile time vs load time vs execution time",
                    "First-fit vs best-fit vs worst-fit (same holes and requests)",
                    "Interactive variable-partition memory (alloc / free / compact)",
                    "50-percent rule (random workload)",
                    "Internal fragmentation with paging",
                    "Paging: the slide example (translate every address)",
                    "Paging: page number and offset for a list of addresses",
                    "Paging: free frames, valid-invalid bit and protection",
                    "TLB simulation (hits, misses, LRU, ASIDs)",
                    "Effective access time (EAT) table",
                    "Shared pages",
                    "Two-level (hierarchical) paging",
                    "Hashed page table",
                    "Inverted page table",
                    "Swapping time");
            if (c == 0) return;
            try {
                switch (c) {
                    case 1: relocation(); break;
                    case 2: Relocation.bindingDemo(in.readInt("Offset of the variable", 100, 0, 1_000_000),
                            in.readInt("Start address the compiler assumed", 5000, 0, 1_000_000),
                            in.readInt("Where the loader actually loads it", 8000, 0, 1_000_000),
                            in.readInt("Where the OS later moves it", 12000, 0, 1_000_000)); break;
                    case 3: fits(); break;
                    case 4: interactive(); break;
                    case 5: HoleAllocator.fiftyPercentRule(in.readInt("Memory size", 1000, 100, 1_000_000),
                            in.readInt("Operations", 5000, 10, 10_000_000), in.readInt("Largest request", 100, 1, 100_000),
                            in.readInt("Random seed", 42)); break;
                    case 6: Paging.fragmentation(in.readInt("Process size (bytes)", 72766, 1, Integer.MAX_VALUE),
                            powerOfTwo("Page size (bytes)", 2048)); break;
                    case 7: slidePaging(); break;
                    case 8: addressList(); break;
                    case 9: protection(); break;
                    case 10: tlb(); break;
                    case 11: TLBSim.eatTable(in.readDouble("Memory access time (ns)", 10),
                            toDoubles(in.readInts("Hit ratios in percent", new int[]{50, 80, 90, 99}))); break;
                    case 12: Paging.sharedPages(); break;
                    case 13: PageTables.twoLevelDemo(Bits.parseList(in.line("Addresses to translate (decimal or 0x hex)",
                            "0x00002ABC 0x01388123 0xFFFFF004 0x00400000"))); break;
                    case 14: hashed(); break;
                    case 15: inverted(); break;
                    case 16: PageTables.swapDemo(in.readDouble("Size swapped out (MB)", 100), in.readDouble("Size swapped in (MB)", 100),
                            in.readDouble("Transfer rate (MB/s)", 50), in.readDouble("Memory actually in use (MB)", 30)); break;
                    default: break;
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("Input problem: " + e.getMessage());
            }
            in.pause();
        }
    }

    private int powerOfTwo(String prompt, int def) {
        while (true) {
            int v = in.readInt(prompt, def, 1, 1 << 30);
            if (Integer.bitCount(v) == 1) return v;
            if (in.isEof()) return def;
            System.out.println("  Page sizes are powers of 2 (512, 1024, 2048, 4096 ...).");
        }
    }

    private static double[] toDoubles(int[] pct) {
        double[] d = new double[pct.length];
        for (int i = 0; i < pct.length; i++) d[i] = pct[i] / 100.0;
        return d;
    }

    private void relocation() {
        long base = in.readInt("Relocation (base) register", 14000, 0, Integer.MAX_VALUE);
        long limit = in.readInt("Limit register", 3000, 1, Integer.MAX_VALUE);
        long[] addrs = Bits.parseList(in.line("Logical addresses to translate", "346 0 2999 3000"));
        long moveTo = in.readInt("New base after the OS moves the process", 50000, 0, Integer.MAX_VALUE);
        long other = in.readInt("Base of a second process B", 90000, 0, Integer.MAX_VALUE);
        Relocation.mmuDemo(base, limit, addrs, moveTo, other);
    }

    private void fits() {
        int[] holes = {100, 500, 200, 300, 600};
        int[] reqs = {212, 417, 112, 426};
        if (!in.useExample("holes 100 500 200 300 600 KB, requests 212 417 112 426 KB")) {
            holes = in.readInts("Hole sizes in address order", new int[]{300, 600, 350, 200, 750, 125});
            reqs = in.readInts("Requests in arrival order", new int[]{115, 500, 358, 200, 375});
        }
        HoleAllocator.compareFits(holes, reqs);
    }

    private void interactive() {
        int total = in.readInt("Memory size", 1000, 10, 1_000_000);
        int os = in.readInt("OS size (low memory)", 100, 0, total - 1);
        int f = in.readInt("Strategy: 1 = first-fit, 2 = best-fit, 3 = worst-fit", 1, 1, 3);
        HoleAllocator a = new HoleAllocator(total, os, HoleAllocator.Fit.values()[f - 1]);
        System.out.println("Commands: 'alloc P1 200', 'free P1', 'compact', 'show', empty line = stop.");
        a.print();
        if (in.isEof()) {
            for (String cmd : new String[]{"alloc P1 200", "alloc P2 300", "alloc P3 150", "free P2", "alloc P4 350", "compact", "alloc P4 350"})
                runCommand(a, cmd);
            return;
        }
        while (true) {
            String cmd = in.line("Command", "");
            if (cmd.isEmpty()) break;
            runCommand(a, cmd);
        }
    }

    private void runCommand(HoleAllocator a, String cmd) {
        System.out.println("> " + cmd);
        String[] p = cmd.trim().split("\\s+");
        try {
            switch (p[0].toLowerCase()) {
                case "alloc": a.allocate(p[1].toUpperCase(), Integer.parseInt(p[2])); break;
                case "free": a.free(p[1].toUpperCase()); break;
                case "compact": a.compact(); break;
                case "show": break;
                default: System.out.println("Unknown command"); return;
            }
        } catch (RuntimeException e) {
            System.out.println("Use: alloc P1 200 | free P1 | compact | show");
            return;
        }
        a.print();
    }

    private void slidePaging() {
        int m = 4, n = 2;
        long[] frames = {5, 6, 1, 2};
        if (!in.useExample("m = 4 bits, page size 4 bytes, page table 5 6 1 2")) {
            m = in.readInt("Logical address bits m", 4, 1, 16);
            n = in.readInt("Offset bits n (page size 2^n)", 2, 0, m);
            int pages = 1 << (m - n);
            int[] def = new int[pages];
            for (int i = 0; i < pages; i++) def[i] = (i * 3 + 1) % (pages * 2);
            int[] f = in.readInts("Frame for each of the " + pages + " pages", def, pages);
            frames = new long[pages];
            for (int i = 0; i < pages; i++) frames[i] = f[i];
        }
        Paging.slideExample(m, n, frames);
        System.out.println("(Slide check: logical 13 -> physical 9)");
    }

    private void addressList() {
        int ps = powerOfTwo("Page size (bytes)", 1024);
        long[] a = Bits.parseList(in.line("Logical addresses", "2375 19366 30000 256 16385"));
        Paging.translateList(ps, a);
    }

    private void protection() {
        Paging.FrameManager fm = new Paging.FrameManager(8);
        fm.take(0, "OS");
        System.out.println("Physical memory: 8 frames of 1 KB. Frame 0 belongs to the OS.");
        fm.print();
        Paging.PageTable pt = new Paging.PageTable(8);
        int pages = in.readInt("Pages in the new process P1 (page table has 8 entries)", 5, 1, 7);
        fm.load("P1", pages, pt);
        pt.entries[0].prot = "RX";            // code page: read/execute only
        System.out.println();
        System.out.println("After loading P1 (page 0 is code: read/execute only):");
        fm.print();
        pt.print("P1's page table (entries past the program are invalid 'i'):");
        Paging.MMU mmu = new Paging.MMU(13, 10, 13);
        System.out.println();
        String[] tests = in.line("Accesses as address:R/W/X", "100:R 100:W 2100:W 4200:R 6000:R 9000:R").trim().split("\\s+");
        for (String t : tests) {
            String[] parts = t.split(":");
            char acc = parts.length > 1 ? Character.toUpperCase(parts[1].charAt(0)) : 'R';
            System.out.print(acc + " ");
            mmu.translate(pt, Bits.parse(parts[0]), acc, true);
        }
    }

    private void tlb() {
        String refs = "A:0 A:1 A:0 A:2 A:3 A:0 B:0 B:1 A:0 A:1 A:4 A:0";
        if (!in.useExample("process:page references " + refs)) {
            refs = in.line("References as process:page", refs);
        }
        int size = in.readInt("TLB entries", 3, 1, 64);
        double mem = in.readDouble("Memory access time (ns)", 10);
        String[] r = refs.trim().split("\\s+");
        System.out.println("\n--- with ASIDs ---");
        TLBSim.run(r, size, true, mem);
        System.out.println("\n--- without ASIDs (flush on every context switch) ---");
        TLBSim.run(r, size, false, mem);
        System.out.println();
        System.out.println("Slide formula check: 80% -> " + TLBSim.eat(0.80, 10) + " ns, 99% -> "
                + String.format("%.1f", TLBSim.eat(0.99, 10)) + " ns (memory 10 ns)");
    }

    private void hashed() {
        int buckets = in.readInt("Buckets", 5, 1, 1000);
        long[] vpns = Bits.parseList(in.line("Virtual pages to map", "3 8 13 21 7 18 4"));
        long[] look = Bits.parseList(in.line("Pages to look up", "13 3 21 9"));
        PageTables.hashedDemo(buckets, vpns, look);
    }

    private void inverted() {
        int frames = in.readInt("Physical frames", 10, 1, 1000);
        int procs = in.readInt("Processes", 3, 1, 50);
        int pages = in.readInt("Pages per process", 5, 1, 1000);
        int[] l = in.readInts("Lookups as pid page pid page ...", new int[]{2, 3, 3, 4, 1, 1, 3, 0});
        int[][] lookups = new int[l.length / 2][2];
        for (int i = 0; i + 1 < l.length; i += 2) lookups[i / 2] = new int[]{l[i], l[i + 1]};
        PageTables.invertedDemo(frames, procs, pages, lookups, in.readInt("Random seed", 7));
    }
}
