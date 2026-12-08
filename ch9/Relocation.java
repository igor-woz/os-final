package ch9;

/** Base/limit protection, the relocation register, and address-binding times. */
public final class Relocation {

    private Relocation() {
    }

    /** MMU with a relocation (base) register and a limit register. */
    public static class MMU {
        long base;
        final long limit;

        public MMU(long base, long limit) {
            this.base = base;
            this.limit = limit;
        }

        public long translate(String who, long logical) {
            if (logical < 0 || logical >= limit) {
                System.out.printf("  %s: CPU %d -> TRAP: addressing error (limit is %d, so valid addresses are 0..%d)%n",
                        who, logical, limit, limit - 1);
                return -1;
            }
            long physical = logical + base;
            System.out.printf("  %s: CPU %d -> [%d < limit %d: OK] -> [MMU + %d] -> memory %d%n",
                    who, logical, logical, limit, base, physical);
            return physical;
        }

        public void relocate(long newBase) {
            System.out.println("  OS moves the process: relocation register " + base + " -> " + newBase);
            base = newBase;
        }
    }

    public static void mmuDemo(long base, long limit, long[] addresses, long newBase, long otherBase) {
        MMU a = new MMU(base, limit);
        System.out.println("Process A: base (relocation) = " + base + ", limit = " + limit);
        for (long addr : addresses) a.translate("A", addr);
        System.out.println();
        a.relocate(newBase);
        for (long addr : addresses) a.translate("A", addr);
        System.out.println("The program's own addresses never changed; only the register did.");
        System.out.println();
        MMU b = new MMU(otherBase, limit);
        System.out.println("Two processes using the same logical address at the same time:");
        a.translate("A", addresses[0]);
        b.translate("B", addresses[0]);
    }

    /** Compile-time vs load-time vs execution-time binding for one variable at 'offset'. */
    public static void bindingDemo(long offset, long compileBase, long loadBase, long moveTo) {
        long compiled = compileBase + offset;
        long loaded = loadBase + offset;
        System.out.println("A variable sits " + offset + " bytes from the start of the program.");
        System.out.println("Compiler assumed start " + compileBase + "  -> wrote address " + compiled);
        System.out.println("Loader loaded at " + loadBase + "        -> patched address to " + loaded);
        System.out.println("Execution-time binding keeps logical address " + offset + "; the MMU adds the base.");
        long[][] cases = {{loadBase}, {moveTo}};
        String[] labels = {"loaded at " + loadBase, "moved to " + moveTo + " while running"};
        for (int k = 0; k < 2; k++) {
            long base = cases[k][0];
            long correct = base + offset;
            System.out.println();
            System.out.println("--- program " + labels[k] + " (variable really at " + correct + ") ---");
            row("compile time", compiled, correct, "must recompile");
            row("load time", loaded, correct, "must reload");
            System.out.printf("  %-13s: CPU %d -> MMU + %d -> %d   OK%n", "execution", offset, base, offset + base);
        }
    }

    private static void row(String name, long used, long correct, String fix) {
        System.out.printf("  %-13s: uses %d%s%n", name, used, used == correct ? "   OK" : "   WRONG (" + fix + ")");
    }
}
