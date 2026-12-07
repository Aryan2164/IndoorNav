package com.indoornav.ui;

final class StepCounterSession {
    enum Update { IGNORED, ACCEPTED, RESET }

    private long latest = -1;
    private long timestamp = Long.MIN_VALUE;
    private long steps;

    Update accept(long reading, long timestampNanos) {
        if (reading < 0 || timestampNanos <= timestamp) return Update.IGNORED;
        timestamp = timestampNanos;
        boolean reset = latest >= 0 && reading < latest;
        if (latest >= 0 && !reset) steps += reading - latest;
        latest = reading;
        return reset ? Update.RESET : Update.ACCEPTED;
    }

    boolean hasBaseline() { return latest >= 0; }
    long steps() { return steps; }
    void reset() { steps = 0; }

    static double calibratedLength(double distance, long steps) {
        if (!Double.isFinite(distance) || distance <= 0 || steps <= 0) return Double.NaN;
        return distance / steps;
    }
}
