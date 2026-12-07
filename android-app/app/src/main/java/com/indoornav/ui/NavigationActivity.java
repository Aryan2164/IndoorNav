package com.indoornav.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.activity.result.ActivityResultLauncher;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;

import com.indoornav.IndoorNavApp;
import com.indoornav.R;
import com.indoornav.data.remote.ApiClient;
import com.indoornav.data.local.OfflineModelStore;
import com.indoornav.model.OfflineKnnPredictor;
import com.indoornav.map.IndoorMapView;
import com.indoornav.model.Floor;
import com.indoornav.model.NavigationNode;
import com.indoornav.model.PositionPrediction;
import com.indoornav.model.Room;
import com.indoornav.model.WifiScanSample;
import com.indoornav.util.Constants;
import com.indoornav.viewmodel.MapViewModel;
import com.indoornav.viewmodel.NavigationViewModel;
import com.indoornav.wifi.WifiScannerManager;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class NavigationActivity extends AppCompatActivity {
    // Presentation builds keep experimental floor PDR in Sensor Diagnostics.
    private static final boolean SHOW_EXPERIMENTAL_NAVIGATION_PDR = false;
    private final IndoorNavApp app = IndoorNavApp.getInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private NavigationViewModel navigation;
    private MapViewModel mapData;
    private WifiScannerManager scanner;
    private IndoorMapView map;
    private Floor floor;
    private Room destination;
    private boolean demo;
    private boolean active;
    private boolean offline;
    private boolean useLivePosition;
    private boolean startChosen;
    private long sourceRoomId = -1;
    private AlertDialog startDialog;
    private long scanRevision;
    private final ExecutorService offlineWorker = Executors.newSingleThreadExecutor();
    private Call<PositionPrediction> prediction;

    private static final long TRACKING_INTERVAL_MS = 3_000;
    private boolean tracking;
    private NavigationPdrTracking pdrTracking;
    private PdrTrace pdrTrace;
    private String traceToExport;
    private final ActivityResultLauncher<String> traceExport = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                String json = this.traceToExport;
                this.traceToExport = null;
                if (uri == null || json == null) return;
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) throw new IOException("Destination unavailable");
                    out.write(json.getBytes(StandardCharsets.UTF_8));
                    showMessage("PDR trace exported.");
                } catch (IOException | SecurityException error) {
                    showMessage("Could not export the PDR trace.");
                }
            });
    private AlertDialog pdrDialog;
    private final ActivityResultLauncher<String> stepPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                startPdrTracking(false);
            });
    private boolean predictionPending;
    private long previousScanAt = -1;
    private long previousFreshScanAt = -1;
    private String lastTrackingUpdate = "—";

    private final Runnable trackingScan = new Runnable() {
        @Override public void run() {
            if (!tracking || !active || floor != app.getSelectedFloor()) return;
            if (!scanner.isScanning() && !predictionPending) {
                long now = SystemClock.elapsedRealtime();
                if (previousScanAt >= 0) Log.d("IndoorLiveTracking", "scan request interval ms=" + (now - previousScanAt));
                previousScanAt = now;
                scanner.startScan();
            }
            handler.postDelayed(this, TRACKING_INTERVAL_MS);
        }
    };

    private final Runnable expire = () -> pause(offline
            ? "Position expired. Tap Update Location to scan again." : "Position expired. Tap Update Location to scan again.");

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_navigation);
        floor = app.getSelectedFloor();
        demo = app.isDemoMode();
        offline = app.isOfflinePositioning();
        if (state != null) {
            useLivePosition = state.getBoolean("live_start");
            sourceRoomId = state.getLong("start_room", -1);
            startChosen = useLivePosition || sourceRoomId > 0;
        }
        map = findViewById(R.id.navMapView);
        navigation = new ViewModelProvider(this).get(NavigationViewModel.class);
        mapData = new ViewModelProvider(this).get(MapViewModel.class);
        scanner = new WifiScannerManager(this);
        long roomId = getIntent().getLongExtra(Constants.EXTRA_DESTINATION_ROOM_ID, -1);
        String roomName = getIntent().getStringExtra(Constants.EXTRA_DESTINATION_NAME);
        label(R.id.tvTargetDestination, (demo ? "[DEMO] " : "") + (roomName == null ? "No destination" : roomName));
        findViewById(R.id.btnStopNavigation).setOnClickListener(v -> finish());
        View refresh = findViewById(R.id.btnOfflineNavigationScan);
        refresh.setVisibility(useLivePosition ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnStartTracking).setOnClickListener(v -> startTracking());
        findViewById(R.id.btnStartPdrTracking).setVisibility(SHOW_EXPERIMENTAL_NAVIGATION_PDR ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnStartPdrTracking).setOnClickListener(v -> startPdrTracking(true));
        findViewById(R.id.btnExportPdrTrace).setOnClickListener(v -> {
            if (pdrTrace == null || pdrTracking != null) return;
            traceToExport = pdrTrace.json();
            traceExport.launch("indoornav-pdr-" + System.currentTimeMillis() + ".json");
        });
        findViewById(R.id.btnStopTracking).setOnClickListener(v -> stopTracking());
        findViewById(R.id.btnChooseStart).setOnClickListener(v -> chooseStart());
        findViewById(R.id.btnFitNavigationMap).setOnClickListener(v -> map.resetToFit());
        findViewById(R.id.btnRouteSteps).setOnClickListener(v -> {
            var route = navigation.getCurrentRoute().getValue();
            if (route != null && route.isPathFound()) {
                new AlertDialog.Builder(this).setTitle("Route instructions")
                        .setItems(route.getTurnByTurnInstructions().toArray(new String[0]), null)
                        .setPositiveButton("Close", null).show();
            }
        });
        refresh.setOnClickListener(v -> {
            if (tracking || pdrTracking != null || !useLivePosition || !active || app.getSelectedFloor() != floor
                    || (offline && !offlineReady()) || scanner.isScanning()) return;
            if (offline && demo) {
                pause("Select Real Mode for offline hardware positioning.");
                return;
            }
            scanRevision++;
            scanner.startScan();
        });
        observeNavigation();
        app.observeSelectedFloor().observe(this, selected -> {
            if (selected == floor) return;
            stopTracking();
            handler.removeCallbacksAndMessages(null);
            scanner.unregister();
            if (prediction != null) prediction.cancel();
            pause("Floor selection changed. Choose the destination again.");
        });
        if (floor == null || roomId <= 0) {
            pause("Select a floor and destination to navigate.");
            return;
        }
        map.setMapDimensions(floor.getWidthMeters(), floor.getHeightMeters());
        mapData.getOfflineFloor().observe(this, saved -> {
            if (saved != null) map.setMapDimensions(saved.getWidthMeters(), saved.getHeightMeters());
        });
        mapData.getMapImage().observe(this, image -> map.setFloorBackground(image, !offline || demo));
        mapData.getIsLoading().observe(this, loading -> {
            if (offline && !Boolean.TRUE.equals(loading)) updateRoute();
        });
        mapData.getRooms().observe(this, rooms -> {
            map.setRooms(rooms);
            destination = rooms.stream().filter(room -> room.getId() == roomId).findFirst().orElse(null);
            updateRoute();
        });
        mapData.getEdges().observe(this, edges -> {
            map.setNavigationGraph(mapData.getNodes().getValue(), edges);
            navigation.setGraph(mapData.getNodes().getValue(), edges);
            updateRoute();
        });
        mapData.getStatusMessage().observe(this, message -> {
            if (message != null) {
                if (offline) label(R.id.tvTurnInstruction, message);
                else pause(message);
            }
        });
        mapData.loadFloorData(floor);
        scanner.setScanListener(new WifiScannerManager.ScanListener() {
            @Override public void onScanSuccess(List<WifiScanSample> samples, boolean simulated) {
                if (tracking) {
                    if (!simulated) predictTracking(samples);
                    else trackingFailure("Hardware Wi-Fi readings required.");
                    return;
                }
                if (!useLivePosition) return;
                if (offline) {
                    if (!simulated) predictOffline(samples);
                } else if (simulated == demo) {
                    predict(samples);
                }
            }
            @Override public void onScanThrottled(String message, List<WifiScanSample> cached) {
                if (tracking) trackingFailure("Waiting for a fresh Wi-Fi scan. Android may limit scan frequency.");
                else pause(message);
            }
            @Override public void onScanError(String message) {
                if (tracking) trackingFailure(message);
                else pause(message);
            }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        active = true;
        if (floor != null && floor == app.getSelectedFloor()
                && getIntent().getLongExtra(Constants.EXTRA_DESTINATION_ROOM_ID, -1) > 0) {
            updateRoute();
        }
    }

    @Override protected void onStop() {
        active = false;
        stopTracking();
        scanRevision++;
        handler.removeCallbacksAndMessages(null);
        scanner.unregister();
        if (prediction != null) prediction.cancel();
        if (offline || !useLivePosition) {
            navigation.stopNavigation();
            map.clearUserPosition();
        } else {
            pause("Navigation paused.");
        }
        super.onStop();
    }

    @Override protected void onDestroy() {
        offlineWorker.shutdownNow();
        super.onDestroy();
    }

    private void startTracking() {
        if (tracking || pdrTracking != null || !active) return;
        if (scanner.isScanning()) {
            label(R.id.tvTrackingStatus, "Wait for the current Wi-Fi scan to finish.");
            return;
        }
        if (floor == null || floor != app.getSelectedFloor() || demo) {
            label(R.id.tvTrackingStatus, "Select a real floor to track with its downloaded model.");
            return;
        }
        tracking = true;
        previousScanAt = -1;
        previousFreshScanAt = -1;
        lastTrackingUpdate = "—";
        scanRevision++;
        scanner.unregister();
        if (prediction != null) prediction.cancel();
        handler.removeCallbacks(expire);
        map.clearUserPosition();
        findViewById(R.id.btnStartTracking).setVisibility(View.GONE);
        findViewById(R.id.btnStartPdrTracking).setVisibility(View.GONE);
        findViewById(R.id.btnStopTracking).setVisibility(View.VISIBLE);
        findViewById(R.id.btnOfflineNavigationScan).setEnabled(false);
        label(R.id.tvTrackingStatus, "Waiting for a fresh Wi-Fi scan.");
        handler.post(trackingScan);
    }

    private void stopTracking() {
        if (pdrDialog != null) {
            pdrDialog.dismiss();
            pdrDialog = null;
        }
        if (pdrTracking != null) {
            pdrTracking.stop();
            pdrTracking = null;
            findViewById(R.id.btnExportPdrTrace).setVisibility(SHOW_EXPERIMENTAL_NAVIGATION_PDR ? View.VISIBLE : View.GONE);
            findViewById(R.id.btnStartTracking).setVisibility(View.VISIBLE);
            findViewById(R.id.btnStartPdrTracking).setVisibility(SHOW_EXPERIMENTAL_NAVIGATION_PDR ? View.VISIBLE : View.GONE);
            findViewById(R.id.btnStopTracking).setVisibility(View.GONE);
            findViewById(R.id.btnOfflineNavigationScan).setEnabled(true);
            label(R.id.tvTrackingStatus, "PDR tracking stopped.");
        }
        if (!tracking) return;
        tracking = false;
        predictionPending = false;
        scanRevision++;
        handler.removeCallbacks(trackingScan);
        scanner.unregister();
        map.clearUserPosition();
        findViewById(R.id.btnStartTracking).setVisibility(View.VISIBLE);
        findViewById(R.id.btnStartPdrTracking).setVisibility(SHOW_EXPERIMENTAL_NAVIGATION_PDR ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnStopTracking).setVisibility(View.GONE);
        findViewById(R.id.btnOfflineNavigationScan).setEnabled(true);
        label(R.id.tvTrackingStatus, "Tracking stopped. Last successful update: " + lastTrackingUpdate);
    }

    private void startPdrTracking(boolean requestPermission) {
        if (!SHOW_EXPERIMENTAL_NAVIGATION_PDR || !active || floor == null
                || floor != app.getSelectedFloor() || tracking || pdrTracking != null) return;
        if (sourceRoomId <= 0) {
            label(R.id.tvTrackingStatus, "Choose a starting room before starting PDR.");
            return;
        }
        List<NavigationNode> nodes = mapData.getNodes().getValue();
        var edges = mapData.getEdges().getValue();
        if (nodes == null || edges == null || edges.isEmpty()) {
            label(R.id.tvTrackingStatus, "Walkable graph unavailable. Download the floor data and open Navigation in Offline mode.");
            return;
        }
        FloorPdrMatcher matcher = new FloorPdrMatcher(nodes, edges);
        NavigationNode start = nodes.stream()
                .filter(node -> Long.valueOf(sourceRoomId).equals(node.getAssociatedRoomId())
                        && !matcher.outgoing(node).isEmpty())
                .min(java.util.Comparator.comparingInt(node -> "ROOM_DOOR".equalsIgnoreCase(node.getNodeType()) ? 0 : 1))
                .orElse(null);
        if (start == null || matcher.outgoing(start).isEmpty()) {
            label(R.id.tvTrackingStatus, "The starting room has no walkable entrance.");
            return;
        }
        if (requestPermission && Build.VERSION.SDK_INT >= 29
                && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            stepPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION);
            return;
        }
        scanRevision++;
        scanner.unregister();
        if (prediction != null) prediction.cancel();
        handler.removeCallbacks(expire);
        Floor savedFloor = mapData.getOfflineFloor().getValue();
        PdrTrace trace = new PdrTrace(savedFloor == null ? floor : savedFloor, demo, nodes, edges);
        NavigationPdrTracking session = new NavigationPdrTracking(map, matcher, trace,
                message -> label(R.id.tvTrackingStatus, message));
        if (!session.listen()) {
            label(R.id.tvTrackingStatus, "PDR requires a usable accelerometer and Rotation Vector.");
            return;
        }
        pdrTracking = session;
        pdrTrace = trace;
        findViewById(R.id.btnExportPdrTrace).setVisibility(View.GONE);
        session.publish("Recording · Waiting for accelerometer and heading");
        List<FloorPdrMatcher.Segment> exits = matcher.outgoing(start);
        List<FloorPdrMatcher.Segment> corridorExits = new ArrayList<>();
        for (FloorPdrMatcher.Segment edge : exits) {
            if ("CORRIDOR".equalsIgnoreCase(edge.to.getNodeType()) && edge.to.getAssociatedRoomId() == null) {
                corridorExits.add(edge);
            }
        }
        if (corridorExits.size() == 1 || exits.size() == 1) {
            alignPdr(start, corridorExits.size() == 1 ? corridorExits.get(0) : exits.get(0), session);
            return;
        }
        String[] names = exits.stream().map(edge -> nodeName(edge.to) + " · "
                + CompassHeading.cardinal(edge.bearing()) + " on map").toArray(String[]::new);
        pdrDialog = new AlertDialog.Builder(this).setTitle("Choose the edge you will walk toward")
                .setItems(names, (dialog, index) -> alignPdr(start, exits.get(index), session))
                .setNegativeButton("Cancel", (dialog, which) -> stopTracking()).create();
        pdrDialog.setOnCancelListener(dialog -> stopTracking());
        pdrDialog.show();
    }

    private void alignPdr(NavigationNode start, FloorPdrMatcher.Segment edge, NavigationPdrTracking session) {
        pdrDialog = new AlertDialog.Builder(this)
                .setMessage("Stand at " + nodeName(start) + " and face " + nodeName(edge.to)
                        + " (" + CompassHeading.cardinal(edge.bearing()) + " on map). "
                        + "Hold the phone flat with its physical top pointing in the direction you will walk. Keep the same grip after aligning.")
                .setPositiveButton("Align and start", null)
                .setNegativeButton("Cancel", (dialog, which) -> stopTracking()).create();
        pdrDialog.setOnCancelListener(dialog -> stopTracking());
        pdrDialog.show();
        pdrDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String problem = session.align(start, edge);
            if (problem != null) {
                pdrDialog.setMessage(problem + "\nFace " + nodeName(edge.to) + " when aligning.");
                return;
            }
            pdrDialog.dismiss();
            pdrDialog = null;
            findViewById(R.id.btnStartTracking).setVisibility(View.GONE);
            findViewById(R.id.btnStartPdrTracking).setVisibility(View.GONE);
            findViewById(R.id.btnStopTracking).setVisibility(View.VISIBLE);
            findViewById(R.id.btnOfflineNavigationScan).setEnabled(false);
        });
    }

    private static String nodeName(NavigationNode node) {
        return node.getLabel() == null || node.getLabel().isEmpty() ? node.getNodeCode() : node.getLabel();
    }

    private void predictTracking(List<WifiScanSample> samples) {
        if (predictionPending) return;
        long now = SystemClock.elapsedRealtime();
        if (previousFreshScanAt >= 0) {
            Log.d("IndoorLiveTracking", "fresh scan interval ms=" + (now - previousFreshScanAt));
        }
        previousFreshScanAt = now;
        predictionPending = true;
        long revision = scanRevision;
        OfflineModelStore store = new OfflineModelStore(app.getFilesDir(), app.getServerBaseUrl());
        offlineWorker.execute(() -> {
            long startedAt = SystemClock.elapsedRealtime();
            try {
                PositionPrediction result = OfflineKnnPredictor.predict(store, floor.getBuildingId(),
                        floor.getId(), false, samples);
                Log.d("IndoorLiveTracking", "prediction ms=" + (SystemClock.elapsedRealtime() - startedAt)
                        + ", point=" + result.getPointCode() + ", matched APs=" + result.getMatchedApsCount());
                handler.post(() -> {
                    if (!tracking || !active || scanRevision != revision) return;
                    predictionPending = false;
                    if (!result.isLowConfidence()) {
                        lastTrackingUpdate = android.text.format.DateFormat.getTimeFormat(this)
                                .format(new java.util.Date());
                    }
                    map.setUserPosition(result.getEstimatedX(), result.getEstimatedY(), 2f, result.isLowConfidence());
                    label(R.id.tvTrackingStatus, String.format(Locale.US, "%s%.3f confidence · %d matched APs\nLast successful update: %s",
                            result.isLowConfidence() ? "Uncertain · " : "", result.getConfidence(),
                            result.getMatchedApsCount(), lastTrackingUpdate));
                });
            } catch (IOException | RuntimeException error) {
                Log.d("IndoorLiveTracking", "prediction failed after " + (SystemClock.elapsedRealtime() - startedAt) + " ms");
                handler.post(() -> {
                    if (!tracking || !active || scanRevision != revision) return;
                    predictionPending = false;
                    trackingFailure(error instanceof IllegalArgumentException && error.getMessage() != null
                            ? error.getMessage() : "Offline model unavailable. Download it again for this floor.");
                });
            }
        });
    }

    private void trackingFailure(String message) {
        map.clearUserPosition();
        label(R.id.tvTrackingStatus, message + "\nLast successful update: " + lastTrackingUpdate);
    }

    private boolean offlineReady() {
        if (Boolean.TRUE.equals(mapData.getIsLoading().getValue())) return false;
        String issue = mapData.getStatusMessage().getValue();
        if (issue == null && mapData.getOfflineFloor().getValue() == null) return false;
        List<?> nodes = mapData.getNodes().getValue();
        List<?> edges = mapData.getEdges().getValue();
        if (issue == null && (nodes == null || nodes.isEmpty() || edges == null || edges.isEmpty())) {
            issue = "Navigation data is incomplete. This floor needs walkable nodes and edges.";
        }
        if (issue == null && destination == null) issue = "Destination is missing from the saved floor.";
        if (issue != null) label(R.id.tvTurnInstruction, issue);
        return issue == null;
    }

    private void predictOffline(List<WifiScanSample> samples) {
        if (!active || floor != app.getSelectedFloor()) return;
        long revision = scanRevision;
        OfflineModelStore store = new OfflineModelStore(app.getFilesDir(), app.getServerBaseUrl());
        offlineWorker.execute(() -> {
            try {
                PositionPrediction position = OfflineKnnPredictor.predict(store, floor.getBuildingId(),
                        floor.getId(), demo, samples);
                handler.post(() -> {
                    if (!active || revision != scanRevision || floor != app.getSelectedFloor()) return;
                    if (position.isLowConfidence()) {
                        pause("Position confidence is too low. Scan again near surveyed access points.");
                    } else {
                        app.setPosition(position);
                        updateRoute();
                    }
                });
            } catch (IOException | IllegalArgumentException error) {
                handler.post(() -> {
                    if (active && revision == scanRevision && floor == app.getSelectedFloor()) {
                        pause(error instanceof IOException ? "Offline model invalid. Download it again." : error.getMessage());
                    }
                });
            }
        });
    }

    private void predict(List<WifiScanSample> samples) {
        if (!useLivePosition || offline || !active || app.getSelectedFloor() != floor || samples.isEmpty()) return;
        if (prediction != null) prediction.cancel();
        List<Map<String, Object>> readings = new ArrayList<>();
        for (WifiScanSample sample : samples) {
            Map<String, Object> observation = new HashMap<>();
            observation.put("bssid", sample.getBssid());
            observation.put("rssi", sample.getRssi());
            observation.put("frequencyMhz", sample.getFrequencyMhz());
            readings.add(observation);
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("floorId", floor.getId());
        payload.put("demo", demo);
        payload.put("readings", readings);
        prediction = ApiClient.getApiService().predictPosition(payload);
        prediction.enqueue(new Callback<>() {
            @Override public void onResponse(Call<PositionPrediction> call, Response<PositionPrediction> response) {
                if (!isCurrent(call)) return;
                if (!response.isSuccessful() || response.body() == null || response.body().isLowConfidence()) {
                    pause("Reliable position unavailable. Check Wi-Fi and the selected floor model.");
                    return;
                }
                app.setPosition(response.body());
                updateRoute();
            }
            @Override public void onFailure(Call<PositionPrediction> call, Throwable error) {
                if (isCurrent(call)) pause("Positioning service unavailable.");
            }
        });
    }

    private boolean isCurrent(Call<PositionPrediction> call) {
        return useLivePosition && active && prediction == call && !call.isCanceled() && floor == app.getSelectedFloor();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("live_start", useLivePosition);
        state.putLong("start_room", sourceRoomId);
    }

    private void chooseStart() {
        if (floor != app.getSelectedFloor() || destination == null) {
            showMessage("Destination unavailable. Check the floor data.");
            return;
        }
        if (startDialog != null && startDialog.isShowing()) return;
        List<Room> rooms = mapData.getRooms().getValue();
        if (rooms == null) return;
        List<String> options = new ArrayList<>();
        options.add("Current location");
        for (Room room : rooms) {
            String number = room.getRoomNumber();
            String name = room.getRoomName();
            options.add(number == null || number.isEmpty() || number.equalsIgnoreCase(name)
                    ? name : number + " · " + name);
        }
        startDialog = new AlertDialog.Builder(this).setTitle("Choose starting point")
                .setItems(options.toArray(new String[0]), (dialog, index) -> {
                    stopTracking();
                    useLivePosition = index == 0;
                    sourceRoomId = useLivePosition ? -1 : rooms.get(index - 1).getId();
                    startChosen = true;
                    scanRevision++;
                    handler.removeCallbacks(expire);
                    scanner.unregister();
                    if (prediction != null) prediction.cancel();
                    navigation.stopNavigation();
                    map.clearUserPosition();
                    findViewById(R.id.btnOfflineNavigationScan).setVisibility(
                            useLivePosition ? View.VISIBLE : View.GONE);
                    label(R.id.tvTargetDestination, (demo ? "[DEMO] " : "")
                            + (useLivePosition ? "Current location" : options.get(index))
                            + " → " + destination.getRoomName());
                    updateRoute();
                }).setNegativeButton("Cancel", null).create();
        startDialog.show();
    }

    private void showMessage(String message) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
    }

    private void updateRoute() {
        if (!active || floor != app.getSelectedFloor()) return;
        if (offline && !offlineReady()) return;
        if (destination == null) return;
        if (!startChosen) {
            label(R.id.tvTurnInstruction, "Choose a starting room or use your current location.");
            if (startDialog == null) chooseStart();
            return;
        }
        if (!useLivePosition) {
            List<Room> rooms = mapData.getRooms().getValue();
            Room source = rooms == null ? null : rooms.stream()
                    .filter(room -> room.getId() == sourceRoomId).findFirst().orElse(null);
            if (source == null) {
                label(R.id.tvTurnInstruction, "Starting room unavailable. Choose another starting point.");
            } else {
                label(R.id.tvTargetDestination, (demo ? "[DEMO] " : "")
                        + source.getRoomName() + " → " + destination.getRoomName());
                navigation.startNavigation(source, destination);
            }
            return;
        }
        if (tracking) return;
        PositionPrediction position = app.getFreshPosition();
        if (position == null) {
            label(R.id.tvTurnInstruction, offline
                    ? "Location unavailable. Scan again or choose a starting room."
                    : "Location unavailable. Tap Update Location or choose a starting room.");
        }
        if (position == null || destination == null || app.getSelectedFloor() != floor) return;
        map.setUserPosition(position.getEstimatedX(), position.getEstimatedY(), 2.0f);
        if (Boolean.TRUE.equals(navigation.getIsNavigating().getValue())) {
            navigation.updateEstimatedPosition(position);
        } else {
            navigation.startNavigation(position.getEstimatedX(), position.getEstimatedY(), destination);
        }
        handler.removeCallbacks(expire);
        handler.postDelayed(expire, app.getFreshPositionRemainingMillis());
    }

    private void pause(String message) {
        navigation.stopNavigation();
        map.clearUserPosition();
        map.clearRoute();
        if (useLivePosition && floor == app.getSelectedFloor()) app.setPosition(null);
        label(R.id.tvTurnInstruction, message);
        label(R.id.tvRemainingDistance, "--");
        label(R.id.tvRemainingTime, "--");
    }

    private void observeNavigation() {
        navigation.getCurrentRoute().observe(this, route -> {
            boolean found = route != null && route.isPathFound();
            findViewById(R.id.btnRouteSteps).setEnabled(found);
            if (!found) {
                label(R.id.tvRemainingDistance, "—");
                label(R.id.tvRemainingTime, "—");
                map.clearRoute();
                return;
            }
            List<NavigationNode> path = route.getPathNodes();
            map.setActiveRoute(path);
            if (!path.isEmpty()) {
                if (!useLivePosition) map.setStartPosition(path.get(0).getX(), path.get(0).getY());
                NavigationNode end = path.get(path.size() - 1);
                map.setDestinationPosition(end.getX(), end.getY());
            }
        });
        navigation.getCurrentInstruction().observe(this, text -> {
            label(R.id.tvTurnInstruction, text);
            android.widget.ImageView icon = findViewById(R.id.ivTurnIcon);
            String directions = text.toLowerCase(Locale.ROOT);
            icon.setRotation(directions.contains("turn left") ? -90 : directions.contains("turn right") ? 90 : 0);
        });
        navigation.getRemainingDistanceMeters().observe(this, meters ->
                label(R.id.tvRemainingDistance, hasRoute() ? String.format(Locale.US, "%.1f m", meters) : "—"));
        navigation.getRemainingSeconds().observe(this, seconds -> label(R.id.tvRemainingTime, hasRoute() ? seconds + " sec" : "—"));
        navigation.getIsLowConfidence().observe(this, low ->
                findViewById(R.id.layoutLowConfidenceBanner).setVisibility(low ? View.VISIBLE : View.GONE));
    }

    private boolean hasRoute() {
        var route = navigation.getCurrentRoute().getValue();
        return route != null && route.isPathFound();
    }

    private void label(int id, String text) {
        ((TextView) findViewById(id)).setText(text);
    }
}
