package common;

import java.util.ArrayList;
import java.util.List;

/**
 * Prints rows of values as an aligned text table.
 *
 * Usage:
 *   TablePrinter t = new TablePrinter("ID", "Burst", "Waiting", "TAT");
 *   t.addRow("P1", 24, 0, 24);
 *   t.addAverageRow("Avg", 2, 3);   // average columns 2 and 3
 *   t.print();
 */
public class TablePrinter {

    private final String[] headers;
    private final List<String[]> rows = new ArrayList<>();
    private final boolean[] rightAlign;

    public TablePrinter(String... headers) {
        if (headers.length == 0) {
            throw new IllegalArgumentException("A table needs at least one column");
        }
        this.headers = headers;
        this.rightAlign = new boolean[headers.length];
    }

    /** Right-align a column (nice for numbers). Returns this so calls can be chained. */
    public TablePrinter alignRight(int... columns) {
        for (int c : columns) {
            rightAlign[c] = true;
        }
        return this;
    }

    public void addRow(Object... cells) {
        if (cells.length != headers.length) {
            throw new IllegalArgumentException(
                    "Expected " + headers.length + " cells but got " + cells.length);
        }
        String[] strings = new String[cells.length];
        for (int i = 0; i < cells.length; i++) {
            strings[i] = format(cells[i]);
        }
        rows.add(strings);
    }

    /** Adds a row whose listed columns hold the mean of the numbers above them. */
    public void addAverageRow(String label, int... columns) {
        Object[] cells = new Object[headers.length];
        for (int c = 0; c < cells.length; c++) {
            cells[c] = "";
        }
        cells[0] = label;
        for (int c : columns) {
            double sum = 0;
            int count = 0;
            for (String[] row : rows) {
                try {
                    sum += Double.parseDouble(row[c]);
                    count++;
                } catch (NumberFormatException ignored) {
                    // skip non-numeric cells
                }
            }
            cells[c] = count == 0 ? "" : sum / count;
        }
        addRow(cells);
    }

    public void print() {
        int[] widths = columnWidths();
        System.out.println(joinRow(headers, widths));
        System.out.println(separator(widths));
        for (String[] row : rows) {
            System.out.println(joinRow(row, widths));
        }
    }

    // ---------- helpers ----------

    private static String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Double || value instanceof Float) {
            return String.format("%.2f", ((Number) value).doubleValue());
        }
        if (value instanceof int[] arr) {          // handy for Banker vectors
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(' ');
                sb.append(arr[i]);
            }
            return sb.toString();
        }
        return value.toString();
    }

    private int[] columnWidths() {
        int[] widths = new int[headers.length];
        for (int c = 0; c < headers.length; c++) {
            widths[c] = headers[c].length();
        }
        for (String[] row : rows) {
            for (int c = 0; c < row.length; c++) {
                widths[c] = Math.max(widths[c], row[c].length());
            }
        }
        return widths;
    }

    private String joinRow(String[] cells, int[] widths) {
        StringBuilder line = new StringBuilder();
        for (int c = 0; c < cells.length; c++) {
            if (c > 0) {
                line.append(" | ");
            }
            line.append(rightAlign[c] ? padLeft(cells[c], widths[c]) : padRight(cells[c], widths[c]));
        }
        return line.toString();
    }

    private static String separator(int[] widths) {
        StringBuilder line = new StringBuilder();
        for (int c = 0; c < widths.length; c++) {
            if (c > 0) {
                line.append("-+-");
            }
            line.append("-".repeat(widths[c]));
        }
        return line.toString();
    }

    private static String padRight(String text, int width) {
        return text.length() >= width ? text : text + " ".repeat(width - text.length());
    }

    private static String padLeft(String text, int width) {
        return text.length() >= width ? text : " ".repeat(width - text.length()) + text;
    }
}
