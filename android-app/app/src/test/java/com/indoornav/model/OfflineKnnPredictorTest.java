package com.indoornav.model;

import com.indoornav.data.local.OfflineModelStore;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class OfflineKnnPredictorTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private static final String WEIGHTED_ROWS = "[[-50,-60,-100],[-54,-60,-100],[-52,-65,-100],[-90,-90,-95]]";

    @Test public void matchesPythonForWeightedAndLowConfidenceScans() throws Exception {
        for (String algorithm : List.of("brute", "kd_tree", "ball_tree", "numpy")) {
            OfflineModelStore store = install(algorithm + "-weighted", WEIGHTED_ROWS, "[2,1,2,3]", 3, algorithm);
            List<WifiScanSample> scans = List.of(sample(" AA:00:00:00:00:03 ", -52, true),
                    sample("aa:00:00:00:00:03", -57, true), sample("aa:00:00:00:00:01", -60, true),
                    sample("aa:00:00:00:00:02", -15, false), sample("aa:00:00:00:00:ff", -20, true));
            PositionPrediction result = OfflineKnnPredictor.predict(store, 3, 4, false, scans);
            assertResult(result, 2, 15.83, 3.17, 0.855, false);
            assertEquals(2, result.getMatchedApsCount());
            assertEquals(3, result.getTotalKnownAps());
            assertEquals(2.0, result.getNearestNeighbors().get(0).get("distance"));
            assertEquals(0.167, result.getNearestNeighbors().get(2).get("weight"));
            assertResult(OfflineKnnPredictor.predict(store, 3, 4, false, scans(-15, -15)),
                    2, 16.67, 3.33, 0.305, true);
        }
    }

    @Test public void exactMatchesUseEqualWeightAndLowestLabelWins() throws Exception {
        OfflineModelStore store = install("brute-exact",
                "[[-50,-60,-100],[-50,-60,-100],[-52,-60,-100],[-90,-90,-95]]", "[2,1,3,3]", 3, "brute");
        PositionPrediction result = OfflineKnnPredictor.predict(store, 3, 4, false, scans(-50, -60));
        assertResult(result, 1, 15, 3, 0.9, false);
        assertEquals(10, result.getReferenceX(), 0);
        assertEquals(0.5, result.getNearestNeighbors().get(0).get("weight"));
        assertEquals(0.0, result.getNearestNeighbors().get(2).get("weight"));
    }

    @Test public void equalDistancesAtCutoffUseDeterministicTrainingRowOrder() throws Exception {
        OfflineModelStore store = install("brute-cutoff",
                "[[-51,-60,-100],[-49,-60,-100],[-50,-61,-100],[-50,-59,-100]]", "[4,3,2,1]", 2, "brute");
        assertResult(OfflineKnnPredictor.predict(store, 3, 4, false, scans(-50, -60)),
                3, 35, 7, 0.877, false);

        // sklearn 1.9.1 visits row 64 first for this fitted KD tree. Java selects row 0.
        String rows = "[" + String.join(",", Collections.nCopies(65, "[-51,-60,-100]")) + "]";
        String labels = "[" + String.join(",", Collections.nCopies(64, "1")) + ",2]";
        store = install("kd_tree-cutoff", rows, labels, 1, "kd_tree");
        assertResult(OfflineKnnPredictor.predict(store, 3, 4, false, scans(-50, -60)),
                1, 10, 2, 0.877, false);
    }

    @Test public void localPathRejectsMissingWrongScopeInvalidAndStaleInputs() throws Exception {
        OfflineModelStore store = install("brute-weighted", WEIGHTED_ROWS, "[2,1,2,3]", 3, "brute");
        List<WifiScanSample> readings = scans(-52, -60);
        // This reserved server name is only a local storage namespace.
        assertResult(OfflineKnnPredictor.predict(store, 3, 4, false, readings),
                2, 15.83, 3.17, 0.855, false);
        for (long[] scope : new long[][]{{2, 4, 0}, {3, 5, 0}, {3, 4, 1}}) {
            assertTrue(assertThrows(IllegalArgumentException.class,
                    () -> OfflineKnnPredictor.predict(store, scope[0], scope[1], scope[2] == 1, readings))
                    .getMessage().contains("No offline model"));
        }
        assertTrue(assertThrows(IllegalArgumentException.class, () -> OfflineKnnPredictor.predict(
                store, 3, 4, false, List.of(sample("aa:00:00:00:00:03", -52, false))))
                .getMessage().contains("No fresh"));
        assertTrue(assertThrows(IllegalArgumentException.class, () -> OfflineKnnPredictor.predict(
                store, 3, 4, false, List.of(readings.get(0)))).getMessage().contains("Insufficient"));
        try (java.util.stream.Stream<Path> files = Files.walk(folder.getRoot().toPath())) {
            Path model = files.filter(Files::isRegularFile).findFirst().orElseThrow();
            Files.write(model, new byte[]{'{'});
        }
        assertThrows(IOException.class, () -> OfflineKnnPredictor.predict(store, 3, 4, false, readings));
    }

    private OfflineModelStore install(String name, String rows, String labels, int k, String algorithm)
            throws Exception {
        OfflineModelStore store = new OfflineModelStore(folder.getRoot(), "http://" + name + ".invalid/");
        String fixtures = System.getenv("INDOORNAV_PARITY_FIXTURES");
        if (fixtures != null) {
            try (java.io.InputStream export = Files.newInputStream(Path.of(fixtures, name + ".json"))) {
                store.save(3, 4, false, export);
            }
        } else {
            String search = switch (algorithm) {
                case "brute" -> "\"implementation\":\"sklearn_argkmin\",\"strategy\":\"auto\",\"chunk_size\":256,\"openmp_threads\":1";
                case "numpy" -> "\"implementation\":\"numpy_argpartition\"";
                default -> "\"tree\":{\"data_dtype\":\"float64\",\"dual_tree\":false,\"breadth_first\":false,"
                        + "\"sort_results\":true,\"row_indices\":" + labels
                        + ",\"node_fields\":[\"idx_start\"],\"nodes\":[[]],\"bounds\":[[]]}";
            };
            String json = """
                {"schema_version":1,"model_version":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","building_id":3,"floor_id":4,
                 "mode":"real","k_neighbors":%d,"bssids":["aa:00:00:00:00:03","aa:00:00:00:00:01","aa:00:00:00:00:02"],
                 "training_vectors":%s,"training_labels":%s,
                 "reference_points":[{"id":1,"x":10,"y":2,"point_code":"1"},{"id":2,"x":20,"y":4,"point_code":"2"},
                                     {"id":3,"x":30,"y":6,"point_code":"3"},{"id":4,"x":40,"y":8,"point_code":"4"}],
                 "preprocessing":{"missing_rssi":-100,"rssi_range":[-120,0],"bssid_format":"six_colon_separated_hex_octets",
                    "bssid_normalization":"strip_lowercase","duplicate_bssid":"strongest_rssi","unknown_bssid":"ignore",
                    "feature_dtype":"float32","query_dtype":"float32","minimum_matched_aps":2},
                 "distance":{"metric":"euclidean","parameters":{}},
                 "search":{"algorithm":"%s","leaf_size":30,"sklearn_version":"1.9.1","numpy_version":"2.3.3",
                    "equal_distance_policy":"native_search_order_no_secondary_row_sort",%s},
                 "weighting":{"method":"inverse_distance","zero_distance":"only_exact_matches_equal_weight",
                    "class_vote":"sum_unnormalized_weights","class_tie_break":"lowest_numeric_label",
                    "coordinates":"normalized_weighted_centroid","rounding":"python_round","coordinate_decimals":2,"neighbor_decimals":3},
                 "confidence":{"formula":"signal_weight * exp(-nearest_distance / distance_scale) + overlap_weight * matched_aps / vocabulary_size",
                    "signal_weight":0.7,"overlap_weight":0.3,"distance_scale":30,
                    "low_below":0.4,"low_if_matched_aps_below":2,"decimals":3,"clamp":[0,1]}}
                """.formatted(k, rows, labels, algorithm.equals("numpy") ? "brute" : algorithm, search);
            store.save(3, 4, false, new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
        }
        return store;
    }

    private static List<WifiScanSample> scans(int first, int second) {
        return List.of(sample("aa:00:00:00:00:03", first, true), sample("aa:00:00:00:00:01", second, true));
    }

    private static WifiScanSample sample(String bssid, int rssi, boolean fresh) {
        return new WifiScanSample(bssid, rssi, 2412, "", 0, fresh);
    }

    private static void assertResult(PositionPrediction result, long label, double x, double y, double score, boolean low) {
        assertEquals(Long.valueOf(label), result.getPredictedReferencePointId());
        assertEquals(x, result.getEstimatedX(), 0);
        assertEquals(y, result.getEstimatedY(), 0);
        assertEquals(score, result.getConfidence(), 0);
        assertEquals(low, result.isLowConfidence());
    }
}
