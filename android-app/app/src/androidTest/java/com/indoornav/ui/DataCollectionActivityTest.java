package com.indoornav.ui;

import android.view.View;

import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.indoornav.R;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class DataCollectionActivityTest {
    @Test public void launchInflatesSurveyControlsWithRecyclerViewParent() {
        try (ActivityScenario<DataCollectionActivity> scenario = ActivityScenario.launch(DataCollectionActivity.class)) {
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            scenario.onActivity(activity -> {
                RecyclerView list = activity.findViewById(R.id.rvWifiScans);
                assertTrue(list.getLayoutManager() instanceof LinearLayoutManager);
                assertTrue(list.getAdapter() instanceof ConcatAdapter);
                View spinner = list.findViewById(R.id.spinnerRefPoints);
                assertNotNull(spinner);
                assertTrue(spinner.isShown());
            });
        }
    }
}
