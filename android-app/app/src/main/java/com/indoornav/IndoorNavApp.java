package com.indoornav;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.indoornav.model.Floor;
import com.indoornav.data.local.SurveyUploadJob;
import com.indoornav.data.remote.ServerAddress;
import okhttp3.HttpUrl;
import com.indoornav.model.PositionPrediction;

import java.util.ArrayList;
import java.util.List;

/**
 * Application singleton.
 *
 * Demo Mode (default=true)
 *   - Synthetic Wi-Fi APs, fictional "Tech Innovation Hub" data, demo navigation.
 *   - All demo UI elements are labelled with [DEMO].
 *
 * Real Mode (demo_mode_enabled=false)
 *   - Hardware Wi-Fi scanning only.
 *   - On any backend failure the UI shows an error — it NEVER silently falls back
 *     to hardcoded coordinates or fictional room lists.
 */
public class IndoorNavApp extends Application {

    private static IndoorNavApp instance;
    private SharedPreferences preferences;
    private final MutableLiveData<Floor> selectedFloor = new MutableLiveData<>();
    private List<Floor> floors = new ArrayList<>();
    private PositionPrediction position;
    private long positionTime;
    private volatile String authUsername = "";
    private volatile String authPassword = "";
    private volatile List<String> authRoles = java.util.Collections.emptyList();

    public Floor getSelectedFloor() { return selectedFloor.getValue(); }
    public LiveData<Floor> observeSelectedFloor() { return selectedFloor; }
    public List<Floor> getFloors() { return new ArrayList<>(floors); }

    public void setFloors(List<Floor> available) {
        floors = new ArrayList<>(available);
        if (floors.isEmpty()) {
            selectFloor(null);
            return;
        }
        long saved = preferences.getLong(selectionKey("floor"), -1);
        selectFloor(floors.stream().filter(f -> f.getId() == saved).findFirst().orElse(floors.get(0)));
    }

    public void selectFloor(Floor floor) {
        if (getSelectedFloor() == floor) return;
        position = null;
        if (floor != null) {
            preferences.edit().putLong(selectionKey("floor"), floor.getId())
                    .putLong(selectionKey("building"), floor.getBuildingId()).apply();
        }
        selectedFloor.setValue(floor);
    }

    public long getSavedBuildingId() {
        return preferences.getLong(selectionKey("building"), -1);
    }

    private String selectionKey(String kind) {
        return kind + ":" + getServerBaseUrl() + ":" + isDemoMode();
    }

    public void setPosition(PositionPrediction prediction) {
        position = prediction;
        positionTime = SystemClock.elapsedRealtime();
    }

    public PositionPrediction getFreshPosition() {
        return position != null && !position.isLowConfidence()
                && getFreshPositionRemainingMillis() > 0 ? position : null;
    }

    public long getFreshPositionRemainingMillis() {
        return Math.max(0, 30_000L - (SystemClock.elapsedRealtime() - positionTime));
    }

    // Listeners notified whenever Demo/Real mode changes so ViewModels can reload.
    private final List<Runnable> modeChangeListeners = new ArrayList<>();

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        preferences = getSharedPreferences("indoornav_prefs", Context.MODE_PRIVATE);
        preferences.edit().remove("auth_username").remove("auth_password").apply();
        SurveyUploadJob.schedule(this);
    }

    public static IndoorNavApp getInstance() {
        return instance;
    }

    public boolean isOfflinePositioning() {
        return preferences.getBoolean("offline_positioning", false);
    }

    public void setOfflinePositioning(boolean offline) {
        position = null;
        preferences.edit().putBoolean("offline_positioning", offline).apply();
        if (canUploadSurveys()) SurveyUploadJob.schedule(this);
    }

    public SharedPreferences getPreferences() {
        return preferences;
    }

    // ── Server URL ────────────────────────────────────────────────────────────

    public String getServerBaseUrl() {
        return preferences.getString("server_base_url", "http://10.0.2.2:8080/");
    }

    public void setServerBaseUrl(String url) {
        HttpUrl parsed = HttpUrl.parse(url);
        if (!ServerAddress.isAllowed(parsed) || parsed.query() != null || parsed.fragment() != null) {
            throw new IllegalArgumentException("Enter an HTTPS server URL or a local LAN HTTP address without credentials.");
        }
        if (!url.endsWith("/")) {
            url += "/";
        }
        if (!url.equals(getServerBaseUrl())) {
            setAuthCredentials("", "", java.util.Collections.emptyList());
            preferences.edit().putString("server_base_url", url).apply();
            setFloors(new ArrayList<>());
        }
    }

    // ── Demo / Real Mode ──────────────────────────────────────────────────────

    /** Returns true when Demo Mode is active (default). */
    public boolean isDemoMode() {
        return preferences.getBoolean("demo_mode_enabled", true);
    }

    /**
     * Switches Demo/Real mode and notifies all registered listeners so that
     * ViewModels can clear stale data and reload from the appropriate source.
     */
    public void setDemoMode(boolean enabled) {
        if (isDemoMode() == enabled) return;
        preferences.edit().putBoolean("demo_mode_enabled", enabled).apply();
        setFloors(new ArrayList<>());
        if (!enabled) SurveyUploadJob.schedule(this);
        for (Runnable r : new ArrayList<>(modeChangeListeners)) {
            r.run();
        }
    }

    /** Register a callback that fires every time the mode changes. */
    public void addModeChangeListener(Runnable listener) {
        if (!modeChangeListeners.contains(listener)) {
            modeChangeListeners.add(listener);
        }
    }

    /** Unregister a previously registered mode-change callback. */
    public void removeModeChangeListener(Runnable listener) {
        modeChangeListeners.remove(listener);
    }

    // ── Optional Auth Credentials (Surveyor / Admin) ──────────────────────────

    public String getAuthUsername() {
        return authUsername;
    }

    public String getAuthPassword() {
        return authPassword;
    }

    public List<String> getAuthRoles() { return authRoles; }

    public boolean canUploadSurveys() {
        return !isDemoMode() && !isOfflinePositioning() && !authUsername.isEmpty() && !authPassword.isEmpty()
                && (authRoles.contains("ROLE_ADMIN") || authRoles.contains("ROLE_SURVEYOR"));
    }

    public void setAuthCredentials(String username, String password, List<String> roles) {
        authUsername = username;
        authPassword = password;
        authRoles = java.util.Collections.unmodifiableList(new ArrayList<>(roles));
        if (canUploadSurveys()) SurveyUploadJob.schedule(this);
    }
}
