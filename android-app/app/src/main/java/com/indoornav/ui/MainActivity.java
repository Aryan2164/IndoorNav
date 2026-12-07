package com.indoornav.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.*;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.indoornav.IndoorNavApp;
import com.indoornav.R;
import com.indoornav.data.remote.ApiClient;
import com.indoornav.data.local.OfflineModelStore;
import com.indoornav.model.OfflineKnnPredictor;
import com.indoornav.model.Building;
import com.indoornav.model.Floor;
import com.indoornav.model.PositionPrediction;
import com.indoornav.model.WifiScanSample;
import com.indoornav.util.PermissionHelper;
import com.indoornav.viewmodel.HomeViewModel;
import com.indoornav.wifi.WifiScannerManager;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSION_REQ_CODE = 1001;

    private HomeViewModel viewModel;
    private WifiScannerManager wifiScanner;

    private Spinner spinnerBuilding, spinnerFloor;
    private TextView tvFloorInfo, tvConfidenceBadge, tvCurrentLocationName, tvCoordinates;
    private Button btnRefreshPosition;
    private SwitchMaterial switchDemoMode;

    private final IndoorNavApp app = IndoorNavApp.getInstance();
    private Floor scanFloor;
    private Floor displayedFloor;
    private boolean showingPosition;
    private final ExecutorService offlineWorker = Executors.newSingleThreadExecutor();
    private long scanGeneration;
    private Call<PositionPrediction> predictionCall;
    private final Runnable expirePosition = () -> showUnavailable("Position expired. Refresh to scan again.");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        wifiScanner = new WifiScannerManager(this);

        initViews();
        setupListeners();
        setupWifiScanner();
        renderUnavailable("Select a building and floor.");
        observeViewModel();
        checkAndRequestPermissions();
    }

    private void initViews() {
        spinnerBuilding = findViewById(R.id.spinnerBuilding);
        spinnerFloor = findViewById(R.id.spinnerHomeFloor);
        tvFloorInfo = findViewById(R.id.tvFloorInfo);
        tvConfidenceBadge = findViewById(R.id.tvConfidenceBadge);
        tvCurrentLocationName = findViewById(R.id.tvCurrentLocationName);
        tvCoordinates = findViewById(R.id.tvCoordinates);
        btnRefreshPosition = findViewById(R.id.btnRefreshPosition);
        switchDemoMode = findViewById(R.id.switchDemoMode);

        SwitchMaterial offlineSwitch = findViewById(R.id.switchOfflinePositioning);
        TextView predictionSource = findViewById(R.id.tvPredictionSource);
        boolean offlineSelected = viewModel.isOfflinePositioning();
        offlineSwitch.setChecked(offlineSelected);
        bindPositioningMode(offlineSwitch, predictionSource, offlineSelected);
        offlineSwitch.setOnCheckedChangeListener((button, offline) -> {
            bindPositioningMode(offlineSwitch, predictionSource, offline);
            cancelPositionRequest();
            viewModel.setOfflinePositioning(offline);
            showUnavailable("Refresh to estimate your position.");
        });

        switchDemoMode.setChecked(IndoorNavApp.getInstance().isDemoMode());
    }

    private void bindPositioningMode(SwitchMaterial modeSwitch, TextView predictionSource, boolean offline) {
        modeSwitch.setText(offline ? R.string.offline_positioning : R.string.online_positioning);
        predictionSource.setText(offline ? R.string.offline_prediction_source : R.string.online_prediction_source);
    }

    private void setupListeners() {
        findViewById(R.id.cardViewMap).setOnClickListener(v -> startActivity(new Intent(this, MapActivity.class)));
        spinnerBuilding.setOnItemSelectedListener(new SelectionListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int index, long id) {
                viewModel.selectBuilding((Building) parent.getItemAtPosition(index));
            }
        });
        spinnerFloor.setOnItemSelectedListener(new SelectionListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int index, long id) {
                Floor selected = (Floor) parent.getItemAtPosition(index);
                if (app.getFloors().contains(selected)) app.selectFloor(selected);
            }
        });
        findViewById(R.id.cardSearchDestination).setOnClickListener(v -> {
            startActivity(new Intent(this, SearchActivity.class));
        });

        findViewById(R.id.cardWifiSurvey).setOnClickListener(v -> {
            startActivity(new Intent(this, DataCollectionActivity.class));
        });

        findViewById(R.id.cardAdmin).setOnClickListener(v -> {
            startActivity(new Intent(this, AdminActivity.class));
        });

        findViewById(R.id.btnSettings).setOnClickListener(v -> showServerSettingsDialog());

        btnRefreshPosition.setOnClickListener(v -> refreshLocation());

        switchDemoMode.setOnCheckedChangeListener((btn, isChecked) -> {
            cancelPositionRequest();
            IndoorNavApp.getInstance().setDemoMode(isChecked);
            String modeStr = isChecked ? "Demo Mode (Simulated APs)" : "Real Mode (Hardware Wi-Fi)";
            Toast.makeText(this, "Switched to " + modeStr, Toast.LENGTH_SHORT).show();
            viewModel.loadBuildings();
            if (!isChecked) checkAndRequestPermissions();
        });
    }

    private void setupWifiScanner() {
        wifiScanner.setScanListener(new WifiScannerManager.ScanListener() {
            @Override
            public void onScanSuccess(List<WifiScanSample> scanResults, boolean isSimulated) {
                if (scanFloor == null) return;
                if (isSimulated != app.isDemoMode()) {
                    showUnavailable("Wi-Fi scan mode changed. Tap Update Location to scan again.");
                    return;
                }
                sendScansForPositioning(scanResults);
            }

            @Override
            public void onScanThrottled(String message, List<WifiScanSample> cachedResults) {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                showUnavailable(message);
            }

            @Override
            public void onScanError(String errorMessage) {
                showUnavailable(errorMessage);
            }
        });
    }

    private void refreshLocation() {
        if (wifiScanner.isScanning()) return;
        cancelPositionRequest();
        if (viewModel.isOfflinePositioning() && app.isDemoMode()) {
            showUnavailable("Select Real Mode for offline hardware positioning.");
            return;
        }
        Floor floor = app.getSelectedFloor();
        if (floor == null) {
            showUnavailable("Select a building and floor first.");
            return;
        }
        if (!app.isDemoMode() && !PermissionHelper.hasAllWifiPermissions(this)) {
            showUnavailable("Allow precise location and nearby Wi-Fi permissions, then tap Update Location.");
            checkAndRequestPermissions();
            return;
        }
        scanFloor = floor;
        app.setPosition(null);
        showingPosition = false;
        tvCoordinates.removeCallbacks(expirePosition);
        tvCurrentLocationName.setText("Scanning Wi-Fi access points…");
        tvCoordinates.setText("");
        tvConfidenceBadge.setText("Scanning");
        tvConfidenceBadge.setTextColor(getColor(R.color.text_secondary));
        wifiScanner.startScan();
    }

    private void sendScansForPositioning(List<WifiScanSample> scans) {
        Floor floor = scanFloor;
        if (floor == null) return;
        if (!sameFloor(floor, app.getSelectedFloor())) {
            showUnavailable("Floor selection changed. Tap Update Location to scan again.");
            return;
        }
        boolean demo = app.isDemoMode();
        if (scans.isEmpty()) {
            showUnavailable("No fresh Wi-Fi signals detected. Tap Update Location to try again.");
            return;
        }

        if (viewModel.isOfflinePositioning()) {
            predictOffline(floor, demo, scans);
            return;
        }

        Map<String, Object> req = new HashMap<>();
        req.put("floorId", floor.getId());
        req.put("demo", demo);
        List<Map<String, Object>> readingsList = new ArrayList<>();
        for (WifiScanSample s : scans) {
            Map<String, Object> item = new HashMap<>();
            item.put("bssid", s.getBssid());
            item.put("rssi", s.getRssi());
            item.put("frequencyMhz", s.getFrequencyMhz());
            item.put("ssid", s.getSsid());
            readingsList.add(item);
        }
        req.put("readings", readingsList);

        if (predictionCall != null) predictionCall.cancel();
        predictionCall = ApiClient.getApiService().predictPosition(req);
        predictionCall.enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<PositionPrediction> call, Response<PositionPrediction> response) {
                if (call != predictionCall || call.isCanceled() || !sameFloor(floor, app.getSelectedFloor())) return;
                if (response.isSuccessful() && response.body() != null) {
                    updateLocationUI(response.body(), false);
                } else {
                    showUnavailable("Position request failed (HTTP " + response.code() + "). Check the selected floor model.");
                }
            }

            @Override
            public void onFailure(Call<PositionPrediction> call, Throwable t) {
                if (call == predictionCall && !call.isCanceled() && sameFloor(floor, app.getSelectedFloor())) {
                    showUnavailable("Positioning service unavailable.");
                }
            }
        });
    }

    private void predictOffline(Floor floor, boolean demo, List<WifiScanSample> scans) {
        long generation = scanGeneration;
        tvCurrentLocationName.setText("Estimating position offline…");
        OfflineModelStore store = new OfflineModelStore(app.getFilesDir(), app.getServerBaseUrl());
        offlineWorker.execute(() -> {
            try {
                PositionPrediction prediction = OfflineKnnPredictor.predict(store, floor.getBuildingId(),
                        floor.getId(), demo, scans);
                runOnUiThread(() -> {
                    if (generation == scanGeneration) updateLocationUI(prediction, true);
                });
            } catch (IOException error) {
                reportOfflineFailure(generation, "Offline model could not be read or is incompatible. Download it again.");
            } catch (IllegalArgumentException error) {
                reportOfflineFailure(generation, error.getMessage());
            } catch (RuntimeException error) {
                Log.e("MainActivity", "Offline position calculation failed", error);
                reportOfflineFailure(generation, "Offline positioning failed. Scan again or download the model again.");
            }
        });
    }

    private void reportOfflineFailure(long generation, String message) {
        runOnUiThread(() -> {
            if (generation == scanGeneration) showUnavailable(message == null || message.isEmpty()
                    ? "Offline positioning failed. Tap Update Location to try again." : message);
        });
    }

    private static boolean sameFloor(Floor first, Floor second) {
        return first == second || first != null && second != null
                && Objects.equals(first.getId(), second.getId())
                && Objects.equals(first.getBuildingId(), second.getBuildingId());
    }

    private void cancelPositionRequest() {
        scanGeneration++;
        scanFloor = null;
        wifiScanner.unregister();
        if (predictionCall != null) predictionCall.cancel();
    }

    private void updateLocationUI(PositionPrediction prediction, boolean offline) {
        scanFloor = null;
        showingPosition = true;
        app.setPosition(prediction);
        tvCoordinates.removeCallbacks(expirePosition);
        tvCoordinates.postDelayed(expirePosition, 30_000L);
        tvCurrentLocationName.setText((app.isDemoMode() ? "[DEMO] " : "") + "Near point " + prediction.getPointCode());
        String mode = offline ? "Offline" : "Online";
        String updated = android.text.format.DateFormat.getTimeFormat(this).format(new Date());
        tvCoordinates.setText(String.format(Locale.US, "Estimated: (X: %.2f m, Y: %.2f m)\n%s · Updated %s",
                prediction.getEstimatedX(), prediction.getEstimatedY(), mode, updated));
        tvConfidenceBadge.setText(String.format(Locale.US, "%s %.3f",
                prediction.isLowConfidence() ? "Low confidence" : "Confidence", prediction.getConfidence()));
        tvConfidenceBadge.setTextColor(getColor(prediction.isLowConfidence() ? R.color.warning : R.color.success));
    }

    private void showUnavailable(String message) {
        scanFloor = null;
        app.setPosition(null);
        renderUnavailable(message);
    }

    private void renderUnavailable(String message) {
        showingPosition = false;
        tvCoordinates.removeCallbacks(expirePosition);
        tvCurrentLocationName.setText("Location unavailable");
        tvCoordinates.setText(message);
        tvConfidenceBadge.setText("Unavailable");
        tvConfidenceBadge.setTextColor(getColor(R.color.warning));
    }

    private void observeViewModel() {
        viewModel.getBuildings().observe(this, list -> {
            spinnerBuilding.setAdapter(selectionAdapter(list));
            int selected = 0;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getId() == app.getSavedBuildingId()) selected = i;
            }
            if (!list.isEmpty()) {
                spinnerBuilding.setSelection(selected);
                viewModel.selectBuilding(list.get(selected));
            }
        });
        app.observeSelectedFloor().observe(this, floor -> {
            boolean scopeChanged = !sameFloor(displayedFloor, floor);
            boolean interrupted = scopeChanged && scanFloor != null;
            displayedFloor = floor;
            if (scopeChanged) cancelPositionRequest();
            List<Floor> available = app.getFloors();
            spinnerFloor.setAdapter(selectionAdapter(available));
            if (floor != null) spinnerFloor.setSelection(available.indexOf(floor));
            tvFloorInfo.setText(floor == null ? "No floor selected" : String.format(Locale.US, "%.1f m \u00D7 %.1f m",
                    floor.getWidthMeters(), floor.getHeightMeters()));
            if (scopeChanged) {
                showUnavailable(interrupted ? "Floor selection changed. Tap Update Location to scan again."
                        : floor == null ? "Select a building and floor." : "Refresh to estimate your position.");
            }
        });
        viewModel.getErrorMessage().observe(this, message -> {
            if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private <T> ArrayAdapter<T> selectionAdapter(List<T> items) {
        ArrayAdapter<T> adapter = new ArrayAdapter<>(this, R.layout.spinner_selection, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    private abstract static class SelectionListener implements AdapterView.OnItemSelectedListener {
        @Override public void onNothingSelected(AdapterView<?> parent) {}
    }

    private void checkAndRequestPermissions() {
        if (!app.isDemoMode() && !PermissionHelper.hasAllWifiPermissions(this)) {
            ActivityCompat.requestPermissions(this, PermissionHelper.getRequiredWifiPermissions(), PERMISSION_REQ_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQ_CODE && !app.isDemoMode()) {
            if (grantResults.length > 0 && PermissionHelper.hasAllWifiPermissions(this)) {
                refreshLocation();
            } else {
                showUnavailable("Allow precise location and nearby Wi-Fi permissions in Android settings, then scan again.");
            }
        }
    }

    @Override protected void onStart() {
        super.onStart();
        if (showingPosition) {
            long remaining = app.getFreshPositionRemainingMillis();
            if (remaining == 0) expirePosition.run();
            else tvCoordinates.postDelayed(expirePosition, remaining);
        }
    }

    @Override protected void onStop() {
        boolean interrupted = scanFloor != null;
        cancelPositionRequest();
        if (interrupted) showUnavailable("Position update paused. Tap Update Location to scan again.");
        tvCoordinates.removeCallbacks(expirePosition);
        super.onStop();
    }

    @Override protected void onDestroy() {
        offlineWorker.shutdownNow();
        super.onDestroy();
    }

    private void showServerSettingsDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Backend Server URL");

        final EditText input = new EditText(this);
        input.setText(IndoorNavApp.getInstance().getServerBaseUrl());
        input.setPadding(30, 20, 30, 20);
        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newUrl = input.getText().toString().trim();
            if (!newUrl.isEmpty()) {
                try {
                    IndoorNavApp.getInstance().setServerBaseUrl(newUrl);
                    Toast.makeText(this, "Server URL updated.", Toast.LENGTH_SHORT).show();
                    viewModel.loadBuildings();
                } catch (IllegalArgumentException error) {
                    Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        });
        builder.setNeutralButton("Sensor Diagnostics", (dialog, which) ->
                startActivity(new Intent(this, SensorDiagnosticsActivity.class)));
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }
}
