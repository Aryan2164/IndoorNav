package com.indoornav.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.widget.EditText;
import android.os.SystemClock;
import android.view.View;
import android.view.Display;
import android.view.Gravity;
import android.view.Surface;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.indoornav.IndoorNavApp;
import com.indoornav.data.local.OfflineFloorStore;
import com.indoornav.map.IndoorMapView;
import com.indoornav.model.Floor;
import com.indoornav.model.NavigationNode;
import com.indoornav.model.Room;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.io.IOException;

import com.indoornav.R;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class SensorDiagnosticsActivity extends AppCompatActivity implements SensorEventListener {
    private static final int[] TYPES = {Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_STEP_DETECTOR,
            Sensor.TYPE_STEP_COUNTER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_MAGNETIC_FIELD,
            Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GAME_ROTATION_VECTOR};
    private static final String[] LABELS = {"Accelerometer", "Step Detector", "Step Counter",
            "Gyroscope", "Magnetometer", "Rotation Vector", "Game Rotation Vector"};

    private final Map<Integer, Sensor> sensors = new LinkedHashMap<>();
    private final Map<Integer, TextView> readings = new LinkedHashMap<>();
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (this.active) registerSensors();
            });
    private SensorManager manager;
    private Button grantPermission;
    private boolean active;
    private long detectedSteps;
    private long lastStepTimestamp = Long.MIN_VALUE;
    private static final String STEP_LENGTH_KEY = "pdr_step_length_m";
    private final StepCounterSession session = new StepCounterSession();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable finishAfterSensorDelay = this::saveCalibration;
    private TextView sessionReading, calibrationStatus;
    private EditText distanceInput;
    private Button startCalibration, finishCalibration;
    private double stepLength;
    private double calibrationDistance;
    private long calibrationStartSteps;
    private long calibrationStartedAt;
    private long calibrationFinishedAt;
    private long calibrationEndSteps;
    private boolean calibrating;
    private boolean finishing;
    private boolean detectorListening;
    private boolean counterListening;
    private TextView compassArrow, headingReading;
    private final float[] rotationMatrix = new float[9];
    private final float[] screenMatrix = new float[9];
    private final float[] orientation = new float[3];
    private double smoothedHeading = Double.NaN;
    private int screenRotation = -1;
    private final PdrTrack track = new PdrTrack();
    private PdrTrajectoryView trajectory;
    private TextView trackingReading, trackingStatus;
    private Button trackingStart, trackingStop, floorModeButton, chooseFloorStart;
    private IndoorMapView pdrFloorMap;
    private OfflineFloorStore.Data floorData;
    private FloorPdrMatcher floorMatcher;
    private NavigationNode floorStart;
    private double floorAlignment = Double.NaN;
    private boolean floorMode, loadingFloor;
    private double rawX, rawY;
    private long unmatchedSteps;
    private boolean tracking, trackingFinishing;
    private final Runnable finishTrackingAfterDelay = () -> finishTracking("Tracking stopped.");

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        manager = getSystemService(SensorManager.class);
        stepLength = readStepLength(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getColor(R.color.background));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(12), dp(16), dp(16));
        scroll.addView(content);

        TextView title = text("Sensor Diagnostics", 22, R.color.text_primary);
        content.addView(title);
        grantPermission = new Button(this);
        grantPermission.setText("Allow step sensor access");
        grantPermission.setVisibility(View.GONE);
        grantPermission.setOnClickListener(v -> permission.launch(Manifest.permission.ACTIVITY_RECOGNITION));
        content.addView(grantPermission);

        for (int i = 0; i < TYPES.length; i++) {
            int type = TYPES[i];
            Sensor sensor = manager == null ? null : manager.getDefaultSensor(type);
            sensors.put(type, sensor);
            TextView heading = text(LABELS[i], 15, R.color.text_primary);
            heading.setPadding(0, dp(10), 0, 0);
            content.addView(heading);
            TextView reading = text(sensor == null ? "Unavailable on this device" : "Available", 13,
                    R.color.text_secondary);
            readings.put(type, reading);
            content.addView(reading);
        }
        Button reset = new Button(this);
        reset.setText("Reset Steps");
        reset.setOnClickListener(v -> resetSteps());
        content.addView(reset);

        addCompass(content);
        addCalibrationControls(content);
        addTrackingControls(content);

        Button close = new Button(this);
        close.setText("Close");
        close.setOnClickListener(v -> finish());
        content.addView(close);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        registerSensors();
    }

    @Override protected void onPause() {
        active = false;
        if (tracking) finishTracking("Tracking stopped when diagnostics paused.");
        if (calibrating) endCalibration("Calibration cancelled when diagnostics paused.");
        if (manager != null) manager.unregisterListener(this);
        super.onPause();
    }

    private void registerSensors() {
        // Permission results and onResume can both refresh the same registrations.
        if (manager != null) manager.unregisterListener(this);
        detectorListening = false;
        counterListening = false;
        showHeadingUnavailable(sensors.get(Sensor.TYPE_ROTATION_VECTOR) == null
                ? "Rotation Vector unavailable" : "Waiting for magnetic heading");
        boolean canReadSteps = Build.VERSION.SDK_INT < 29
                || checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
        boolean needsPermission = false;
        for (Map.Entry<Integer, Sensor> entry : sensors.entrySet()) {
            Sensor sensor = entry.getValue();
            if (sensor == null) continue;
            int type = entry.getKey();
            TextView reading = readings.get(type);
            if (isStepSensor(type) && !canReadSteps) {
                needsPermission = true;
                reading.setText("Available · Activity recognition permission required");
                continue;
            }
            try {
                boolean listening = manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL);
                if (type == Sensor.TYPE_STEP_DETECTOR) detectorListening = listening;
                if (type == Sensor.TYPE_STEP_COUNTER) counterListening = listening;
                if (type == Sensor.TYPE_ROTATION_VECTOR && !listening) {
                    showHeadingUnavailable("Could not start magnetic heading");
                }
                reading.setText(listening ? "Available · Waiting for readings"
                        : "Available · Could not start readings");
            } catch (SecurityException denied) {
                if (type == Sensor.TYPE_ROTATION_VECTOR) showHeadingUnavailable("Android denied heading readings");
                reading.setText("Available · Android denied access");
            }
        }
        grantPermission.setVisibility(needsPermission ? View.VISIBLE : View.GONE);
        if (counterListening && session.hasBaseline()) displaySession();
        updateCalibrationButtons();
        updateTrackingDisplay();
    }

    static float readStepLength(android.content.Context context) {
        String name = SensorDiagnosticsActivity.class.getName().substring(context.getPackageName().length() + 1);
        float value = context.getSharedPreferences(name, MODE_PRIVATE).getFloat(STEP_LENGTH_KEY, 0.7f);
        return Float.isFinite(value) && value > 0 ? value : 0.7f;
    }

    static boolean isStepSensor(int type) {
        return type == Sensor.TYPE_STEP_DETECTOR || type == Sensor.TYPE_STEP_COUNTER;
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (!active || event.values.length == 0) return;
        int type = event.sensor.getType();
        TextView reading = readings.get(type);
        if (reading == null) return;
        if (type == Sensor.TYPE_ROTATION_VECTOR) updateHeading(event);
        if (type == Sensor.TYPE_STEP_DETECTOR) {
            if (event.values[0] <= 0 || event.timestamp <= lastStepTimestamp) return;
            lastStepTimestamp = event.timestamp;
            detectedSteps++;
        } else if (type == Sensor.TYPE_STEP_COUNTER) {
            long readingCount = (long) event.values[0];
            track.counter(readingCount, event.timestamp, this::showTrackingPoint);
            updateTrackingDisplay();
            StepCounterSession.Update update = session.accept(readingCount, event.timestamp);
            if (update == StepCounterSession.Update.IGNORED) return;
            if (update == StepCounterSession.Update.RESET && calibrating) {
                endCalibration("Step Counter reset. Start calibration again.");
            } else if (calibrating && event.timestamp <= calibrationStartedAt) {
                calibrationStartSteps = session.steps();
            }
            if (finishing && event.timestamp <= calibrationFinishedAt) calibrationEndSteps = session.steps();
            displaySession();
            updateCalibrationButtons();
            return;
        }
        reading.setText("Available · " + formatReading(type, event.values, detectedSteps));
    }

    private void resetSteps() {
        detectedSteps = 0;
        lastStepTimestamp = Math.max(lastStepTimestamp, SystemClock.elapsedRealtimeNanos());
        if (calibrating) endCalibration("Calibration cancelled by Reset Steps.");
        session.reset();
        if (detectorListening) {
            readings.get(Sensor.TYPE_STEP_DETECTOR).setText("Available · 0 steps detected in diagnostics");
        }
        if (counterListening) displaySession();
    }

    private void addCalibrationControls(LinearLayout content) {
        TextView heading = text("Step Length Calibration", 18, R.color.text_primary);
        heading.setPadding(0, dp(12), 0, 0);
        content.addView(heading);
        sessionReading = text("", 13, R.color.text_primary);
        content.addView(sessionReading);
        distanceInput = new EditText(this);
        distanceInput.setHint("Known distance in metres");
        distanceInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        content.addView(distanceInput);

        startCalibration = new Button(this);
        startCalibration.setText("Start Calibration");
        startCalibration.setOnClickListener(v -> beginCalibration());
        content.addView(startCalibration);
        finishCalibration = new Button(this);
        finishCalibration.setText("Finish Calibration");
        finishCalibration.setOnClickListener(v -> finishCalibration());
        content.addView(finishCalibration);
        calibrationStatus = text("", 13, R.color.text_secondary);
        content.addView(calibrationStatus);
        Button resetLength = new Button(this);
        resetLength.setText("Reset step length to 0.70 m");
        resetLength.setOnClickListener(v -> {
            if (calibrating || tracking) {
                calibrationStatus.setText("Finish calibration or stop tracking before resetting step length.");
                return;
            }
            getPreferences(MODE_PRIVATE).edit().remove(STEP_LENGTH_KEY).apply();
            stepLength = 0.7f;
            if (counterListening && session.hasBaseline()) displaySession();
            updateCalibrationButtons();
            calibrationStatus.setText("Default step length restored.");
        });
        content.addView(resetLength);
        updateCalibrationButtons();
    }

    private void beginCalibration() {
        if (!counterListening || !session.hasBaseline() || calibrating) return;
        try {
            calibrationDistance = Double.parseDouble(distanceInput.getText().toString().trim().replace(',', '.'));
        } catch (NumberFormatException invalid) {
            calibrationDistance = Double.NaN;
        }
        if (!Double.isFinite(calibrationDistance) || calibrationDistance <= 0) {
            distanceInput.setError("Enter a distance greater than zero.");
            return;
        }
        calibrationStartSteps = session.steps();
        calibrationStartedAt = SystemClock.elapsedRealtimeNanos();
        calibrating = true;
        calibrationStatus.setText("Walk the known distance, then tap Finish Calibration.");
        updateCalibrationButtons();
    }

    private void finishCalibration() {
        if (!calibrating || finishing) return;
        finishing = true;
        calibrationFinishedAt = SystemClock.elapsedRealtimeNanos();
        calibrationEndSteps = session.steps();
        calibrationStatus.setText("Stand still while the Step Counter reports the final steps.");
        updateCalibrationButtons();
        handler.postDelayed(finishAfterSensorDelay, 12_000);
    }

    private void saveCalibration() {
        if (!active || !calibrating || !finishing) return;
        double length = StepCounterSession.calibratedLength(calibrationDistance,
                calibrationEndSteps - calibrationStartSteps);
        if (!Double.isFinite(length) || (float) length <= 0 || !Float.isFinite((float) length)) {
            endCalibration("No usable steps or distance. Try calibration again.");
            return;
        }
        stepLength = (float) length;
        getPreferences(MODE_PRIVATE).edit().putFloat(STEP_LENGTH_KEY, (float) stepLength).apply();
        displaySession();
        endCalibration("Step length saved.");
    }

    private void endCalibration(String message) {
        handler.removeCallbacks(finishAfterSensorDelay);
        calibrating = false;
        finishing = false;
        calibrationStatus.setText(message);
        updateCalibrationButtons();
    }

    private void updateCalibrationButtons() {
        boolean ready = counterListening && session.hasBaseline();
        startCalibration.setEnabled(ready && !calibrating);
        finishCalibration.setEnabled(ready && calibrating && !finishing);
        distanceInput.setEnabled(!calibrating);
        if (!ready) {
            String status = sensors.get(Sensor.TYPE_STEP_COUNTER) == null ? "Step Counter unavailable"
                    : counterListening ? "Waiting for the first Step Counter reading"
                    : "Step Counter readings unavailable";
            sessionReading.setText(String.format(Locale.US, "%s · %.2f m/step", status, stepLength));
        }
    }

    private void displaySession() {
        long steps = session.steps();
        readings.get(Sensor.TYPE_STEP_COUNTER).setText("Available · " + steps + " session steps");
        sessionReading.setText(String.format(Locale.US, "%d session steps · %.2f m estimated · %.2f m/step",
                steps, steps * stepLength, stepLength));
    }

    static String formatReading(int type, float[] values, long detectedSteps) {
        if (type == Sensor.TYPE_STEP_DETECTOR) return detectedSteps + " steps detected in diagnostics";
        if (type == Sensor.TYPE_STEP_COUNTER) return (long) values[0] + " steps reported since reboot";
        String unit = switch (type) {
            case Sensor.TYPE_ACCELEROMETER -> " m/s²";
            case Sensor.TYPE_GYROSCOPE -> " rad/s";
            case Sensor.TYPE_MAGNETIC_FIELD -> " µT";
            default -> "";
        };
        StringBuilder result = new StringBuilder();
        String[] axes = {"x", "y", "z", "w"};
        for (int i = 0; i < Math.min(values.length, axes.length); i++) {
            if (i > 0) result.append("  ");
            result.append(String.format(Locale.US, "%s %.2f", axes[i], values[i]));
        }
        return result.append(unit).toString();
    }

    private void addTrackingControls(LinearLayout content) {
        TextView heading = text("PDR Tracking", 18, R.color.text_primary);
        heading.setPadding(0, dp(12), 0, 0);
        content.addView(heading);
        trackingReading = text("", 13, R.color.text_primary);
        content.addView(trackingReading);
        trackingStatus = text("", 13, R.color.text_secondary);
        content.addView(trackingStatus);
        trajectory = new PdrTrajectoryView(this);
        trajectory.setBackgroundColor(getColor(R.color.surface));
        content.addView(trajectory, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(180)));
        pdrFloorMap = new IndoorMapView(this);
        pdrFloorMap.setBackgroundColor(getColor(R.color.surface));
        pdrFloorMap.setVisibility(View.GONE);
        pdrFloorMap.setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            view.getParent().requestDisallowInterceptTouchEvent(
                    action != android.view.MotionEvent.ACTION_UP && action != android.view.MotionEvent.ACTION_CANCEL);
            return false;
        });
        content.addView(pdrFloorMap, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260)));
        floorModeButton = new Button(this);
        floorModeButton.setText("Use downloaded floor map");
        floorModeButton.setOnClickListener(v -> toggleFloorMap());
        content.addView(floorModeButton);
        chooseFloorStart = new Button(this);
        chooseFloorStart.setText("Choose start and align heading");
        chooseFloorStart.setVisibility(View.GONE);
        chooseFloorStart.setOnClickListener(v -> chooseFloorStart());
        content.addView(chooseFloorStart);

        trackingStart = new Button(this);
        trackingStart.setText("Start Tracking");
        trackingStart.setOnClickListener(v -> startTracking());
        content.addView(trackingStart);
        trackingStop = new Button(this);
        trackingStop.setText("Stop Tracking");
        trackingStop.setOnClickListener(v -> {
            if (!tracking || trackingFinishing) return;
            trackingFinishing = true;
            track.finishAt(SystemClock.elapsedRealtimeNanos());
            trackingStatus.setText("Stand still while the Step Counter reports final steps.");
            updateTrackingDisplay();
            handler.postDelayed(finishTrackingAfterDelay, 12_000);
        });
        content.addView(trackingStop);
        Button reset = new Button(this);
        reset.setText("Reset Tracking");
        reset.setOnClickListener(v -> {
            finishTracking("");
            track.reset();
            trajectory.reset();
            if (floorMode && floorStart != null) placeAtFloorStart();
            unmatchedSteps = 0;
            updateTrackingDisplay();
        });
        content.addView(reset);
        updateTrackingDisplay();
    }

    private void startTracking() {
        if (tracking || !counterListening || !track.hasCounter() || !Double.isFinite(smoothedHeading)) return;
        if (floorMode && !Double.isFinite(floorAlignment)) return;
        track.start(SystemClock.elapsedRealtimeNanos(), stepLength);
        rawX = 0;
        rawY = 0;
        unmatchedSteps = 0;
        if (floorMode) placeAtFloorStart();
        trajectory.reset();
        tracking = true;
        trackingStatus.setText(floorMode ? "Tracking on the saved floor graph."
                : "Tracking from the origin. East is +X; north is +Y.");
        updateTrackingDisplay();
    }

    private void finishTracking(String message) {
        handler.removeCallbacks(finishTrackingAfterDelay);
        tracking = false;
        trackingFinishing = false;
        track.stop();
        trackingStatus.setText(message);
        updateTrackingDisplay();
    }

    private void updateTrackingDisplay() {
        if (trackingStart == null) return;
        boolean ready = counterListening && track.hasCounter() && Double.isFinite(smoothedHeading);
        trackingStart.setEnabled(!tracking && !loadingFloor && ready && (!floorMode || Double.isFinite(floorAlignment)));
        floorModeButton.setEnabled(!tracking && !loadingFloor);
        chooseFloorStart.setEnabled(!tracking);
        trackingStop.setEnabled(tracking && !trackingFinishing);
        String heading = Double.isFinite(smoothedHeading)
                ? String.format(Locale.US, "%d°", Math.round(smoothedHeading) % 360) : "Unavailable";
        String details = String.format(Locale.US, "X %.2f m · Y %.2f m\n%d steps · %.2f m travelled · Heading %s",
                floorMode && floorStart != null ? floorMatcher.x() : track.x(),
                floorMode && floorStart != null ? floorMatcher.y() : track.y(), track.steps(), track.distance(), heading);
        if (floorMode && unmatchedSteps > 0) details += "\n" + unmatchedSteps + " steps had no matching walkable edge.";
        if (track.unplaced() > 0) details += "\n" + track.unplaced() + " steps had no usable heading.";
        if (!tracking && !ready) details += "\nWaiting for Step Counter and magnetic heading.";
        trackingReading.setText(details);
    }

    private void toggleFloorMap() {
        if (tracking || loadingFloor) return;
        if (floorMode) {
            floorMode = false;
            track.reset();
            trajectory.reset();
            showFloorMode();
            trackingStatus.setText("");
            return;
        }
        IndoorNavApp app = IndoorNavApp.getInstance();
        Floor selected = app.getSelectedFloor();
        if (selected == null) {
            trackingStatus.setText("Select a floor on Home first.");
            return;
        }
        String server = app.getServerBaseUrl();
        boolean demo = app.isDemoMode();
        loadingFloor = true;
        updateTrackingDisplay();
        trackingStatus.setText("Loading saved floor data…");
        new Thread(() -> {
            try {
                OfflineFloorStore.Data data = new OfflineFloorStore(getFilesDir(), server)
                        .load(selected.getBuildingId(), selected.getId(), demo);
                if (data == null || !data.hasWalkableGraph()) {
                    floorLoadFailed("Download floor data with walkable nodes and edges first.");
                    return;
                }
                Bitmap image = null;
                if (data.mapImageBase64 != null) {
                    byte[] bytes = Base64.getDecoder().decode(data.mapImageBase64);
                    image = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (image == null) throw new IOException("Invalid saved map image");
                }
                Bitmap savedImage = image;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    loadingFloor = false;
                    if (selected != app.getSelectedFloor() || !server.equals(app.getServerBaseUrl())
                            || demo != app.isDemoMode() || tracking) {
                        trackingStatus.setText("Floor selection changed. Load the saved floor again.");
                        updateTrackingDisplay();
                        return;
                    }
                    floorData = data;
                    floorMatcher = new FloorPdrMatcher(data.graph.nodes, data.graph.edges);
                    floorStart = null;
                    floorAlignment = Double.NaN;
                    unmatchedSteps = 0;
                    track.reset();
                    trajectory.reset();
                    pdrFloorMap.clearUserPosition();
                    pdrFloorMap.clearRoute();
                    pdrFloorMap.setMapDimensions(data.floor.getWidthMeters(), data.floor.getHeightMeters());
                    pdrFloorMap.setFloorBackground(savedImage, false);
                    pdrFloorMap.setRooms(data.rooms);
                    pdrFloorMap.setNavigationGraph(data.graph.nodes, data.graph.edges);
                    pdrFloorMap.setShowNavigationGraph(true);
                    floorMode = true;
                    showFloorMode();
                    trackingStatus.setText("Choose a starting room or node and align to an outgoing edge.");
                });
            } catch (IOException | RuntimeException error) {
                floorLoadFailed("Saved floor data could not be read.");
            }
        }, "pdr-floor-load").start();
    }

    private void floorLoadFailed(String message) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            loadingFloor = false;
            updateTrackingDisplay();
            trackingStatus.setText(message);
        });
    }

    private void showFloorMode() {
        pdrFloorMap.setVisibility(floorMode ? View.VISIBLE : View.GONE);
        trajectory.setVisibility(floorMode ? View.GONE : View.VISIBLE);
        chooseFloorStart.setVisibility(floorMode ? View.VISIBLE : View.GONE);
        floorModeButton.setText(floorMode ? "Use local trajectory" : "Use downloaded floor map");
        updateTrackingDisplay();
    }

    private void chooseFloorStart() {
        List<NavigationNode> nodes = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Room room : floorData.rooms) {
            for (NavigationNode node : floorData.graph.nodes) {
                if (room.getId().equals(node.getAssociatedRoomId()) && !floorMatcher.outgoing(node).isEmpty()) {
                    nodes.add(node);
                    labels.add("Room: " + room.getRoomName());
                    break;
                }
            }
        }
        for (NavigationNode node : floorData.graph.nodes) {
            if (floorMatcher.outgoing(node).isEmpty()) continue;
            nodes.add(node);
            labels.add("Node: " + nodeName(node));
        }
        if (nodes.isEmpty()) {
            trackingStatus.setText("No usable outgoing edges on this floor.");
            return;
        }
        new AlertDialog.Builder(this).setTitle("Select starting room or node")
                .setItems(labels.toArray(new String[0]), (dialog, index) -> chooseAlignment(nodes.get(index)))
                .setNegativeButton("Cancel", null).show();
    }

    private void chooseAlignment(NavigationNode start) {
        List<FloorPdrMatcher.Segment> exits = floorMatcher.outgoing(start);
        String[] labels = exits.stream().map(edge -> "Toward " + nodeName(edge.to)).toArray(String[]::new);
        new AlertDialog.Builder(this).setTitle("Choose the edge you will face")
                .setItems(labels, (dialog, index) -> new AlertDialog.Builder(this)
                        .setMessage("Stand at " + nodeName(start) + " and point the top of your phone toward "
                                + nodeName(exits.get(index).to) + ". Keep the phone flat, then align.")
                        .setPositiveButton("Align heading", (confirmation, ignored) -> {
                            if (!Double.isFinite(smoothedHeading)) {
                                trackingStatus.setText("Magnetic heading is unavailable. Try aligning again.");
                                return;
                            }
                            floorStart = start;
                            floorAlignment = FloorPdrMatcher.alignment(smoothedHeading, exits.get(index));
                            placeAtFloorStart();
                            track.reset();
                            unmatchedSteps = 0;
                            trackingStatus.setText("Aligned at " + nodeName(start) + ". Ready to track.");
                            updateTrackingDisplay();
                        }).setNegativeButton("Cancel", null).show())
                .setNegativeButton("Cancel", null).show();
    }

    private String nodeName(NavigationNode node) {
        return node.getLabel() == null || node.getLabel().isEmpty() ? node.getNodeCode() : node.getLabel();
    }

    private void placeAtFloorStart() {
        floorMatcher.start(floorStart);
        pdrFloorMap.setStartPosition(floorMatcher.x(), floorMatcher.y());
        pdrFloorMap.setUserPosition(floorMatcher.x(), floorMatcher.y(), 0);
    }

    private void showTrackingPoint(double x, double y) {
        if (floorMode) {
            if (!floorMatcher.move(x - rawX, y - rawY, floorAlignment)) unmatchedSteps++;
            pdrFloorMap.setUserPosition(floorMatcher.x(), floorMatcher.y(), 0);
        } else {
            trajectory.addPoint(x, y);
        }
        rawX = x;
        rawY = y;
    }

    private void addCompass(LinearLayout content) {
        TextView heading = text("Magnetic Heading", 18, R.color.text_primary);
        heading.setPadding(0, dp(12), 0, 0);
        content.addView(heading);
        headingReading = text("", 14, R.color.text_secondary);
        content.addView(headingReading);
        compassArrow = text("↑", 40, R.color.primary);
        compassArrow.setGravity(Gravity.CENTER);
        compassArrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        content.addView(compassArrow, new LinearLayout.LayoutParams(dp(64), dp(56)));
    }

    private void updateHeading(SensorEvent event) {
        if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
            showHeadingUnavailable("Magnetic heading unreliable. Move away from metal or magnets.");
            return;
        }
        Display display = compassArrow.getDisplay();
        int rotation = display == null ? Surface.ROTATION_0 : display.getRotation();
        double heading = CompassHeading.fromRotationVector(event.values, rotation, rotationMatrix, screenMatrix, orientation);
        if (!Double.isFinite(heading)) {
            showHeadingUnavailable("Tilt the phone flatter for a magnetic heading.");
            return;
        }
        if (rotation != screenRotation) smoothedHeading = Double.NaN;
        screenRotation = rotation;
        smoothedHeading = CompassHeading.smooth(smoothedHeading, heading);
        double displayed = Math.round(smoothedHeading * 10) % 3600 / 10.0;
        headingReading.setText(String.format(Locale.US, "%.1f° %s · Magnetic%s", displayed,
                CompassHeading.cardinal(displayed),
                event.accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ? " · Low accuracy" : ""));
        compassArrow.setVisibility(View.VISIBLE);
        compassArrow.setRotation((float) -smoothedHeading);
        track.heading(event.timestamp, smoothedHeading);
        updateTrackingDisplay();
    }

    private void showHeadingUnavailable(String message) {
        smoothedHeading = Double.NaN;
        headingReading.setText(message);
        compassArrow.setVisibility(View.INVISIBLE);
        track.heading(SystemClock.elapsedRealtimeNanos(), Double.NaN);
        updateTrackingDisplay();
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {
        if (active && sensor.getType() == Sensor.TYPE_ROTATION_VECTOR
                && accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
            showHeadingUnavailable("Magnetic heading unreliable. Move away from metal or magnets.");
        }
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(color));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
