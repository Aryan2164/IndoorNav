package com.indoornav.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.indoornav.IndoorNavApp;
import com.indoornav.data.local.OfflineFloorStore;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.indoornav.data.remote.ApiClient;
import com.indoornav.model.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.*;

public class MapViewModel extends AndroidViewModel {

    private final MutableLiveData<List<Room>> rooms = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<NavigationNode>> nodes = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<NavigationEdge>> edges = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<PositionPrediction> currentPosition = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> statusMessage = new MutableLiveData<>();

    private final MutableLiveData<Floor> offlineFloor = new MutableLiveData<>();
    private final MutableLiveData<Bitmap> mapImage = new MutableLiveData<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int requestRevision;

    public LiveData<Floor> getOfflineFloor() { return offlineFloor; }
    public LiveData<Bitmap> getMapImage() { return mapImage; }

    public MapViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<List<Room>> getRooms() { return rooms; }
    public LiveData<List<NavigationNode>> getNodes() { return nodes; }
    public LiveData<List<NavigationEdge>> getEdges() { return edges; }
    public LiveData<PositionPrediction> getCurrentPosition() { return currentPosition; }
    public LiveData<Boolean> getIsLoading() { return isLoading; }
    public LiveData<String> getStatusMessage() { return statusMessage; }

    public void loadFloorData(Floor floor) {
        int revision = ++requestRevision;
        offlineFloor.setValue(null);
        mapImage.setValue(null);
        rooms.setValue(Collections.emptyList());
        nodes.setValue(Collections.emptyList());
        edges.setValue(Collections.emptyList());
        statusMessage.setValue(null);
        if (floor == null) {
            isLoading.setValue(false);
            return;
        }
        Long floorId = floor.getId();
        isLoading.setValue(true);
        IndoorNavApp app = IndoorNavApp.getInstance();
        boolean isDemo = app.isDemoMode();
        if (app.isOfflinePositioning()) {
            OfflineFloorStore store = new OfflineFloorStore(app.getFilesDir(), app.getServerBaseUrl());
            worker.execute(() -> loadOffline(store, floor, isDemo, revision));
            return;
        }

        // Load rooms
        ApiClient.getApiService().getRoomsByFloor(floorId, isDemo).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<Room>> call, Response<List<Room>> response) {
                if (floor != IndoorNavApp.getInstance().getSelectedFloor()) return;
                isLoading.setValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    rooms.setValue(response.body());
                } else {
                    handleRoomsUnavailable("HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call<List<Room>> call, Throwable t) {
                if (floor != IndoorNavApp.getInstance().getSelectedFloor()) return;
                isLoading.setValue(false);
                handleRoomsUnavailable(t.getMessage());
            }
        });

        // Load graph
        ApiClient.getApiService().getNavigationGraph(floorId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (floor != IndoorNavApp.getInstance().getSelectedFloor()) return;
                if (response.isSuccessful() && response.body() != null) {
                    parseGraph(response.body());
                } else {
                    handleGraphUnavailable("HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                if (floor == IndoorNavApp.getInstance().getSelectedFloor()) handleGraphUnavailable(t.getMessage());
            }
        });
    }

    private void loadOffline(OfflineFloorStore store, Floor floor, boolean demo, int revision) {
        try {
            OfflineFloorStore.Data data = store.load(floor.getBuildingId(), floor.getId(), demo);
            Bitmap image = null;
            if (data != null && data.mapImageBase64 != null) {
                byte[] bytes = Base64.getDecoder().decode(data.mapImageBase64);
                image = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (image == null) throw new IOException("Invalid saved map image.");
            }
            Bitmap savedImage = image;
            main.post(() -> {
                if (revision != requestRevision) return;
                if (data == null) {
                    statusMessage.setValue("Download offline floor data in Admin before opening this floor.");
                } else {
                    offlineFloor.setValue(data.floor);
                    mapImage.setValue(savedImage);
                    nodes.setValue(data.graph.nodes);
                    edges.setValue(data.graph.edges);
                    rooms.setValue(data.rooms);
                }
                isLoading.setValue(false);
            });
        } catch (IOException | IllegalArgumentException error) {
            main.post(() -> {
                if (revision != requestRevision) return;
                statusMessage.setValue("Offline floor data is invalid. Download it again.");
                isLoading.setValue(false);
            });
        }
    }

    @Override protected void onCleared() {
        requestRevision++;
        worker.shutdownNow();
        super.onCleared();
    }

    public void updatePositionFromPrediction(PositionPrediction prediction) {
        currentPosition.setValue(prediction);
    }

    private void handleRoomsUnavailable(String reason) {
        statusMessage.setValue("Cannot load rooms: " + reason);
        rooms.setValue(Collections.emptyList());
    }

    private void handleGraphUnavailable(String reason) {
        statusMessage.setValue("Cannot load navigation graph: " + reason);
        nodes.setValue(Collections.emptyList());
        edges.setValue(Collections.emptyList());
    }

    private void parseGraph(Map<String, Object> body) {
        try {
            List<Map<String, Object>> rawNodes = (List<Map<String, Object>>) body.get("nodes");
            List<Map<String, Object>> rawEdges = (List<Map<String, Object>>) body.get("edges");

            List<NavigationNode> parsedNodes = new ArrayList<>();
            if (rawNodes != null) {
                for (Map<String, Object> m : rawNodes) {
                    Long id    = ((Number) m.get("id")).longValue();
                    String code = (String) m.get("nodeCode");
                    String type = (String) m.get("nodeType");
                    double x   = ((Number) m.get("x")).doubleValue();
                    double y   = ((Number) m.get("y")).doubleValue();
                    String label = (String) m.get("label");
                    Long roomId  = m.get("associatedRoomId") != null
                            ? ((Number) m.get("associatedRoomId")).longValue() : null;
                    parsedNodes.add(new NavigationNode(id, code, type, x, y, label, roomId));
                }
            }

            List<NavigationEdge> parsedEdges = new ArrayList<>();
            if (rawEdges != null) {
                for (Map<String, Object> m : rawEdges) {
                    Long id  = ((Number) m.get("id")).longValue();
                    Long src = ((Number) m.get("sourceNodeId")).longValue();
                    Long tgt = ((Number) m.get("targetNodeId")).longValue();
                    double dist = ((Number) m.get("distanceMeters")).doubleValue();
                    boolean bi  = (Boolean) m.getOrDefault("bidirectional", true);
                    boolean acc = (Boolean) m.getOrDefault("accessible", true);
                    parsedEdges.add(new NavigationEdge(id, src, tgt, dist, bi, acc));
                }
            }

            nodes.setValue(parsedNodes);
            edges.setValue(parsedEdges);
        } catch (Exception e) {
            handleGraphUnavailable("Parse error: " + e.getMessage());
        }
    }

}
