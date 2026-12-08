package common;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * All keyboard input for the menus. Every prompt shows a default in [brackets];
 * pressing Enter accepts it. Bad input is rejected and asked again.
 * If input runs out (for example when a file is piped in), defaults are used.
 */
public final class Input {

    private final Scanner sc;
    private boolean eof = false;

    public Input(InputStream in) {
        this.sc = new Scanner(in);
    }

    public boolean isEof() {
        return eof;
    }

    /** Reads one line; returns the default on Enter or end of input. */
    public String line(String prompt, String def) {
        System.out.print(prompt + (def.isEmpty() ? "" : " [" + def + "]") + ": ");
        if (!sc.hasNextLine()) {
            eof = true;
            System.out.println(def);
            return def;
        }
        String s = sc.nextLine().trim();
        return s.isEmpty() ? def : s;
    }

    public int readInt(String prompt, int def) {
        while (true) {
            String s = line(prompt, String.valueOf(def));
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                if (eof) return def;
                System.out.println("  Please enter a whole number.");
            }
        }
    }

    public int readInt(String prompt, int def, int min, int max) {
        while (true) {
            int v = readInt(prompt, def);
            if (v >= min && v <= max) return v;
            if (eof) return def;
            System.out.println("  Please enter a number from " + min + " to " + max + ".");
        }
    }

    public double readDouble(String prompt, double def) {
        while (true) {
            String s = line(prompt, String.valueOf(def));
            try {
                return Double.parseDouble(s);
            } catch (NumberFormatException e) {
                if (eof) return def;
                System.out.println("  Please enter a number (e.g. 0.5).");
            }
        }
    }

    public boolean yesNo(String prompt, boolean def) {
        while (true) {
            String s = line(prompt + " (y/n)", def ? "y" : "n").toLowerCase();
            if (s.startsWith("y")) return true;
            if (s.startsWith("n")) return false;
            System.out.println("  Please answer y or n.");
        }
    }

    /** Numbers separated by spaces or commas, e.g. "6 4 6 4" or "1,0,2". */
    public int[] readInts(String prompt, int[] def) {
        while (true) {
            String s = line(prompt, join(def));
            try {
                return parseInts(s);
            } catch (NumberFormatException e) {
                if (eof) return def;
                System.out.println("  Please enter whole numbers separated by spaces.");
            }
        }
    }

    public int[] readInts(String prompt, int[] def, int expectedLength) {
        while (true) {
            int[] v = readInts(prompt, def);
            if (v.length == expectedLength) return v;
            if (eof) return def;
            System.out.println("  Please enter exactly " + expectedLength + " numbers.");
        }
    }

    public static int[] parseInts(String s) {
        s = s.trim();
        if (s.isEmpty()) return new int[0];
        String[] parts = s.split("[,\\s]+");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) out[i] = Integer.parseInt(parts[i]);
        return out;
    }

    public static String join(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(a[i]);
        }
        return sb.toString();
    }

    /** Prints a numbered menu and returns the choice (0 = back / quit). */
    public int menu(String title, String... options) {
        System.out.println();
        System.out.println("=== " + title + " ===");
        for (int i = 0; i < options.length; i++) {
            System.out.printf("%3d. %s%n", i + 1, options[i]);
        }
        System.out.println("  0. Back");
        if (eof) return 0;
        int c = readInt("Choose", 0, 0, options.length);
        return eof && c == 0 ? 0 : c;
    }

    /** "Use the slide example?" Enter = yes. */
    public boolean useExample(String exampleName) {
        return yesNo("Use the slide example (" + exampleName + ")? Answer n to type your own", true);
    }

    public void pause() {
        if (eof) return;
        line("Press Enter to continue", "");
    }

    // ---------- larger inputs ----------

    /**
     * Reads processes one per line: "arrival burst" or "arrival burst priority".
     * Names are P1, P2, ...
     */
    public List<Process> readProcesses(boolean withPriority, List<Process> def) {
        int n = readInt("How many processes", def.size(), 1, 26);
        List<Process> out = new ArrayList<>();
        String fmt = withPriority ? "arrival burst priority" : "arrival burst";
        System.out.println("  Enter each process as: " + fmt);
        for (int i = 0; i < n; i++) {
            Process d = i < def.size() ? def.get(i) : new Process("P" + (i + 1), 0, 5, 1);
            int[] defVals = withPriority
                    ? new int[]{d.arrival, d.burst, d.priority}
                    : new int[]{d.arrival, d.burst};
            while (true) {
                int[] v = readInts("  P" + (i + 1), defVals, defVals.length);
                if (v[1] <= 0 || v[0] < 0) {
                    System.out.println("  Arrival must be >= 0 and burst > 0.");
                    if (eof) v = defVals; else continue;
                }
                out.add(new Process("P" + (i + 1), v[0], v[1], withPriority ? v[2] : 0));
                break;
            }
        }
        return out;
    }

    /** Reads an n x m matrix, one row per line. */
    public int[][] readMatrix(String name, String[] rowNames, int cols, int[][] def) {
        int[][] m = new int[rowNames.length][];
        System.out.println("  " + name + ": one row per line, " + cols + " numbers each");
        for (int i = 0; i < rowNames.length; i++) {
            int[] d = def != null && i < def.length ? def[i] : new int[cols];
            m[i] = readInts("  " + rowNames[i], d, cols);
        }
        return m;
    }

    public static String[] names(String prefix, int n, int startAt) {
        String[] s = new String[n];
        for (int i = 0; i < n; i++) s[i] = prefix + (i + startAt);
        return s;
    }

}
