package ch5;

import common.TablePrinter;

/** Exponential averaging: tau(n+1) = alpha * t(n) + (1 - alpha) * tau(n). */
public class BurstPredictor {

    private final double alpha;
    private double tau;

    public BurstPredictor(double alpha, double tau0) {
        if (alpha < 0 || alpha > 1) throw new IllegalArgumentException("alpha must be in [0, 1]");
        this.alpha = alpha;
        this.tau = tau0;
    }

    /** Feeds one actual burst; returns the new prediction. */
    public double next(int actual) {
        tau = alpha * actual + (1 - alpha) * tau;
        return tau;
    }

    public static void demo(double alpha, double tau0, int[] bursts) {
        BurstPredictor bp = new BurstPredictor(alpha, tau0);
        TablePrinter t = new TablePrinter("n", "guess tau(n)", "actual t(n)", "error", "next guess tau(n+1)", "work")
                .alignRight(0, 1, 2, 3, 4);
        double guess = tau0;
        StringBuilder actualRow = new StringBuilder();
        StringBuilder guessRow = new StringBuilder();
        for (int n = 0; n < bursts.length; n++) {
            double newTau = bp.next(bursts[n]);
            String work = String.format("%.2f*%d + %.2f*%.2f", alpha, bursts[n], 1 - alpha, guess);
            t.addRow(n, guess, bursts[n], bursts[n] - guess, newTau, work);
            actualRow.append(String.format("%6d", bursts[n]));
            guessRow.append(String.format("%6.1f", guess));
            guess = newTau;
        }
        System.out.printf("alpha = %.2f, tau0 = %.2f%n%n", alpha, tau0);
        t.print();
        System.out.println();
        System.out.println("actual   " + actualRow);
        System.out.println("guess    " + guessRow);
        System.out.printf("Prediction for the next burst: %.2f%n", guess);
        if (alpha == 0) System.out.println("alpha = 0: history is ignored; the guess never changes.");
        if (alpha == 1) System.out.println("alpha = 1: only the last actual burst counts.");
    }
}
