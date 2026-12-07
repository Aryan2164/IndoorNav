package com.indoornav.ui;

import android.content.SharedPreferences;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.indoornav.IndoorNavApp;
import com.indoornav.R;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class MainActivityPositioningTest {
    @Test public void offlineScanFailureSurvivesReturningToHome() {
        IndoorNavApp app = (IndoorNavApp) InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        SharedPreferences prefs = app.getPreferences();
        boolean previousOffline = app.isOfflinePositioning();
        boolean previousDemo = app.isDemoMode();
        prefs.edit().putBoolean("offline_positioning", true).putBoolean("demo_mode_enabled", true).apply();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> activity.findViewById(R.id.btnRefreshPosition).performClick());
            assertError(scenario);
            scenario.moveToState(Lifecycle.State.CREATED);
            scenario.moveToState(Lifecycle.State.RESUMED);
            assertError(scenario);
        } finally {
            prefs.edit().putBoolean("offline_positioning", previousOffline)
                    .putBoolean("demo_mode_enabled", previousDemo).apply();
        }
    }

    private void assertError(ActivityScenario<MainActivity> scenario) {
        scenario.onActivity(activity -> {
            TextView details = activity.findViewById(R.id.tvCoordinates);
            assertEquals("Select Real Mode for offline hardware positioning.", details.getText().toString());
        });
    }
}
