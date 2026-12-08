package common;

/**
 * Prints events in one column per thread, so interleaving is easy to see.
 *
 * Real threads (Ch 6, 7): trace.log(i, "IN CS")            -> wall-clock ms since start
 * Simulations (Ch 5, 8):  trace.log(time, i, "preempted")  -> your simulated clock
 */
public class TraceLog {

    private final String[] names;
    private final int colWidth;
    private final long startNanos;
    private volatile boolean enabled = true;

    public TraceLog(String[] names, int colWidth) {
        this.names = names;
        this.colWidth = colWidth;
        this.startNanos = System.nanoTime();
    }

    public TraceLog(String... names) {
        this(names, 20);
    }

    public void setEnabled(boolean on) {
        enabled = on;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public synchronized void printHeader() {
        StringBuilder line = new StringBuilder(padRight("time", 8));
        for (String n : names) {
            line.append("| ").append(padRight(n, colWidth));
        }
        line.append("|");
        System.out.println(line);
        System.out.println("-".repeat(line.length()));
    }

    /** For real threads: timestamp is milliseconds since this TraceLog was created. */
    public synchronized void log(int col, String message) {
        if (!enabled) {
            return;
        }
        long ms = (System.nanoTime() - startNanos) / 1_000_000;
        System.out.println(buildLine(ms, col, message));
    }

    /** For simulations: you supply the time. */
    public synchronized void log(long simTime, int col, String message) {
        if (!enabled) {
            return;
        }
        System.out.println(buildLine(simTime, col, message));
    }

    // ---------- helpers ----------

    private String buildLine(long time, int col, String message) {
        if (col < 0 || col >= names.length) {
            throw new IllegalArgumentException("No column " + col);
        }
        String text = names[col] + ": " + message;
        StringBuilder line = new StringBuilder(padRight("t=" + padLeft(String.valueOf(time), 4), 8));
        for (int c = 0; c < names.length; c++) {
            String cell = (c == col) ? fit(text, colWidth) : "";
            line.append("| ").append(padRight(cell, colWidth));
        }
        return line.append("|").toString();
    }

    private static String fit(String text, int width) {
        return text.length() <= width ? text : text.substring(0, width - 1) + "~";
    }

    private static String padRight(String text, int width) {
        return text.length() >= width ? text : text + " ".repeat(width - text.length());
    }

    private static String padLeft(String text, int width) {
        return text.length() >= width ? text : " ".repeat(width - text.length()) + text;
    }
}
