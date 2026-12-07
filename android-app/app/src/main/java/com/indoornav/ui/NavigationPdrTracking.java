package com.indoornav.ui;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.Surface;

import com.indoornav.map.IndoorMapView;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.indoornav.model.NavigationNode;

import java.util.Locale;
import java.util.function.Consumer;

final class NavigationPdrTracking implements SensorEventListener {
    private final IndoorMapView map;
    private final SensorManager sensors;
    private final FloorPdrMatcher matcher;
    private final PdrTrack track = new PdrTrack();
    private final Consumer<String> status;
    private final PdrTrace trace;
    private final float[] matrix = new float[9], screen = new float[9], orientation = new float[3];
    private double heading = Double.NaN, alignment, rawX, rawY;
    private long headingAt;
    private double measuredHeading = Double.NaN;
    private double entranceBearing;
    private long matchedSteps;
    private boolean aligned;
    private long counterEvents;
    private long rejectedSteps;
    private double stepLength;
    private final AccelStepDetector detector = new AccelStepDetector();
    private final StepCounterSession validation = new StepCounterSession();
    private long accelSamples, previousAccelTime;
    private double sampleHz;
    private boolean hardwareCounterAvailable;

    NavigationPdrTracking(IndoorMapView map, FloorPdrMatcher matcher, PdrTrace trace, Consumer<String> status) {
        this.map = map;
        this.matcher = matcher;
        this.status = status;
        this.trace = trace;
        trace.useAccelerometer();
        sensors = map.getContext().getSystemService(SensorManager.class);
    }

    boolean listen() {
        if (sensors == null) return false;
        Sensor acceleration = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        Sensor heading = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (acceleration == null || heading == null) return false;
        if (sensors.registerListener(this, acceleration, 20_000)
                && sensors.registerListener(this, heading, SensorManager.SENSOR_DELAY_GAME)) {
            Sensor counter = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
            try {
                hardwareCounterAvailable = counter != null
                        && sensors.registerListener(this, counter, SensorManager.SENSOR_DELAY_NORMAL);
            } catch (SecurityException denied) {
                hardwareCounterAvailable = false;
            }
            return true;
        }
        stop();
        return false;
    }

    String align(NavigationNode start, FloorPdrMatcher.Segment edge) {
        long now = SystemClock.elapsedRealtimeNanos();
        if (!Double.isFinite(heading) || now - headingAt > 2_000_000_000L) {
            return "Waiting for a reliable magnetic heading. Keep the phone flat and face the chosen edge.";
        }
        if (Math.abs(CompassHeading.normalize(measuredHeading - heading + 180) - 180) > 20) {
            return "Hold the phone steady in the direction you will walk, then align again.";
        }
        stepLength = SensorDiagnosticsActivity.readStepLength(map.getContext());
        track.start(now, stepLength);
        validation.reset();
        entranceBearing = edge.bearing();
        alignment = FloorPdrMatcher.alignment(heading, edge);
        JsonObject item = record("align", now);
        item.addProperty("start_node", start.getId());
        item.addProperty("toward_node", edge.to.getId());
        item.addProperty("step_length_m", stepLength);
        item.addProperty("magnetic_deg", heading);
        item.addProperty("entrance_deg", entranceBearing);
        item.addProperty("alignment_deg", alignment);
        matcher.start(start);
        map.setUserPosition(matcher.x(), matcher.y(), 0);
        aligned = true;
        publish("Active · Start walking");
        return null;
    }

    void stop() {
        record("stop", SystemClock.elapsedRealtimeNanos());
        aligned = false;
        track.stop();
        if (sensors != null) sensors.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (event.values.length == 0) return;
        if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
            // Keep the physical phone top as the heading reference throughout the walk.
            measuredHeading = event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ? Double.NaN
                    : CompassHeading.fromRotationVector(event.values, Surface.ROTATION_0, matrix, screen, orientation);
            heading = Double.isFinite(measuredHeading) ? CompassHeading.smooth(heading, measuredHeading) : Double.NaN;
            headingAt = event.timestamp;
            track.heading(event.timestamp, heading);
            JsonObject reading = record("heading", event.timestamp);
            reading.addProperty("accuracy", event.accuracy);
            JsonArray vector = new JsonArray();
            for (float value : event.values) vector.add(value);
            reading.add("rotation_vector", vector);
            PdrTrace.number(reading, "magnetic_raw_deg", measuredHeading);
            PdrTrace.number(reading, "magnetic_smoothed_deg", heading);
            PdrTrace.number(reading, "map_deg", aligned && Double.isFinite(heading)
                    ? FloorPdrMatcher.mapBearing(heading, alignment) : Double.NaN);
        } else if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER && event.values.length >= 3) {
            long time = event.timestamp;
            double magnitude = Math.hypot(Math.hypot(event.values[0], event.values[1]), event.values[2]);
            long peak = detector.sample(time, magnitude);
            accelSamples++;
            if (previousAccelTime > 0 && time > previousAccelTime) {
                double rate = 1e9 / (time - previousAccelTime);
                sampleHz = sampleHz == 0 ? rate : .95 * sampleHz + .05 * rate;
            }
            previousAccelTime = time;
            JsonObject sample = record("accelerometer", time);
            sample.addProperty("magnitude", magnitude);
            sample.addProperty("filtered", detector.filtered());
            sample.addProperty("threshold", detector.threshold());
            sample.addProperty("peak_ns", peak);
            if (aligned && peak >= 0) {
                track.liveStep(peak, this::matchStep);
                publish("Active · Accelerometer step");
            } else if (accelSamples % 50 == 0) {
                publish(aligned ? "Active · Listening for steps" : "Ready · Align to start");
            }
        } else if (event.sensor.getType() == Sensor.TYPE_STEP_COUNTER) {
            counterEvents++;
            long count = (long) event.values[0];
            validation.accept(count, event.timestamp);
            JsonObject sample = record("counter_validation", event.timestamp);
            sample.addProperty("reading", count);
            sample.addProperty("session_steps", validation.steps());
            publish(aligned ? "Active · Hardware counter updated" : "Ready · Align to start");
        }
    }

    private void matchStep(long stepTime, double x, double y) {
        // Always consume the raw increment, even when validation rejects this step.
        double east = x - rawX, north = y - rawY;
        rawX = x;
        rawY = y;
        boolean accepted = matcher.move(east, north, alignment);
        JsonObject step = record("step", stepTime);
        step.addProperty("east_m", east);
        step.addProperty("north_m", north);
        step.addProperty("raw_x", x);
        step.addProperty("raw_y", y);
        PdrTrace.number(step, "proposed_x", matcher.proposedX());
        PdrTrace.number(step, "proposed_y", matcher.proposedY());
        step.addProperty("matched_x", matcher.x());
        step.addProperty("matched_y", matcher.y());
        step.addProperty("accepted", accepted);
        if (!accepted) step.addProperty("reason", matcher.rejection());
        if (accepted) {
            matchedSteps++;
            map.setUserPosition(matcher.x(), matcher.y(), 0);
        } else {
            rejectedSteps++;
        }
    }

    void publish(String state) {
        String matched = aligned ? String.format(Locale.US, "(%.2f, %.2f) m", matcher.x(), matcher.y()) : "—";
        status.accept(String.format(Locale.US,
                "PDR %s\nAccelerometer: %.0f Hz · %d steps · Hardware: %s (%d events)\nRaw: (%.2f, %.2f) m · Matched: %s\nNo heading: %d · Rejected: %d",
                state, sampleHz, track.steps(), hardwareCounterAvailable ? Long.toString(validation.steps()) : "Unavailable",
                counterEvents, track.x(), track.y(), matched, track.unplaced(), rejectedSteps)
                + (aligned && Double.isFinite(heading) ? String.format(Locale.US,
                        "\nMagnetic %.0f° · Map %.0f° · Entrance %.0f° · %.2f m/step", heading,
                        FloorPdrMatcher.mapBearing(heading, alignment), entranceBearing, stepLength) : ""));
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {
        if (sensor.getType() == Sensor.TYPE_ROTATION_VECTOR && accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
            heading = Double.NaN;
            long timestamp = SystemClock.elapsedRealtimeNanos();
            track.heading(timestamp, heading);
            record("heading", timestamp).add("magnetic_smoothed_deg", com.google.gson.JsonNull.INSTANCE);
        }
    }

    private JsonObject record(String type, long timestamp) {
        return trace.event(type, timestamp, SystemClock.elapsedRealtimeNanos());
    }
}
