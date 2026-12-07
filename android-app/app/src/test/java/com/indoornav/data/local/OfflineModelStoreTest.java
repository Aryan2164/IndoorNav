package com.indoornav.data.local;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class OfflineModelStoreTest {
    private static final String FIRST = "0123456789abcdef0123456789abcdef";
    private static final String SECOND = "fedcba9876543210fedcba9876543210";
    private static final String SERVER = "http://192.168.1.105:8080/";

    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    @Test public void reloadsSavedModelAndReplacesOnlyAfterValidation() throws Exception {
        OfflineModelStore store = new OfflineModelStore(folder.getRoot(), SERVER);
        assertNull(store.load(3, 4, false));
        assertEquals(FIRST, store.save(3, 4, false, bytes(model(3, 4, "real", FIRST))));
        OfflineModelStore reopened = new OfflineModelStore(folder.getRoot(), SERVER);
        assertEquals(FIRST, reopened.load(3, 4, false).get("model_version").getAsString());
        assertEquals(1, reopened.load(3, 4, false).getAsJsonArray("training_vectors").size());
        assertEquals(SECOND, reopened.save(3, 4, false, bytes(model(3, 4, "real", SECOND))));
        assertEquals(SECOND, store.load(3, 4, false).get("model_version").getAsString());
    }

    @Test public void isolatesServersBuildingsFloorsAndMode() throws Exception {
        OfflineModelStore store = new OfflineModelStore(folder.getRoot(), SERVER);
        store.save(3, 4, false, bytes(model(3, 4, "real", FIRST)));
        assertNull(store.load(2, 4, false));
        assertNull(store.load(3, 5, false));
        assertNull(store.load(3, 4, true));
        assertNull(new OfflineModelStore(folder.getRoot(), "http://192.168.1.106:8080/").load(3, 4, false));
        store.save(3, 4, true, bytes(model(3, 4, "demo", SECOND)));
        assertEquals(FIRST, store.load(3, 4, false).get("model_version").getAsString());
        assertEquals(SECOND, store.load(3, 4, true).get("model_version").getAsString());
    }

    @Test public void invalidOrInterruptedDownloadPreservesPreviousModel() throws Exception {
        OfflineModelStore store = new OfflineModelStore(folder.getRoot(), SERVER);
        store.save(3, 4, false, bytes(model(3, 4, "real", FIRST)));
        String next = model(3, 4, "real", SECOND);
        for (String bad : new String[]{"{", next + "{}", next.replace("schema_version\":1", "schema_version\":2"),
                next.replace(SECOND, "bad-version"), next.replace("[[ -45, -55 ]]", "[[-45]]"), next.replace("[[ -45, -55 ]]", "{}"),
                next.replace("training_labels\":[11]", "training_labels\":[99]"),
                next.replace("\"weighting\"", "\"missing_weighting\""), model(3, 5, "real", SECOND),
                model(2, 4, "real", SECOND), model(3, 4, "demo", SECOND)}) {
            assertThrows(IOException.class, () -> store.save(3, 4, false, bytes(bad)));
            assertEquals(FIRST, store.load(3, 4, false).get("model_version").getAsString());
        }
        InputStream interrupted = new InputStream() {
            private int reads;
            @Override public int read() throws IOException {
                if (reads++ == 0) return '{';
                throw new IOException("Disconnected");
            }
        };
        assertThrows(IOException.class, () -> store.save(3, 4, false, interrupted));
        assertEquals(FIRST, store.load(3, 4, false).get("model_version").getAsString());
    }

    private static InputStream bytes(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    static String model(long building, long floor, String mode, String version) {
        return """
                {"schema_version":1,"model_version":"%s","building_id":%d,"floor_id":%d,"mode":"%s",
                 "k_neighbors":1,"bssids":["00:00:00:00:00:01","00:00:00:00:00:02"],
                 "training_vectors":[[ -45, -55 ]],"training_labels":[11],
                 "reference_points":[{"id":11,"x":1,"y":2,"point_code":"P11"}],
                 "preprocessing":{"missing_rssi":-100,"rssi_range":[-120,0],"bssid_format":"six_colon_separated_hex_octets",
                    "bssid_normalization":"strip_lowercase","duplicate_bssid":"strongest_rssi","unknown_bssid":"ignore",
                    "feature_dtype":"float32","query_dtype":"float32","minimum_matched_aps":%d},
                 "distance":{"metric":"euclidean","parameters":{}},
                 "search":{"algorithm":"brute","leaf_size":30,"sklearn_version":"1.9.1","numpy_version":"2.3.3",
                    "equal_distance_policy":"native_search_order_no_secondary_row_sort","implementation":"numpy_argpartition"},
                 "weighting":{"method":"inverse_distance","zero_distance":"only_exact_matches_equal_weight",
                    "class_vote":"sum_unnormalized_weights","class_tie_break":"lowest_numeric_label",
                    "coordinates":"normalized_weighted_centroid","rounding":"python_round","coordinate_decimals":2,"neighbor_decimals":3},
                 "confidence":{"formula":"fixture","signal_weight":0.7,"overlap_weight":0.3,"distance_scale":30,
                    "low_below":0.4,"low_if_matched_aps_below":2,"decimals":3,"clamp":[0,1]}}
                """.formatted(version, building, floor, mode, mode.equals("real") ? 2 : 1);
    }
}
