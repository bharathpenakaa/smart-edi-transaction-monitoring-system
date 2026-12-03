package com.edimonitor.monitor;

import java.time.Duration;

/**
 * Tunable thresholds.
 * @param errorRateThreshold   alert when a partner's reject ratio reaches this (0..1)
 * @param minPartnerSamples    minimum transactions from a partner before the error-rate rule applies
 * @param zThreshold           |z-score| of transaction size that counts as an anomaly
 * @param minBaseline          minimum transactions of a type before size anomaly detection starts
 * @param ackSla               how long an 837 may wait for a 999 acknowledgment
 */
public record MonitorConfig(double errorRateThreshold, int minPartnerSamples, double zThreshold,
                            int minBaseline, Duration ackSla) {
    public static MonitorConfig defaults() {
        return new MonitorConfig(0.5, 3, 3.0, 5, Duration.ofHours(2));
    }
}
