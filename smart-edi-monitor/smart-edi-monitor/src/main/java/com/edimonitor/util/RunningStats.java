package com.edimonitor.util;

/** Welford's online algorithm for mean / standard deviation. */
public class RunningStats {
    private long n;
    private double mean;
    private double m2;

    public void add(double x) {
        n++;
        double delta = x - mean;
        mean += delta / n;
        m2 += delta * (x - mean);
    }

    public long count() { return n; }
    public double mean() { return mean; }
    public double stdDev() { return n > 1 ? Math.sqrt(m2 / (n - 1)) : 0.0; }

    /** z-score with a floor on the deviation so a perfectly uniform history doesn't divide by ~0. */
    public double zScore(double x) {
        return (x - mean) / Math.max(stdDev(), 1.0);
    }
}
