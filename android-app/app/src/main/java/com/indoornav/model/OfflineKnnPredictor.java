package com.indoornav.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.indoornav.data.local.OfflineModelStore;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;

public final class OfflineKnnPredictor {
    private OfflineKnnPredictor() {}

    private static final class Neighbor {
        final int row;
        final double distance;

        Neighbor(int row, double distance) {
            this.row = row;
            this.distance = distance;
        }
    }

    public static PositionPrediction predict(OfflineModelStore store, long building, long floor,
                                             boolean demo, List<WifiScanSample> scans) throws IOException {
        JsonObject model = store.load(building, floor, demo);
        if (model == null) throw new IllegalArgumentException("No offline model downloaded for this floor and mode.");
        return predictValidated(model, floor, scans);
    }

    // The store validates schema, structure and scope before this method is called.
    static PositionPrediction predictValidated(JsonObject model, long floor, List<WifiScanSample> scans)
            throws IOException {
        JsonObject prep = model.getAsJsonObject("preprocessing");
        JsonObject weighting = model.getAsJsonObject("weighting");
        JsonObject confidence = model.getAsJsonObject("confidence");
        expect(prep, "query_dtype", "float32", "feature_dtype", "float32",
                "bssid_normalization", "strip_lowercase", "bssid_format", "six_colon_separated_hex_octets",
                "duplicate_bssid", "strongest_rssi", "unknown_bssid", "ignore");
        expect(weighting, "method", "inverse_distance", "zero_distance", "only_exact_matches_equal_weight",
                "class_vote", "sum_unnormalized_weights", "class_tie_break", "lowest_numeric_label",
                "coordinates", "normalized_weighted_centroid", "rounding", "python_round");
        expect(confidence, "formula",
                "signal_weight * exp(-nearest_distance / distance_scale) + overlap_weight * matched_aps / vocabulary_size");
        JsonObject distanceRule = model.getAsJsonObject("distance");
        expect(distanceRule, "metric", "euclidean");
        if (distanceRule.getAsJsonObject("parameters").size() != 0
                || confidence.get("distance_scale").getAsDouble() <= 0) {
            throw new IOException("Unsupported offline model parameters.");
        }

        JsonArray range = prep.getAsJsonArray("rssi_range");
        int min = range.get(0).getAsInt();
        int max = range.get(1).getAsInt();
        Map<String, Integer> readings = new HashMap<>();
        for (WifiScanSample scan : scans) {
            if (!scan.isFresh() || scan.getBssid() == null || scan.getRssi() < min || scan.getRssi() > max) continue;
            String bssid = scan.getBssid().trim().toLowerCase(Locale.ROOT);
            readings.merge(bssid, scan.getRssi(), Math::max);
        }
        if (readings.isEmpty()) throw new IllegalArgumentException("No fresh Wi-Fi readings.");

        JsonArray vocabulary = model.getAsJsonArray("bssids");
        float[] query = new float[vocabulary.size()];
        int matched = 0;
        for (int i = 0; i < query.length; i++) {
            Integer strength = readings.get(vocabulary.get(i).getAsString());
            if (strength != null) matched++;
            query[i] = strength == null ? prep.get("missing_rssi").getAsFloat() : strength;
        }
        if (matched < prep.get("minimum_matched_aps").getAsInt()) {
            throw new IllegalArgumentException("Insufficient matching access points (" + matched + ").");
        }

        JsonArray vectors = model.getAsJsonArray("training_vectors");
        JsonArray labels = model.getAsJsonArray("training_labels");
        int k = model.get("k_neighbors").getAsInt();
        JsonObject search = model.getAsJsonObject("search");
        boolean floatDistances = search.get("algorithm").getAsString().equals("brute")
                && search.get("implementation").getAsString().equals("numpy_argpartition");
        // Native sklearn search has no portable tie order. Equal distances use training row order.
        Comparator<Neighbor> order = Comparator.comparingDouble((Neighbor n) -> n.distance)
                .thenComparingInt(n -> n.row);
        PriorityQueue<Neighbor> nearest = new PriorityQueue<>(k, order.reversed());
        for (int row = 0; row < vectors.size(); row++) {
            JsonArray vector = vectors.get(row).getAsJsonArray();
            double squared = 0;
            for (int i = 0; i < query.length; i++) {
                double delta = (double) query[i] - vector.get(i).getAsFloat();
                squared += delta * delta;
            }
            double distance = Math.sqrt(floatDistances ? (float) squared : squared);
            Neighbor candidate = new Neighbor(row, floatDistances ? (float) distance : distance);
            if (nearest.size() < k) nearest.add(candidate);
            else if (order.compare(candidate, nearest.element()) < 0) {
                nearest.remove();
                nearest.add(candidate);
            }
        }
        List<Neighbor> neighbors = new ArrayList<>(nearest);
        neighbors.sort(order);
        Map<Long, JsonObject> points = new HashMap<>();
        for (JsonElement point : model.getAsJsonArray("reference_points")) {
            points.put(point.getAsJsonObject().get("id").getAsLong(), point.getAsJsonObject());
        }

        double closest = neighbors.get(0).distance;
        double[] weights = new double[k];
        double total = 0;
        for (int i = 0; i < k; i++) {
            double d = neighbors.get(i).distance;
            weights[i] = closest == 0 ? (d == 0 ? 1 : 0) : (floatDistances ? (double) (1f / (float) d) : 1 / d);
            total += weights[i];
        }
        if (floatDistances && closest != 0) total = (float) total;
        TreeMap<Long, Double> votes = new TreeMap<>();
        List<Map<String, Object>> details = new ArrayList<>();
        int neighborDecimals = decimals(weighting, "neighbor_decimals");
        double x = 0, y = 0;
        for (int i = 0; i < k; i++) {
            Neighbor neighbor = neighbors.get(i);
            long label = labels.get(neighbor.row).getAsLong();
            JsonObject point = points.get(label);
            votes.merge(label, weights[i], Double::sum);
            double weight = weights[i] / total;
            if (floatDistances && closest != 0) weight = (float) weight;
            x += weight * point.get("x").getAsDouble();
            y += weight * point.get("y").getAsDouble();
            Map<String, Object> detail = new HashMap<>();
            detail.put("reference_point_id", label);
            detail.put("point_code", point.get("point_code").getAsString());
            detail.put("distance", round(neighbor.distance, neighborDecimals));
            detail.put("weight", round(weight, neighborDecimals));
            details.add(detail);
        }
        long winner = 0;
        double largestVote = -1;
        for (Map.Entry<Long, Double> vote : votes.entrySet()) {
            if (vote.getValue() > largestVote) {
                winner = vote.getKey();
                largestVote = vote.getValue();
            }
        }

        double score = confidence.get("signal_weight").getAsDouble()
                * Math.exp(-closest / confidence.get("distance_scale").getAsDouble())
                + confidence.get("overlap_weight").getAsDouble() * ((double) matched / query.length);
        JsonArray clamp = confidence.getAsJsonArray("clamp");
        score = Math.min(clamp.get(1).getAsDouble(), Math.max(clamp.get(0).getAsDouble(),
                round(score, decimals(confidence, "decimals"))));

        JsonObject reference = points.get(winner);
        int coordinateDecimals = decimals(weighting, "coordinate_decimals");
        PositionPrediction prediction = new PositionPrediction();
        prediction.setFloorId(floor);
        prediction.setPredictedReferencePointId(winner);
        prediction.setPointCode(reference.get("point_code").getAsString());
        prediction.setEstimatedX(round(x, coordinateDecimals));
        prediction.setEstimatedY(round(y, coordinateDecimals));
        prediction.setReferenceX(round(reference.get("x").getAsDouble(), coordinateDecimals));
        prediction.setReferenceY(round(reference.get("y").getAsDouble(), coordinateDecimals));
        prediction.setConfidence(score);
        prediction.setMatchedApsCount(matched);
        prediction.setTotalKnownAps(query.length);
        prediction.setLowConfidence(matched < confidence.get("low_if_matched_aps_below").getAsInt()
                || score < confidence.get("low_below").getAsDouble());
        prediction.setNearestNeighbors(details);
        return prediction;
    }

    private static void expect(JsonObject object, String... fieldsAndValues) throws IOException {
        for (int i = 0; i < fieldsAndValues.length; i += 2) {
            if (!object.get(fieldsAndValues[i]).getAsString().equals(fieldsAndValues[i + 1])) {
                throw new IOException("Unsupported offline model rule: " + fieldsAndValues[i]);
            }
        }
    }

    private static int decimals(JsonObject object, String key) throws IOException {
        int decimals = object.get(key).getAsInt();
        if (decimals < 0 || decimals > 15) throw new IOException("Unsupported model rounding precision.");
        return decimals;
    }

    private static double round(double value, int decimals) {
        return new BigDecimal(value).setScale(decimals, RoundingMode.HALF_EVEN).doubleValue();
    }
}
