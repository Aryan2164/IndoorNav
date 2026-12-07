package com.indoornav.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.indoornav.IndoorNavApp;
import com.indoornav.data.remote.ApiClient;
import com.indoornav.data.local.OfflineFloorStore;
import android.os.Handler;
import android.os.Looper;
import com.indoornav.model.Room;
import com.indoornav.model.Floor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import java.util.ArrayList;
import java.util.List;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SearchViewModel extends AndroidViewModel {

    private final MutableLiveData<List<Room>> allRooms     = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Room>> filteredRooms = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean>    isLoading     = new MutableLiveData<>(false);
    private final MutableLiveData<String>     errorMessage  = new MutableLiveData<>();

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private int requestRevision;

    private String currentCategoryFilter = "ALL";
    private String currentSearchQuery    = "";

    public SearchViewModel(@NonNull Application application) {
        super(application);
        loadRooms();
    }

    public LiveData<List<Room>>  getFilteredRooms() { return filteredRooms; }
    public LiveData<Boolean>     getIsLoading()     { return isLoading; }
    public LiveData<String>      getErrorMessage()  { return errorMessage; }

    public void loadRooms() {
        IndoorNavApp app = IndoorNavApp.getInstance();
        int revision = ++requestRevision;
        errorMessage.setValue(null);
        Floor floor = app.getSelectedFloor();
        allRooms.setValue(new ArrayList<>());
        applyFilters();
        if (floor == null) {
            errorMessage.setValue("Select a floor to search.");
            return;
        }
        isLoading.setValue(true);

        if (app.isOfflinePositioning()) {
            OfflineFloorStore store = new OfflineFloorStore(app.getFilesDir(), app.getServerBaseUrl());
            boolean demo = app.isDemoMode();
            worker.execute(() -> {
                try {
                    OfflineFloorStore.Data data = store.load(floor.getBuildingId(), floor.getId(), demo);
                    main.post(() -> {
                        if (revision != requestRevision) return;
                        isLoading.setValue(false);
                        if (data == null) {
                            handleUnavailable("Download offline floor data in Admin.");
                        } else {
                            allRooms.setValue(data.rooms);
                            applyFilters();
                        }
                    });
                } catch (IOException error) {
                    main.post(() -> {
                        if (revision != requestRevision) return;
                        isLoading.setValue(false);
                        handleUnavailable("Offline floor data is invalid. Download it again.");
                    });
                }
            });
            return;
        }

        ApiClient.getApiService().getRoomsByFloor(floor.getId(), app.isDemoMode()).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<Room>> call, Response<List<Room>> response) {
                if (floor != app.getSelectedFloor()) return;
                isLoading.setValue(false);
                if (response.isSuccessful() && response.body() != null) {
                    allRooms.setValue(response.body());
                    applyFilters();
                } else {
                    handleUnavailable("HTTP " + response.code());
                }
            }

            @Override
            public void onFailure(Call<List<Room>> call, Throwable t) {
                if (floor != app.getSelectedFloor()) return;
                isLoading.setValue(false);
                handleUnavailable(t.getMessage());
            }
        });
    }

    public void filterByQuery(String query) {
        this.currentSearchQuery = query != null ? query : "";
        applyFilters();
    }

    public void filterByCategory(String category) {
        this.currentCategoryFilter = category != null ? category : "ALL";
        applyFilters();
    }

    private void applyFilters() {
        List<Room> source = allRooms.getValue() != null ? allRooms.getValue() : new ArrayList<>();
        filteredRooms.setValue(OfflineFloorStore.filterRooms(source, currentSearchQuery, currentCategoryFilter));
    }

    @Override protected void onCleared() {
        requestRevision++;
        worker.shutdownNow();
        super.onCleared();
    }

    private void handleUnavailable(String reason) {
        errorMessage.setValue("Cannot load rooms: " + reason);
        allRooms.setValue(new ArrayList<>());
        applyFilters();
    }
}
