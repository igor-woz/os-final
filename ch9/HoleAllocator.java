package ch9;

import common.Block;
import common.MemoryMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Contiguous allocation with variable partitions: first-fit, best-fit, worst-fit,
 * freeing with coalescing, and compaction.
 */
public class HoleAllocator {

    public enum Fit { FIRST, BEST, WORST }

    final List<Block> blocks = new ArrayList<>();   // sorted by start
    final int total;
    final Fit fit;
    final MemoryMap map;
    boolean quiet = false;

    /** Memory of 'total' units with the OS in the first 'osSize' units. */
    public HoleAllocator(int total, int osSize, Fit fit) {
        this.total = total;
        this.fit = fit;
        if (osSize > 0) blocks.add(new Block(0, osSize, "OS"));
        blocks.add(new Block(osSize, total - osSize, null));
        this.map = new MemoryMap(total, Math.max(1, (total + 99) / 100));
    }

    /**
     * Textbook style: only the holes are given, in address order. Each hole is separated
     * by a used block ("busy") so holes never merge.
     */
    public HoleAllocator(int[] holes, Fit fit) {
        this.fit = fit;
        int addr = 0;
        int gap = 50;
        for (int h : holes) {
            blocks.add(new Block(addr, gap, "busy"));
            addr += gap;
            blocks.add(new Block(addr, h, null));
            addr += h;
        }
        blocks.add(new Block(addr, gap, "busy"));
        addr += gap;
        this.total = addr;
        this.map = new MemoryMap(total, Math.max(1, (total + 99) / 100));
    }

    public int totalFree() {
        int s = 0;
        for (Block b : blocks) if (b.isHole()) s += b.size;
        return s;
    }

    public int totalAllocated() {
        int s = 0;
        for (Block b : blocks) if (!b.isHole() && !"OS".equals(b.owner) && !"busy".equals(b.owner)) s += b.size;
        return s;
    }

    String holeList() {
        StringBuilder sb = new StringBuilder();
        for (Block b : blocks) if (b.isHole()) sb.append(sb.length() > 0 ? ", " : "").append(b.size);
        return "[" + sb + "]";
    }

    Block choose(int size) {
        Block best = null;
        for (Block b : blocks) {
            if (!b.isHole() || b.size < size) continue;
            if (fit == Fit.FIRST) return b;
            if (best == null || (fit == Fit.BEST ? b.size < best.size : b.size > best.size)) best = b;
        }
        return best;
    }

    public boolean allocate(String pid, int size) {
        Block hole = choose(size);
        if (hole == null) {
            if (!quiet) {
                int free = totalFree();
                System.out.println(pid + " needs " + size + ": FAIL, no hole is big enough. Holes " + holeList()
                        + (free >= size ? "  <- external fragmentation: " + free + " free in total" : ""));
            }
            return false;
        }
        int before = hole.size;
        int idx = blocks.indexOf(hole);
        if (hole.size > size) blocks.add(idx + 1, new Block(hole.start + size, hole.size - size, null));
        hole.size = size;
        hole.owner = pid;
        if (!quiet) System.out.println(pid + " needs " + size + ": " + fit + "-fit picks the hole of " + before
                + " at " + hole.start + ", leftover hole " + (before - size) + ".  Holes now " + holeList());
        return true;
    }

    public boolean free(String pid) {
        for (Block b : blocks) {
            if (pid.equals(b.owner)) {
                b.owner = null;
                coalesce();
                if (!quiet) System.out.println("free " + pid + ": holes now " + holeList() + " (adjacent holes merged)");
                return true;
            }
        }
        if (!quiet) System.out.println("No process " + pid);
        return false;
    }

    void coalesce() {
        for (int i = 0; i + 1 < blocks.size(); ) {
            Block a = blocks.get(i), b = blocks.get(i + 1);
            if (a.isHole() && b.isHole()) {
                a.size += b.size;
                blocks.remove(i + 1);
            } else {
                i++;
            }
        }
    }

    /** Slides every process down to low memory; all free space becomes one hole at the end. */
    public void compact() {
        List<Block> moved = new ArrayList<>();
        int next = 0;
        for (Block b : blocks) {
            if (b.isHole()) continue;
            if (b.start != next) {
                System.out.println("  " + b.owner + ": base " + b.start + " -> " + next + "   (relocation register updated)");
                b.start = next;
            }
            moved.add(b);
            next += b.size;
        }
        if (next < total) moved.add(new Block(next, total - next, null));
        blocks.clear();
        blocks.addAll(moved);
        System.out.println("Compaction done. Holes now " + holeList());
    }

    public void print() {
        map.print(blocks);
    }

    /** Textbook exercise: run every strategy on the same holes and requests. */
    public static void compareFits(int[] holes, int[] requests) {
        for (Fit f : Fit.values()) {
            System.out.println();
            System.out.println("----- " + f + "-fit -----");
            HoleAllocator a = new HoleAllocator(holes, f);
            int failed = 0;
            for (int i = 0; i < requests.length; i++) if (!a.allocate("P" + (i + 1), requests[i])) failed++;
            a.print();
            System.out.println(f + "-fit: " + failed + " request(s) could not be placed.");
        }
    }

    /**
     * 50-percent rule (first-fit): at steady state, the number of holes is about half the
     * number of allocated blocks. If holes and blocks have similar average sizes, that is
     * 0.5N lost for N allocated, so about 1/3 of memory is unusable.
     */
    public static void fiftyPercentRule(int memory, int ops, int maxRequest, long seed) {
        HoleAllocator a = new HoleAllocator(memory, 0, Fit.FIRST);
        a.quiet = true;
        Random rng = new Random(seed);
        List<String> live = new ArrayList<>();
        int pid = 0;
        double sumRatio = 0, sumFreeFrac = 0;
        int samples = 0, refused = 0;
        // Memory under pressure: every step is a new request; when it does not fit,
        // random processes finish (are freed) until it does. Measure after the warm-up.
        for (int k = 0; k < ops; k++) {
            String name = "P" + (++pid);
            int size = 1 + rng.nextInt(maxRequest);
            boolean counted = false;
            while (!a.allocate(name, size)) {
                if (!counted && a.totalFree() >= size) {
                    refused++;
                    counted = true;
                }
                a.free(live.remove(rng.nextInt(live.size())));
            }
            live.add(name);
            if (k > ops / 10) {
                int holes = 0;
                for (Block b : a.blocks) if (b.isHole()) holes++;
                sumRatio += holes / (double) live.size();
                sumFreeFrac += a.totalFree() / (double) memory;
                samples++;
            }
        }
        System.out.println("Memory " + memory + ", " + ops + " random operations, requests 1.." + maxRequest + ", first-fit");
        if (samples == 0) {
            System.out.println("Too few operations to measure; use more.");
            return;
        }
        System.out.printf("Average holes per allocated block: %.2f   (50-percent rule: about 0.5)%n", sumRatio / samples);
        System.out.printf("Average share of memory sitting in holes: %.0f%%   (rule of thumb: up to about 1/3)%n",
                100 * sumFreeFrac / samples);
        System.out.println("Requests refused although enough memory was free in total: " + refused
                + "   (external fragmentation)");
        System.out.println("Final memory:");
        a.print();
    }
}
