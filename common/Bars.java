package common;

/** Horizontal text bar charts:  q=1  ########### 11.00 */
public final class Bars {

    private Bars() {
    }

    public static void print(String[] labels, double[] values, int maxWidth) {
        double top = 0;
        int labelWidth = 0;
        for (int i = 0; i < values.length; i++) {
            top = Math.max(top, values[i]);
            labelWidth = Math.max(labelWidth, labels[i].length());
        }
        for (int i = 0; i < values.length; i++) {
            int n = top == 0 ? 0 : (int) Math.round(values[i] / top * maxWidth);
            String num = values[i] == Math.rint(values[i])
                    ? String.valueOf((long) values[i])
                    : String.format("%.2f", values[i]);
            System.out.println(pad(labels[i], labelWidth) + "  " + "#".repeat(n) + " " + num);
        }
    }

    public static void print(String[] labels, double[] values) {
        print(labels, values, 40);
    }

    public static void print(String[] labels, int[] values) {
        double[] d = new double[values.length];
        for (int i = 0; i < values.length; i++) d[i] = values[i];
        print(labels, d, 40);
    }

    private static String pad(String s, int w) {
        return s.length() >= w ? s : s + " ".repeat(w - s.length());
    }
}
