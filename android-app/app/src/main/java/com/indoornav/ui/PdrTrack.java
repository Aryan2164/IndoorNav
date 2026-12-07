package com.indoornav.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;
import java.util.NavigableMap;
import java.util.TreeMap;

final class PdrTrack {
    interface PointListener { void point(double x, double y); }
    interface TimedPointListener { void point(long timestamp, double x, double y); }

    private static final long MAX_HEADING_AGE_NS = 2_000_000_000L;
    private static final long MAX_STEP_SPACING_NS = 1_500_000_000L;
    private final NavigableMap<Long, Double> headings = new TreeMap<>();
    private final NavigableSet<Long> stepTimes = new TreeSet<>();
    private long previousCounter = -1;
    private long previousTime = Long.MIN_VALUE;
    private long latestCounterEvent = Long.MIN_VALUE;
    private long startTime;
    private long stopTime = Long.MAX_VALUE;
    private double stepLength;
    private boolean active;
    private double x, y;
    private long steps, unplaced, untimed;
    private long lastLiveStep;

    void start(long timestamp, double length) {
        reset();
        startTime = timestamp;
        stopTime = Long.MAX_VALUE;
        stepLength = length;
        active = true;
    }

    boolean startWithBaseline(long timestamp, double length) {
        if (!hasCounter()) return false;
        start(timestamp, length);
        return true;
    }

    void finishAt(long timestamp) { stopTime = timestamp; }
    void stop() { active = false; }

    void reset() {
        active = false;
        x = 0;
        y = 0;
        steps = 0;
        unplaced = 0;
        untimed = 0;
        lastLiveStep = Long.MIN_VALUE;
    }

    void heading(long timestamp, double degrees) {
        headings.put(timestamp, degrees);
        while (headings.size() > 1_024) headings.pollFirstEntry();
    }

    // Detector events can timestamp a batch, but only the cumulative counter determines its size.
    void stepDetected(long timestamp) {
        if (timestamp <= previousTime) return;
        stepTimes.add(timestamp);
        while (stepTimes.size() > 1_024) stepTimes.pollFirst();
    }

    boolean counter(long reading, long timestamp, PointListener path) {
        return counterTimed(reading, timestamp, (stepTime, x, y) -> path.point(x, y));
    }

    boolean counterTimed(long reading, long timestamp, TimedPointListener path) {
        if (reading < 0 || timestamp <= latestCounterEvent) return false;
        latestCounterEvent = timestamp;
        if (reading == previousCounter) return false;
        long delta = previousCounter < 0 ? 0 : reading - previousCounter;
        long from = Math.max(previousTime, startTime);
        List<Long> observedTimes = new ArrayList<>(stepTimes.headSet(timestamp, true));
        stepTimes.headSet(timestamp, true).clear();
        previousCounter = reading;
        previousTime = timestamp;
        if (!active || timestamp <= startTime || timestamp > stopTime || delta <= 0) return false;
        steps += delta;
        // Without a complete set of detector timestamps, avoid spreading steps over preceding idle time.
        long span = Math.min(timestamp - from, (long) (MAX_STEP_SPACING_NS * (double) delta));
        boolean useDetectorTimes = !observedTimes.isEmpty() && observedTimes.size() <= delta;
        long timedSteps = useDetectorTimes ? observedTimes.size() : delta;
        if (!useDetectorTimes && delta > 1 && (observedTimes.size() > delta
                || !stableHeading(timestamp - span, timestamp))) timedSteps = 0;
        untimed += delta - timedSteps;
        unplaced += delta - timedSteps;
        for (long n = 1; n <= timedSteps; n++) {
            long stepTime = useDetectorTimes ? observedTimes.get((int) n - 1)
                    : timestamp - (long) (span * ((double) (delta - n) / delta));
            if (stepTime <= startTime) {
                unplaced++;
                continue;
            }
            placeStep(stepTime, path, false);
        }
        return true;
    }

    boolean liveStep(long timestamp, TimedPointListener path) {
        if (!active || timestamp <= startTime || timestamp > stopTime || timestamp <= lastLiveStep) return false;
        lastLiveStep = timestamp;
        steps++;
        placeStep(timestamp, path, true);
        return true;
    }

    private void placeStep(long time, TimedPointListener path, boolean interpolate) {
        Map.Entry<Long, Double> before = headings.floorEntry(time);
        if (before == null || time - before.getKey() > MAX_HEADING_AGE_NS
                || !Double.isFinite(before.getValue())) {
            unplaced++;
            return;
        }
        double degrees = before.getValue();
        Map.Entry<Long, Double> after = interpolate ? headings.higherEntry(time) : null;
        if (after != null && after.getKey() - before.getKey() <= 500_000_000
                && Double.isFinite(after.getValue())) {
            double delta = CompassHeading.normalize(after.getValue() - degrees + 180) - 180;
            degrees += delta * (time - before.getKey()) / (after.getKey() - before.getKey());
        }
        double bearing = Math.toRadians(degrees);
        x += stepLength * Math.sin(bearing);
        y += stepLength * Math.cos(bearing);
        path.point(time, x, y);
    }

    private boolean stableHeading(long from, long to) {
        Map.Entry<Long, Double> first = headings.floorEntry(from);
        double reference = first == null ? Double.NaN : first.getValue();
        for (double heading : headings.subMap(from, true, to, true).values()) {
            if (!Double.isFinite(heading)) return false;
            if (!Double.isFinite(reference)) reference = heading;
            if (Math.abs(CompassHeading.normalize(heading - reference + 180) - 180) > 45) return false;
        }
        return Double.isFinite(reference);
    }

    long untimed() { return untimed; }

    boolean hasCounter() { return previousCounter >= 0; }
    double x() { return x; }
    double y() { return y; }
    long steps() { return steps; }
    long unplaced() { return unplaced; }
    double distance() { return steps * stepLength; }
}
