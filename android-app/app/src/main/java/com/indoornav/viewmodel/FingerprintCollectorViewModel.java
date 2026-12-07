package com.indoornav.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import com.indoornav.IndoorNavApp;
import com.indoornav.data.local.IndoorNavDao;
import com.indoornav.data.local.IndoorNavDatabase;
import com.indoornav.data.local.SurveyScan;
import com.indoornav.data.local.SelectionCache;
import com.indoornav.data.local.SurveySession;
import com.indoornav.data.local.SurveyUploadJob;
import com.indoornav.data.remote.ApiClient;
import com.indoornav.model.Floor;
import com.indoornav.model.ReferencePoint;
import com.indoornav.model.WifiScanSample;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FingerprintCollectorViewModel extends AndroidViewModel {
    private static final ExecutorService STORAGE = Executors.newSingleThreadExecutor();
    private final IndoorNavApp app = IndoorNavApp.getInstance();
    private final IndoorNavDao dao;
    private final Floor floor = app.getSelectedFloor();
    private final boolean demo = app.isDemoMode();
    private final String server = app.getServerBaseUrl();
    private volatile ReferencePoint activePoint;
    private final MutableLiveData<List<ReferencePoint>> referencePoints = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<ReferencePoint> selectedPoint = new MutableLiveData<>();
    private final MutableLiveData<List<WifiScanSample>> latest = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Integer> count = new MutableLiveData<>(0);
    private final MutableLiveData<String> status = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isUploading = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> target = new MutableLiveData<>(25);

    public FingerprintCollectorViewModel(@NonNull Application application) {
        super(application);
        dao = IndoorNavDatabase.getInstance(application).indoorNavDao();
        loadReferencePoints();
    }

    public LiveData<List<ReferencePoint>> getReferencePoints() { return referencePoints; }
    public LiveData<ReferencePoint> getSelectedPoint() { return selectedPoint; }
    public LiveData<List<WifiScanSample>> getLatestScanResults() { return latest; }
    public LiveData<Integer> getCollectedSampleCount() { return count; }
    public LiveData<Boolean> getIsUploading() { return isUploading; }
    public LiveData<String> getStatusMessage() { return status; }
    public LiveData<Integer> getTargetScans() { return target; }

    public void selectReferencePoint(ReferencePoint point) {
        if (point == activePoint) return;
        activePoint = point;
        selectedPoint.setValue(point);
        refreshProgress();
    }

    public void refreshProgress() {
        ReferencePoint point = selectedPoint.getValue();
        if (point == null || floor == null || demo) return;
        STORAGE.execute(() -> {
            SurveySession session = pending(point);
            if (!isCurrent(point)) return;
            target.postValue(session == null ? 25 : session.targetScans);
            count.postValue(session == null ? 0 : dao.getSurveyScans(session.id).size());
            status.postValue(session == null ? "Ready to collect scans at " + point.getPointCode()
                    : session.queued ? "Upload queued. Reopen this screen to refresh progress."
                    : "Resumed the saved collection session.");
        });
    }

    public void showDiagnosticScans(List<WifiScanSample> scans) { latest.setValue(scans); }

    public void addScanSample(ReferencePoint point, List<WifiScanSample> scans, boolean simulated, int requestedTarget) {
        latest.setValue(scans);
        if (simulated) {
            status.setValue("[DEMO] Simulated scan shown. Nothing was saved.");
            return;
        }
        if (!isCurrent(point) || scans.isEmpty()) return;
        WifiScanSample first = scans.get(0);
        if (first.getScanUuid() == null || scans.stream().anyMatch(sample ->
                !sample.isFresh() || !first.getScanUuid().equals(sample.getScanUuid())
                        || first.getTimestampMillis() != sample.getTimestampMillis())) return;
        STORAGE.execute(() -> {
            SurveySession session = pending(point);
            if (session == null) {
                session = new SurveySession();
                session.id = UUID.randomUUID().toString();
                session.serverUrl = server;
                session.buildingId = floor.getBuildingId();
                session.floorId = floor.getId();
                session.referencePointId = point.getId();
                session.targetScans = Math.min(250, Math.max(1, requestedTarget));
                session.createdAt = System.currentTimeMillis();
                dao.insertSurvey(session);
            }
            if (session.queued) {
                status.postValue("This batch is queued. Wait for upload confirmation before starting another.");
                return;
            }
            if (dao.getSurveyScans(session.id).size() >= session.targetScans) {
                status.postValue("Sample target reached. Upload this session.");
                return;
            }
            JsonArray entries = new JsonArray();
            for (WifiScanSample sample : scans) {
                JsonObject entry = new JsonObject();
                entry.addProperty("bssid", sample.getBssid());
                entry.addProperty("ssid", sample.getSsid());
                entry.addProperty("rssi", sample.getRssi());
                entry.addProperty("frequencyMhz", sample.getFrequencyMhz());
                entry.addProperty("timestampMillis", sample.getTimestampMillis());
                entry.addProperty("observedAtMillis", sample.getObservedAtMillis());
                entry.addProperty("scanUuid", sample.getScanUuid());
                entries.add(entry);
            }
            SurveyScan scan = new SurveyScan();
            scan.id = first.getScanUuid();
            scan.sessionId = session.id;
            scan.timestampMillis = first.getTimestampMillis();
            scan.readingsJson = entries.toString();
            long inserted = dao.insertSurveyScan(scan);
            if (!isCurrent(point)) return;
            int size = dao.getSurveyScans(session.id).size();
            target.postValue(session.targetScans);
            count.postValue(size);
            status.postValue(inserted == -1 ? "Duplicate scan ignored." : "Fresh scan " + size + " saved on device.");
        });
    }

    public void clearBatch(ReferencePoint point) {
        if (!isCurrent(point) || point != selectedPoint.getValue()) {
            status.setValue("Select a real reference point to clear its batch.");
            return;
        }
        if (Boolean.TRUE.equals(isUploading.getValue())) {
            status.setValue("Wait for upload confirmation before clearing this batch.");
            return;
        }
        STORAGE.execute(() -> {
            if (!isCurrent(point)) return;
            boolean cleared = dao.clearUnsentSurvey(server, floor.getBuildingId(), floor.getId(), point.getId());
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                if (!isCurrent(point)) return;
                if (cleared) {
                    target.setValue(25);
                    count.setValue(0);
                    latest.setValue(Collections.emptyList());
                    status.setValue("Unsent batch cleared.");
                } else {
                    status.setValue("Wait for upload confirmation before clearing this batch.");
                }
            });
        });
    }

    public void uploadAccumulatedReadings() {
        ReferencePoint point = selectedPoint.getValue();
        if (!isCurrent(point)) {
            status.setValue("Select a real reference point to upload.");
            return;
        }
        isUploading.setValue(true);
        STORAGE.execute(() -> {
            SurveySession session = pending(point);
            if (session == null || dao.getSurveyScans(session.id).isEmpty()) {
                status.postValue("No saved scans to upload.");
            } else {
                dao.enqueueSurvey(session.id);
                SurveyUploadJob.schedule(app);
                status.postValue("Batch saved to the upload queue. Set survey credentials in Admin before retrying.");
            }
            isUploading.postValue(false);
        });
    }

    private boolean isCurrent(ReferencePoint point) {
        return !demo && point != null && floor != null && !app.isDemoMode() && point == activePoint
                && floor == app.getSelectedFloor() && server.equals(app.getServerBaseUrl());
    }

    private SurveySession pending(ReferencePoint point) {
        return dao.findPendingSurvey(server, floor.getBuildingId(), floor.getId(), point.getId());
    }

    private void loadReferencePoints() {
        if (floor == null) {
            status.setValue("Select a building and floor first.");
            return;
        }
        SelectionCache cache = new SelectionCache(app.getPreferences(), server, demo);
        String key = "reference-points:" + floor.getId();
        ApiClient.getApiService().getReferencePoints(floor.getId(), demo).enqueue(new Callback<>() {
            @Override public void onResponse(Call<List<ReferencePoint>> call, Response<List<ReferencePoint>> response) {
                if (floor != app.getSelectedFloor()) return;
                if (response.isSuccessful() && response.body() != null) {
                    cache.write(key, response.body());
                    referencePoints.setValue(response.body());
                    if (response.body().isEmpty()) status.setValue("This floor has no active reference points.");
                } else {
                    status.setValue("Cannot load reference points (HTTP " + response.code() + ").");
                }
            }
            @Override public void onFailure(Call<List<ReferencePoint>> call, Throwable error) {
                if (floor != app.getSelectedFloor()) return;
                List<ReferencePoint> saved = cache.read(key, new TypeToken<List<ReferencePoint>>() {}.getType());
                referencePoints.setValue(saved);
                status.setValue(saved.isEmpty() ? "Cannot reach the backend to load reference points."
                        : "Offline ? using the reference points from the last successful sync.");
            }
        });
    }
}
