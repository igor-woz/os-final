package common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws memory as a horizontal bar, one character per 'unitsPerChar' addresses.
 *   '#' = OS, '.' = hole, 'A', 'B', ... = processes (see the legend line).
 *
 * Usage:
 *   MemoryMap map = new MemoryMap(100, 5);
 *   map.print(blocks);
 */
public class MemoryMap {

    private final int total;
    private final int unit;
    private final Map<String, Character> letters = new LinkedHashMap<>();
    private char nextLetter = 'A';

    public MemoryMap(int totalSize, int unitsPerChar) {
        if (totalSize <= 0 || unitsPerChar <= 0) {
            throw new IllegalArgumentException("Sizes must be positive");
        }
        this.total = totalSize;
        this.unit = unitsPerChar;
    }

    public void print(List<Block> blocks) {
        int chars = (total + unit - 1) / unit;           // round up so the end is covered
        StringBuilder bar = new StringBuilder();
        for (int pos = 0; pos < chars; pos++) {
            Block b = blockAt(pos * unit, blocks);
            bar.append(b == null ? '?' : letterFor(b.owner));
        }
        System.out.println(ruler(chars));
        System.out.println(bar);
        System.out.println(legend(blocks));
        System.out.println(stats(blocks));
    }

    // ---------- helpers ----------

    private char letterFor(String owner) {
        if (owner == null) {
            return '.';
        }
        if (owner.equals("OS")) {
            return '#';
        }
        if (owner.equals("busy")) {      // memory used by others (textbook hole exercises)
            return '=';
        }
        Character c = letters.get(owner);
        if (c == null) {
            c = nextLetter;
            letters.put(owner, c);
            // A..Z, then a..z, then '*' for anything beyond that
            nextLetter = nextLetter == 'Z' ? 'a' : (nextLetter == 'z' || nextLetter == '*' ? '*' : (char) (nextLetter + 1));
        }
        return c;
    }

    private static Block blockAt(int address, List<Block> blocks) {
        for (Block b : blocks) {
            if (b.start <= address && address < b.end()) {
                return b;
            }
        }
        return null;
    }

    private String ruler(int chars) {
        StringBuilder line = new StringBuilder();
        for (int pos = 0; pos < chars; pos += 10) {
            String label = String.valueOf(pos * unit);
            line.append(label).append(" ".repeat(Math.max(1, 10 - label.length())));
        }
        line.append(total);
        return line.toString();
    }

    private String legend(List<Block> blocks) {
        StringBuilder text = new StringBuilder("# = OS   . = hole");
        for (Block b : blocks) {
            if ("busy".equals(b.owner)) {
                text.append("   = = in use (not part of the exercise)");
                break;
            }
        }
        for (Map.Entry<String, Character> e : letters.entrySet()) {
            int size = 0;
            for (Block b : blocks) {
                if (e.getKey().equals(b.owner)) {
                    size += b.size;
                }
            }
            if (size > 0) {   // skip processes that have been freed
                text.append("   ").append(e.getValue()).append(" = ")
                    .append(e.getKey()).append(" (").append(size).append(")");
            }
        }
        return text.toString();
    }

    private static String stats(List<Block> blocks) {
        int holes = 0, largest = 0, free = 0;
        for (Block b : blocks) {
            if (b.isHole()) {
                holes++;
                free += b.size;
                largest = Math.max(largest, b.size);
            }
        }
        return "holes: " + holes + "   largest: " + largest + "   total free: " + free;
    }
}
