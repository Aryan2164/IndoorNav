package com.indoornav.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.indoornav.R;
import com.indoornav.IndoorNavApp;
import com.indoornav.model.Floor;
import com.indoornav.model.PositionPrediction;
import com.indoornav.map.IndoorMapView;
import com.indoornav.model.Room;
import com.indoornav.util.Constants;
import com.indoornav.viewmodel.MapViewModel;

import java.util.List;

public class MapActivity extends AppCompatActivity {

    private MapViewModel viewModel;
    private IndoorMapView mapView;
    private Spinner spinnerFloor;
    private FloatingActionButton fabToggleGraph, fabMyPosition, fabSearch;
    private MaterialCardView cardSelectedRoom;
    private TextView tvRoomNumber, tvRoomType, tvRoomName, tvRoomDesc;
    private Button btnNavigateToSelected;

    private boolean isGraphShown = false;
    private Room selectedRoom = null;
    private final IndoorNavApp app = IndoorNavApp.getInstance();
    private final Runnable expireMarker = () -> mapView.clearUserPosition();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);

        viewModel = new ViewModelProvider(this).get(MapViewModel.class);

        initViews();
        setupListeners();
        observeViewModel();

    }

    private void initViews() {
        mapView = findViewById(R.id.indoorMapView);
        spinnerFloor = findViewById(R.id.spinnerMapFloor);
        fabToggleGraph = findViewById(R.id.fabToggleGraph);
        fabMyPosition = findViewById(R.id.fabMyPosition);
        fabSearch = findViewById(R.id.fabSearch);
        cardSelectedRoom = findViewById(R.id.cardSelectedRoom);
        tvRoomNumber = findViewById(R.id.tvSelectedRoomNumber);
        tvRoomType = findViewById(R.id.tvSelectedRoomType);
        tvRoomName = findViewById(R.id.tvSelectedRoomName);
        tvRoomDesc = findViewById(R.id.tvSelectedRoomDesc);
        btnNavigateToSelected = findViewById(R.id.btnNavigateToSelected);

    }

    private void setupListeners() {
        fabToggleGraph.setOnClickListener(v -> {
            isGraphShown = !isGraphShown;
            mapView.setShowNavigationGraph(isGraphShown);
            Toast.makeText(this, isGraphShown ? "Walkable corridor graph shown" : "Walkable graph hidden", Toast.LENGTH_SHORT).show();
        });

        fabMyPosition.setOnClickListener(v -> renderPosition());
        findViewById(R.id.btnFitFloorMap).setOnClickListener(v -> mapView.resetToFit());
        spinnerFloor.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int index, long id) {
                Floor floor = (Floor) parent.getItemAtPosition(index);
                if (app.getFloors().contains(floor)) app.selectFloor(floor);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        fabSearch.setOnClickListener(v -> {
            startActivity(new Intent(this, SearchActivity.class));
        });

        mapView.setOnMapClickListener(new IndoorMapView.OnMapClickListener() {
            @Override
            public void onMapClick(float meterX, float meterY) {
                cardSelectedRoom.setVisibility(View.GONE);
                selectedRoom = null;
            }

            @Override
            public void onRoomSelected(Room room) {
                selectedRoom = room;
                cardSelectedRoom.setVisibility(View.VISIBLE);
                tvRoomNumber.setText(room.getRoomNumber());
                tvRoomType.setText(room.getRoomType());
                tvRoomName.setText(room.getRoomName());
                tvRoomDesc.setText(room.getDescription() != null ? room.getDescription() : "");
                mapView.setDestinationPosition(room.getCenterX(), room.getCenterY());
            }
        });

        btnNavigateToSelected.setOnClickListener(v -> {
            if (selectedRoom != null) {
                Intent intent = new Intent(this, NavigationActivity.class);
                intent.putExtra(Constants.EXTRA_DESTINATION_ROOM_ID, selectedRoom.getId());
                intent.putExtra(Constants.EXTRA_DESTINATION_NAME, selectedRoom.getRoomName());
                startActivity(intent);
            }
        });
    }

    private void renderPosition() {
        mapView.removeCallbacks(expireMarker);
        PositionPrediction prediction = app.getFreshPosition();
        if (prediction == null) {
            mapView.clearUserPosition();
        } else {
            mapView.setUserPosition(prediction.getEstimatedX(), prediction.getEstimatedY(), 2.5f);
            mapView.postDelayed(expireMarker, app.getFreshPositionRemainingMillis());
        }
    }

    @Override protected void onStop() {
        mapView.removeCallbacks(expireMarker);
        super.onStop();
    }

    @Override protected void onStart() {
        super.onStart();
        renderPosition();
    }

    private void observeViewModel() {
        viewModel.getOfflineFloor().observe(this, floor -> {
            if (floor != null) mapView.setMapDimensions(floor.getWidthMeters(), floor.getHeightMeters());
        });
        viewModel.getMapImage().observe(this, image ->
                mapView.setFloorBackground(image, !app.isOfflinePositioning() || app.isDemoMode()));
        app.observeSelectedFloor().observe(this, floor -> {
            List<Floor> floors = app.getFloors();
            if (!(spinnerFloor.getAdapter() instanceof ArrayAdapter) || spinnerFloor.getCount() != floors.size()
                    || !floors.contains(spinnerFloor.getSelectedItem())) {
                ArrayAdapter<Floor> adapter = new ArrayAdapter<>(this, R.layout.spinner_selection, floors);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerFloor.setAdapter(adapter);
            }
            if (floor != null) spinnerFloor.setSelection(floors.indexOf(floor));
            selectedRoom = null;
            cardSelectedRoom.setVisibility(View.GONE);
            mapView.clearRoute();
            if (floor != null) mapView.setMapDimensions(floor.getWidthMeters(), floor.getHeightMeters());
            viewModel.loadFloorData(floor);
            renderPosition();
        });
        viewModel.getStatusMessage().observe(this, message -> {
            if (message != null) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
        viewModel.getRooms().observe(this, rooms -> {
            mapView.setRooms(rooms);
        });

        viewModel.getNodes().observe(this, nodes -> {
            mapView.setNavigationGraph(nodes, viewModel.getEdges().getValue());
        });

        viewModel.getEdges().observe(this, edges -> {
            mapView.setNavigationGraph(viewModel.getNodes().getValue(), edges);
        });
    }
}
