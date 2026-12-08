package common;

import java.util.ArrayList;
import java.util.List;

/**
 * Records which process ran when, and prints it as a text Gantt chart:
 *
 *   | P2 | P3 |           P1           |
 *   0    3    6                        30
 *
 * Long charts wrap onto several lines.
 */
public class GanttChart {

    public static final String IDLE = "idle";
    private static final int MAX_LINE = 110;

    /** One continuous stretch of one process on the CPU. */
    public static class Slice {
        public final String id;
        public final int from;
        public int to;

        Slice(String id, int from, int to) {
            this.id = id;
            this.from = from;
            this.to = to;
        }

        public int length() {
            return to - from;
        }
    }

    private final List<Slice> slices = new ArrayList<>();
    private final int scale;

    public GanttChart(int scale) {
        this.scale = Math.max(1, scale);
    }

    public GanttChart() {
        this(2);
    }

    public List<Slice> slices() {
        return slices;
    }

    public void add(String id, int from, int to) {
        if (to <= from) return;
        if (slices.isEmpty()) {
            slices.add(new Slice(id, from, to));
            return;
        }
        Slice last = slices.get(slices.size() - 1);
        if (last.id.equals(id) && last.to == from) {
            last.to = to;                                  // same process continues
        } else {
            if (from > last.to) slices.add(new Slice(IDLE, last.to, from));   // fill a gap
            slices.add(new Slice(id, from, to));
        }
    }

    /** Switches between different real processes. Idle time is skipped. */
    public int contextSwitches() {
        int count = 0;
        String previous = null;
        for (Slice s : slices) {
            if (s.id.equals(IDLE)) continue;
            if (previous != null && !s.id.equals(previous)) count++;
            previous = s.id;
        }
        return count;
    }

    public int endTime() {
        return slices.isEmpty() ? 0 : slices.get(slices.size() - 1).to;
    }

    public void print() {
        if (slices.isEmpty()) {
            System.out.println("(empty chart)");
            return;
        }
        StringBuilder bar = new StringBuilder();
        StringBuilder ruler = new StringBuilder();
        for (Slice s : slices) {
            int w = Math.max(s.length() * scale, s.id.length() + 2);
            String barPart = "|" + center(s.id, w);
            String rulerPart = padRight(String.valueOf(s.from), w + 1);
            if (bar.length() + barPart.length() > MAX_LINE && bar.length() > 0) {
                // wrap: close this line and start a new one
                System.out.println(bar + "|");
                System.out.println(ruler.toString() + s.from);
                System.out.println();
                bar.setLength(0);
                ruler.setLength(0);
            }
            bar.append(barPart);
            ruler.append(rulerPart);
        }
        System.out.println(bar + "|");
        System.out.println(ruler.toString() + endTime());
    }

    static String center(String text, int width) {
        if (text.length() >= width) return text;
        int total = width - text.length();
        int left = total / 2;
        int right = total - left;
        return " ".repeat(left) + text + " ".repeat(right);
    }

    static String padRight(String text, int width) {
        return text.length() >= width ? text : text + " ".repeat(width - text.length());
    }
}
