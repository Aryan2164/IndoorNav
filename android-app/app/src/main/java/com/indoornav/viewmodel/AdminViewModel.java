package com.indoornav.viewmodel;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.indoornav.data.remote.ApiClient;
import com.indoornav.IndoorNavApp;
import com.indoornav.model.Floor;
import com.indoornav.data.local.OfflineModelStore;
import com.indoornav.data.local.OfflineFloorStore;
import com.indoornav.data.remote.OfflineFloorDownload;
import com.google.gson.JsonObject;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;
import okhttp3.Credentials;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminViewModel extends AndroidViewModel {

    private final MutableLiveData<Map<String, Object>> mlStatus = new MutableLiveData<>();
    private final MutableLiveData<Map<String, Object>> mlMetrics = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isTraining = new MutableLiveData<>(false);
    private final MutableLiveData<String> actionMessage = new MutableLiveData<>();

    private final MutableLiveData<String> offlineStatus = new MutableLiveData<>();
    private final MutableLiveData<Boolean> downloadingOfflineModel = new MutableLiveData<>(false);
    private final ExecutorService offlineWorker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Call<ResponseBody> offlineDownload;
    private int offlineStatusRevision;
    private boolean cleared;
    private Call<Map<String, Object>> signInCall;
    private final MutableLiveData<Boolean> signingIn = new MutableLiveData<>(false);
    private final MutableLiveData<String> accountStatus = new MutableLiveData<>();
    private boolean floorDownloadPending;
    private final MutableLiveData<String> offlineFloorStatus = new MutableLiveData<>();

    public AdminViewModel(@NonNull Application application) {
        super(application);
        accountStatus.setValue(accountSummary(IndoorNavApp.getInstance()));
        refreshStatus();
    }

    public LiveData<String> getAccountStatus() { return accountStatus; }
    public LiveData<Boolean> getSigningIn() { return signingIn; }

    public void signIn(String username, String password) {
        IndoorNavApp app = IndoorNavApp.getInstance();
        if (signInCall != null || !app.getAuthUsername().isEmpty()) return;
        if (app.isOfflinePositioning()) {
            showSignInError("Switch to Online mode to sign in.");
            return;
        }
        if (username.isEmpty() || password.isEmpty()) {
            showSignInError("Enter your username and password.");
            return;
        }
        String server = app.getServerBaseUrl();
        signInCall = ApiClient.getApiService(server).authenticate(Credentials.basic(username, password));
        accountStatus.setValue("Signing in...");
        signingIn.setValue(true);
        signInCall.enqueue(new Callback<>() {
            @Override public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!finishSignIn(call, server)) return;
                if (!response.isSuccessful()) {
                    if (response.errorBody() != null) response.errorBody().close();
                    showSignInError(signInHttpError(response.code()));
                    return;
                }

                Map<String, Object> account = response.body();
                List<String> roles = authenticatedRoles(account);
                if (roles.isEmpty()) {
                    showSignInError("The server returned an invalid account response.");
                    return;
                }
                app.setAuthCredentials((String) account.get("username"), password, roles);
                accountStatus.setValue(accountSummary(app));
                refreshStatus();
            }

            @Override public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                if (finishSignIn(call, server)) {
                    showSignInError(error instanceof IOException
                            ? "Could not connect to the server. Check the server URL and network."
                            : "The server returned an unreadable account response.");
                }
            }
        });
    }

    private boolean finishSignIn(Call<Map<String, Object>> call, String server) {
        if (cleared || signInCall != call) return false;
        signInCall = null;
        signingIn.setValue(false);
        IndoorNavApp app = IndoorNavApp.getInstance();
        if (!server.equals(app.getServerBaseUrl()) || app.isOfflinePositioning()) {
            showSignInError("Server or positioning mode changed. Try signing in again in Online mode.");
            return false;
        }
        return true;
    }

    public void signOut() {
        IndoorNavApp app = IndoorNavApp.getInstance();
        app.setAuthCredentials("", "", Collections.emptyList());
        accountStatus.setValue(accountSummary(app));
    }

    private void showSignInError(String message) {
        accountStatus.setValue("Not signed in\n" + message);
    }

    private static String accountSummary(IndoorNavApp app) {
        return app.getAuthUsername().isEmpty() ? "Not signed in" : "Signed in as " + app.getAuthUsername()
                + "\nRole: " + String.join(", ", app.getAuthRoles());
    }

    static List<String> authenticatedRoles(Map<String, Object> account) {
        if (account == null || !Boolean.TRUE.equals(account.get("authenticated"))
                || !(account.get("username") instanceof String username) || username.trim().isEmpty()
                || !(account.get("roles") instanceof List<?> entries)) return Collections.emptyList();
        List<String> roles = new ArrayList<>();
        for (Object entry : entries) {
            if (!(entry instanceof String role) || role.trim().isEmpty()) return Collections.emptyList();
            roles.add(role);
        }
        return roles;
    }

    static String signInHttpError(int code) {
        if (code == 401) return "Incorrect username or password.";
        if (code == 403) return "This account is not allowed to sign in.";
        if (code >= 500) return "Sign-in server error (HTTP " + code + "). Try again later.";
        return "Sign-in failed (HTTP " + code + "). Check the server URL.";
    }

    public LiveData<Map<String, Object>> getMlStatus() { return mlStatus; }
    public LiveData<Map<String, Object>> getMlMetrics() { return mlMetrics; }
    public LiveData<Boolean> getIsTraining() { return isTraining; }
    public LiveData<String> getActionMessage() { return actionMessage; }

    public void refreshStatus() {
        Floor floor = IndoorNavApp.getInstance().getSelectedFloor();
        mlStatus.setValue(null);
        mlMetrics.setValue(null);
        if (floor == null || IndoorNavApp.getInstance().isOfflinePositioning()) return;
        ApiClient.getApiService().getMlStatus(floor.getId()).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    mlStatus.setValue(response.body());
                }
            }
            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                Map<String, Object> fallback = new HashMap<>();
                fallback.put("model_loaded", false);
                fallback.put("error", "Cannot connect to server: " + t.getMessage());
                mlStatus.setValue(fallback);
            }
        });

        ApiClient.getApiService().getMlMetrics(floor.getId()).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    mlMetrics.setValue(response.body());
                }
            }
            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {}
        });
    }

    public LiveData<String> getOfflineStatus() { return offlineStatus; }
    public LiveData<Boolean> getDownloadingOfflineModel() { return downloadingOfflineModel; }

    public LiveData<String> getOfflineFloorStatus() { return offlineFloorStatus; }

    public void refreshOfflineFloor() { updateOfflineFloor(false); }
    public void downloadOfflineFloor() { updateOfflineFloor(true); }

    private void updateOfflineFloor(boolean download) {
        IndoorNavApp app = IndoorNavApp.getInstance();
        Floor floor = app.getSelectedFloor();
        if (floorDownloadPending) return;
        if (floor == null) {
            offlineFloorStatus.setValue("Select a floor to view its offline data.");
            return;
        }
        if (download && app.isOfflinePositioning()) {
            offlineFloorStatus.setValue("Switch to Online mode to download floor data.");
            return;
        }
        if (download) {
            floorDownloadPending = true;
            offlineFloorStatus.setValue("Downloading floor data…");
        }
        String server = app.getServerBaseUrl();
        boolean demo = app.isDemoMode();
        offlineWorker.execute(() -> {
            String status = "";
            if (download) {
                try {
                    OfflineFloorDownload.download(app.getFilesDir(), server, floor, demo, ApiClient.getApiService(server));
                } catch (IOException | RuntimeException error) {
                    status = "Floor download failed. " + error.getMessage() + "\n";
                }
            }
            try {
                OfflineFloorStore.Data data = new OfflineFloorStore(app.getFilesDir(), server)
                        .load(floor.getBuildingId(), floor.getId(), demo);
                status += data == null ? "Floor data not downloaded." : "Floor data saved "
                        + java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(data.downloadedAt))
                        + " · Model " + data.modelVersion
                        + (data.hasWalkableGraph() ? "" : "\nNavigation data is incomplete.");
            } catch (IOException error) {
                status += "Saved floor data is invalid. Download it again.";
            }
            String message = status;
            main.post(() -> {
                if (cleared) return;
                if (download) floorDownloadPending = false;
                if (floor == app.getSelectedFloor() && demo == app.isDemoMode() && server.equals(app.getServerBaseUrl())) {
                    if (download || !floorDownloadPending) offlineFloorStatus.setValue(message);
                } else if (download) {
                    refreshOfflineFloor();
                }
            });
        });
    }

    public void refreshOfflineModel() {
        int revision = ++offlineStatusRevision;
        IndoorNavApp app = IndoorNavApp.getInstance();
        Floor floor = app.getSelectedFloor();
        if (floor == null) {
            offlineStatus.setValue("Select a floor to view its offline model.");
            return;
        }
        if (offlineDownload != null) return;
        String server = app.getServerBaseUrl();
        boolean demo = app.isDemoMode();
        offlineWorker.execute(() -> {
            String status = savedOfflineStatus(new OfflineModelStore(app.getFilesDir(), server), floor, demo);
            main.post(() -> {
                if (!cleared && revision == offlineStatusRevision && floor == app.getSelectedFloor()
                        && server.equals(app.getServerBaseUrl()) && demo == app.isDemoMode()) {
                    offlineStatus.setValue(status);
                }
            });
        });
    }

    public void downloadOfflineModel() {
        IndoorNavApp app = IndoorNavApp.getInstance();
        Floor floor = app.getSelectedFloor();
        if (floor == null || offlineDownload != null) return;

        String server = app.getServerBaseUrl();
        boolean demo = app.isDemoMode();
        Call<ResponseBody> call = ApiClient.getApiService(server)
                .downloadOfflineModel(floor.getBuildingId(), floor.getId(), demo);
        offlineDownload = call;
        offlineStatusRevision++;
        downloadingOfflineModel.setValue(true);
        offlineStatus.setValue("Downloading...");
        offlineWorker.execute(() -> {
            OfflineModelStore store = new OfflineModelStore(app.getFilesDir(), server);
            String status;
            try {
                Response<ResponseBody> response = call.execute();
                if (response.isSuccessful() && response.body() != null) {
                    try (ResponseBody body = response.body()) {
                        String version = store.save(floor.getBuildingId(), floor.getId(), demo, body.byteStream());
                        status = "Available offline - version " + version;
                    }
                } else {
                    if (response.errorBody() != null) response.errorBody().close();
                    String reason;
                    switch (response.code()) {
                        case 401: reason = "Sign in and try again."; break;
                        case 403: reason = "This account cannot download the model."; break;
                        case 404: reason = "No active model was found for this floor."; break;
                        default: reason = "The server returned HTTP " + response.code() + ".";
                    }
                    status = failureStatus(reason, store, floor, demo);
                }
            } catch (IOException error) {
                status = failureStatus("Check the connection and model file. " + error.getMessage(), store, floor, demo);
            }
            String result = status;
            main.post(() -> {
                if (cleared) return;
                offlineDownload = null;
                downloadingOfflineModel.setValue(false);
                if (floor == app.getSelectedFloor() && server.equals(app.getServerBaseUrl()) && demo == app.isDemoMode()) {
                    offlineStatus.setValue(result);
                } else {
                    refreshOfflineModel();
                }
            });
        });
    }

    private String savedOfflineStatus(OfflineModelStore store, Floor floor, boolean demo) {
        try {
            JsonObject model = store.load(floor.getBuildingId(), floor.getId(), demo);
            return model == null ? "Not downloaded" : "Available offline - version " + model.get("model_version").getAsString();
        } catch (IOException error) {
            return "Saved model unavailable. Download the model again.";
        }
    }

    private String failureStatus(String reason, OfflineModelStore store, Floor floor, boolean demo) {
        return "Download failed. " + reason + "\n" + savedOfflineStatus(store, floor, demo);
    }

    @Override protected void onCleared() {
        cleared = true;
        if (signInCall != null) signInCall.cancel();
        if (offlineDownload != null) offlineDownload.cancel();
        offlineWorker.shutdown();
        super.onCleared();
    }

    public void triggerRetraining() {
        IndoorNavApp app = IndoorNavApp.getInstance();
        Floor floor = app.getSelectedFloor();
        if (floor == null) {
            actionMessage.setValue("Select a floor before training.");
            return;
        }
        isTraining.setValue(true);
        actionMessage.setValue("Triggering ML training on server...");

        Map<String, Object> req = new HashMap<>();
        req.put("floorId", floor.getId());
        req.put("demo", app.isDemoMode());
        req.put("kNeighbors", 3);
        req.put("testSize", 0.2);
        req.put("useDefaultDataset", app.isDemoMode());

        ApiClient.getApiService().trainMlModel(req).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                isTraining.setValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    actionMessage.setValue("Model retrained successfully!");
                    refreshStatus();
                } else {
                    actionMessage.setValue("Retraining failed: Server returned " + response.code());
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                isTraining.setValue(false);
                actionMessage.setValue("Retraining failed: " + t.getMessage());
            }
        });
    }
}
