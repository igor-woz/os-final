package ch8;

/** Small vector/matrix helpers for the Banker's and detection algorithms. */
public final class Vec {

    private Vec() {
    }

    public static int[] copy(int[] a) {
        return a.clone();
    }

    /** Deep copy: clone() on a 2-D array copies only the outer array! */
    public static int[][] copy(int[][] m) {
        int[][] c = new int[m.length][];
        for (int i = 0; i < m.length; i++) c[i] = m[i].clone();
        return c;
    }

    public static int[] add(int[] a, int[] b) {
        int[] c = new int[a.length];
        for (int j = 0; j < a.length; j++) c[j] = a[j] + b[j];
        return c;
    }

    public static int[] sub(int[] a, int[] b) {
        int[] c = new int[a.length];
        for (int j = 0; j < a.length; j++) c[j] = a[j] - b[j];
        return c;
    }

    /** a <= b in EVERY column. */
    public static boolean le(int[] a, int[] b) {
        for (int j = 0; j < a.length; j++) if (a[j] > b[j]) return false;
        return true;
    }

    public static boolean isZero(int[] a) {
        for (int v : a) if (v != 0) return false;
        return true;
    }

    /** Explains which columns fail a <= b, e.g. "A 7 > 2, C 3 > 0". */
    public static String whyNotLe(int[] a, int[] b, String[] names) {
        StringBuilder sb = new StringBuilder();
        for (int j = 0; j < a.length; j++) {
            if (a[j] > b[j]) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(names[j]).append(' ').append(a[j]).append(" > ").append(b[j]);
            }
        }
        return sb.toString();
    }

    public static String fmt(int[] a) {
        StringBuilder sb = new StringBuilder("(");
        for (int j = 0; j < a.length; j++) {
            if (j > 0) sb.append(',');
            sb.append(a[j]);
        }
        return sb.append(')').toString();
    }

    public static String[] letters(int m) {
        String[] s = new String[m];
        for (int j = 0; j < m; j++) s[j] = String.valueOf((char) ('A' + j));
        return s;
    }
}
