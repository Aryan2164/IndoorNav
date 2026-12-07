package com.indoornav.ui;

/** Peak detector for acceleration magnitude in m/s². */
final class AccelStepDetector {
    private static final long MIN_STEP_NS = 320_000_000L;
    private long previous, warmSince, peakTime, lastStep;
    private double gravity, filtered, envelope, peak;
    private boolean rising;

    long sample(long time, double magnitude) {
        if (!Double.isFinite(magnitude) || magnitude < 0 || time <= previous) return -1;
        if (previous == 0 || time - previous > 500_000_000L) {
            previous = warmSince = time;
            gravity = magnitude;
            filtered = envelope = 0;
            rising = false;
            return -1;
        }
        double dt = (time - previous) / 1e9;
        previous = time;
        gravity += (1 - Math.exp(-dt / .65)) * (magnitude - gravity);
        filtered += (1 - Math.exp(-dt / .07)) * (magnitude - gravity - filtered);
        envelope += (1 - Math.exp(-dt / 2)) * (Math.abs(filtered) - envelope);
        double threshold = threshold();
        if (time - warmSince < 600_000_000L) return -1;
        if (!rising && filtered > threshold) {
            rising = true;
            peak = filtered;
            peakTime = time;
        }
        if (!rising) return -1;
        if (filtered > peak) {
            peak = filtered;
            peakTime = time;
        }
        if (filtered > threshold * .35) return -1;
        rising = false;
        if (time - peakTime > 400_000_000L || (lastStep != 0 && peakTime - lastStep < MIN_STEP_NS)) return -1;
        lastStep = peakTime;
        return peakTime;
    }

    double filtered() { return filtered; }
    double threshold() { return Math.max(.65, Math.min(2.4, 1.65 * envelope)); }
}
