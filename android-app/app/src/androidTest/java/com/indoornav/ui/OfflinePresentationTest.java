package com.indoornav.ui;

import android.view.View;
import android.view.ViewGroup;
import android.view.inspector.WindowInspector;
import android.widget.ListView;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.filters.SdkSuppress;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import android.os.SystemClock;
import android.widget.EditText;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.indoornav.IndoorNavApp;
import com.indoornav.R;
import com.indoornav.data.local.OfflineFloorStore;
import com.indoornav.model.Building;
import com.indoornav.model.Floor;
import com.indoornav.model.NavigationEdge;
import com.indoornav.model.NavigationNode;
import com.indoornav.model.Room;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class OfflinePresentationTest {
    @SdkSuppress(minSdkVersion = 29)
    @Test public void opensMapAndRoutesFromSearchWithoutServerOrPosition() throws Exception {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        IndoorNavApp app = (IndoorNavApp) instrumentation.getTargetContext().getApplicationContext();
        String previousServer = app.getServerBaseUrl();
        boolean previousOffline = app.isOfflinePositioning();
        List<Floor> previousFloors = app.getFloors();
        Floor previousFloor = app.getSelectedFloor();
        String fixtureServer = "https://presentation-example.invalid/";
        var floor = new Floor(9804L, 9803L, 1, "Presentation floor", 14, 6);
        var data = new OfflineFloorStore.Data();
        data.building = new Building(9803L, "Presentation building", "", "", 1);
        data.floor = floor;
        data.demo = app.isDemoMode();
        data.modelVersion = "a".repeat(32);
        data.downloadedAt = System.currentTimeMillis();
        data.rooms = List.of(
                new Room(1L, 9804L, "A", "Alpha Start", "LAB", 2, 2, 2, 2, 2, 2, ""),
                new Room(2L, 9804L, "B", "Beta Destination", "LAB", 9, 2, 2, 2, 9, 2, ""));
        data.referencePoints = List.of();
        data.graph = new OfflineFloorStore.Graph();
        data.graph.floorId = 9804L;
        data.graph.nodes = List.of(new NavigationNode(1L, "A", "ROOM_DOOR", 2, 2, "Alpha entrance", 1L),
                new NavigationNode(2L, "B", "ROOM_DOOR", 9, 2, "Beta entrance", 2L));
        data.graph.edges = List.of(new NavigationEdge(1L, 1L, 2L, 7, true, true));
        new OfflineFloorStore(app.getFilesDir(), fixtureServer).save(9803, 9804, data.demo, data);

        instrumentation.runOnMainSync(() -> {
            app.setOfflinePositioning(true);
            app.setServerBaseUrl(fixtureServer);
            app.setFloors(List.of(floor));
            app.setPosition(null);
        });
        try {
            try (var map = ActivityScenario.launch(MapActivity.class)) {
                map.onActivity(activity -> assertTrue(activity.findViewById(R.id.indoorMapView).isShown()));
            }
            try (var search = ActivityScenario.launch(SearchActivity.class)) {
                search.onActivity(activity -> ((EditText) activity.findViewById(R.id.etSearchRoom)).setText("Beta"));
                awaitOnMain("filtered search row", () -> {
                    var resumed = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED);
                    for (var activity : resumed) {
                        if (!(activity instanceof SearchActivity)) continue;
                        RecyclerView list = activity.findViewById(R.id.rvRooms);
                        var holder = list.findViewHolderForAdapterPosition(0);
                        if (list.getAdapter().getItemCount() != 1 || holder == null) return false;
                        TextView name = holder.itemView.findViewById(R.id.itemRoomName);
                        assertEquals("Beta Destination", name.getText().toString());
                        return holder.itemView.findViewById(R.id.itemBtnNavigate).performClick();
                    }
                    return false;
                });
                awaitOnMain("starting room picker", () -> {
                    for (View window : WindowInspector.getGlobalWindowViews()) {
                        ListView choices = findList(window);
                        if (choices == null || choices.getCount() != 3) continue;
                        if (!choices.getItemAtPosition(1).toString().contains("Alpha Start")) continue;
                        View row = choices.getChildAt(1 - choices.getFirstVisiblePosition());
                        if (row != null) return choices.performItemClick(row, 1, choices.getItemIdAtPosition(1));
                    }
                    return false;
                });
                awaitOnMain("manual offline route", () -> {
                    for (var activity : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)) {
                        if (!(activity instanceof NavigationActivity)) continue;
                        TextView distance = activity.findViewById(R.id.tvRemainingDistance);
                        if (!"7.0 m".contentEquals(distance.getText())) return false;
                        TextView directions = activity.findViewById(R.id.tvTurnInstruction);
                        assertEquals("Start at Alpha entrance", directions.getText().toString());
                        assertFalse(activity.findViewById(R.id.btnStartPdrTracking).isShown());
                        activity.finish();
                        return true;
                    }
                    return false;
                });
            }
        } finally {
            instrumentation.runOnMainSync(() -> {
                app.setServerBaseUrl(previousServer);
                app.setOfflinePositioning(previousOffline);
                app.setFloors(previousFloors);
                app.selectFloor(previousFloor);
            });
        }
    }

    private static void awaitOnMain(String description, BooleanSupplier check) {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        AtomicBoolean passed = new AtomicBoolean();
        long deadline = SystemClock.uptimeMillis() + 20_000;
        do {
            instrumentation.runOnMainSync(() -> passed.set(check.getAsBoolean()));
            if (passed.get()) return;
            SystemClock.sleep(150);
        } while (SystemClock.uptimeMillis() < deadline);
        fail("Unavailable: " + description);
    }

    private static ListView findList(View view) {
        if (view instanceof ListView list) return list;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                ListView list = findList(group.getChildAt(i));
                if (list != null) return list;
            }
        }
        return null;
    }
}