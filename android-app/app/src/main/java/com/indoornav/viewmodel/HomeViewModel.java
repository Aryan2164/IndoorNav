package com.indoornav.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.indoornav.IndoorNavApp;
import com.google.gson.reflect.TypeToken;
import com.indoornav.data.local.SelectionCache;
import com.indoornav.data.remote.ApiClient;
import com.indoornav.model.Building;
import com.indoornav.model.Floor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class HomeViewModel extends AndroidViewModel {
    private final MutableLiveData<List<Building>> buildings = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final IndoorNavApp app = IndoorNavApp.getInstance();
    private Call<List<Building>> buildingCall;
    private Call<List<Floor>> floorCall;
    private Long currentBuilding;

    public boolean isOfflinePositioning() {
        return app.isOfflinePositioning();
    }

    public void setOfflinePositioning(boolean offline) {
        app.setOfflinePositioning(offline);
        loadBuildings();
    }

    public HomeViewModel(@NonNull Application application) {
        super(application);
        loadBuildings();
    }

    public LiveData<List<Building>> getBuildings() { return buildings; }
    public LiveData<String> getErrorMessage() { return errorMessage; }

    public void selectBuilding(Building building) {
        if (Objects.equals(currentBuilding, building.getId()) && (floorCall != null || isOfflinePositioning())) return;
        if (floorCall != null) floorCall.cancel();
        currentBuilding = building.getId();
        app.setFloors(Collections.emptyList());
        SelectionCache cache = new SelectionCache(app.getPreferences(), app.getServerBaseUrl(), app.isDemoMode());
        String cacheKey = "floors:" + currentBuilding;
        if (isOfflinePositioning()) {
            app.setFloors(cache.read(cacheKey, new TypeToken<List<Floor>>() {}.getType()));
            return;
        }
        floorCall = ApiClient.getApiService().getFloorsByBuilding(currentBuilding, app.isDemoMode());
        floorCall.enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<Floor>> call, Response<List<Floor>> response) {
                if (call != floorCall || call.isCanceled()) return;
                if (response.isSuccessful() && response.body() != null) {
                    cache.write(cacheKey, response.body());
                    app.setFloors(response.body());
                    if (response.body().isEmpty()) errorMessage.setValue("This building has no configured floors.");
                } else {
                    onFailure(call, new IllegalStateException("HTTP " + response.code()));
                }
            }

            @Override
            public void onFailure(Call<List<Floor>> call, Throwable error) {
                if (call == floorCall && !call.isCanceled()) {
                    floorCall = null;
                    List<Floor> saved = cache.read(cacheKey, new TypeToken<List<Floor>>() {}.getType());
                    app.setFloors(saved);
                    errorMessage.setValue(saved.isEmpty() ? "Unable to load floors: " + error.getMessage()
                            : "Offline ? using the floor list from the last successful sync.");
                }
            }
        });
    }

    public void loadBuildings() {
        if (buildingCall != null) buildingCall.cancel();
        if (floorCall != null) floorCall.cancel();
        buildingCall = null;
        floorCall = null;
        currentBuilding = null;
        app.setFloors(Collections.emptyList());
        buildings.setValue(Collections.emptyList());
        SelectionCache cache = new SelectionCache(app.getPreferences(), app.getServerBaseUrl(), app.isDemoMode());
        if (isOfflinePositioning()) {
            buildings.setValue(cache.read("buildings", new TypeToken<List<Building>>() {}.getType()));
            return;
        }
        buildingCall = ApiClient.getApiService().getBuildings(app.isDemoMode());
        buildingCall.enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<Building>> call, Response<List<Building>> response) {
                if (call != buildingCall || call.isCanceled()) return;
                if (response.isSuccessful() && response.body() != null) {
                    cache.write("buildings", response.body());
                    buildings.setValue(response.body());
                    if (response.body().isEmpty()) errorMessage.setValue("No buildings are configured for this mode.");
                } else {
                    onFailure(call, new IllegalStateException("HTTP " + response.code()));
                }
            }

            @Override
            public void onFailure(Call<List<Building>> call, Throwable error) {
                if (call == buildingCall && !call.isCanceled()) {
                    List<Building> saved = cache.read("buildings", new TypeToken<List<Building>>() {}.getType());
                    buildings.setValue(saved);
                    errorMessage.setValue(saved.isEmpty() ? "Unable to load buildings: " + error.getMessage()
                            : "Offline ? using the building list from the last successful sync.");
                }
            }
        });
    }

    @Override
    protected void onCleared() {
        if (buildingCall != null) buildingCall.cancel();
        if (floorCall != null) floorCall.cancel();
    }
}
