package dev.kartografia.routing.bench;

import java.util.Arrays;

/** Small descriptive statistics. None of the methods modifies its input. */
public final class Statistics {

    private Statistics() {
    }

    public static double median(double[] values) {
        double[] sorted = sortedCopy(values);
        int n = sorted.length;
        return n % 2 == 1 ? sorted[n / 2] : (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0;
    }

    /** Nearest-rank percentile: the smallest value with at least p percent of the values at or below it. */
    public static double percentile(double[] values, double p) {
        if (p < 0 || p > 100) throw new IllegalArgumentException("percentile must be in [0, 100], got " + p);
        double[] sorted = sortedCopy(values);
        int rank = (int) Math.ceil(p * sorted.length / 100.0);
        return sorted[Math.min(Math.max(rank, 1), sorted.length) - 1];
    }

    public static double mean(double[] values) {
        if (values.length == 0) throw new IllegalArgumentException("no values");
        double sum = 0;
        for (double v : values) sum += v;
        return sum / values.length;
    }

    private static double[] sortedCopy(double[] values) {
        if (values.length == 0) throw new IllegalArgumentException("no values");
        double[] copy = values.clone();
        Arrays.sort(copy);
        return copy;
    }
}
