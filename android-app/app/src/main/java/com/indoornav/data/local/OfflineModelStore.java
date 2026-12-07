package com.indoornav.data.local;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public final class OfflineModelStore {
    private static final long MAX_BYTES = 32L * 1024 * 1024;
    private static final Pattern VERSION = Pattern.compile("[0-9a-f]{32}");
    private static final Pattern BSSID = Pattern.compile("(?:[0-9a-f]{2}:){5}[0-9a-f]{2}");
    private final Path directory;

    public OfflineModelStore(File filesDir, String serverUrl) {
        String serverKey = UUID.nameUUIDFromBytes(serverUrl.getBytes(StandardCharsets.UTF_8)).toString();
        directory = filesDir.toPath().resolve("offline-models").resolve(serverKey);
    }

    /** Returns the validated export, or null when this scope has never been downloaded. */
    public JsonObject load(long buildingId, long floorId, boolean demo) throws IOException {
        Path path = modelPath(buildingId, floorId, demo);
        return Files.notExists(path) ? null : read(path, buildingId, floorId, demo);
    }

    /** Installs a new model atomically. The caller owns the input stream. */
    public String save(long buildingId, long floorId, boolean demo, InputStream json) throws IOException {
        Path target = modelPath(buildingId, floorId, demo);
        Files.createDirectories(directory);
        Path pending = Files.createTempFile(directory, "pending-", ".json");
        try {
            try (FileOutputStream output = new FileOutputStream(pending.toFile())) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int count;
                while ((count = json.read(buffer)) != -1) {
                    total += count;
                    require(total <= MAX_BYTES, "The model is too large.");
                    output.write(buffer, 0, count);
                }
                output.getFD().sync();
            }
            String version = read(pending, buildingId, floorId, demo).get("model_version").getAsString();
            Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return version;
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    private Path modelPath(long buildingId, long floorId, boolean demo) {
        if (buildingId <= 0 || floorId <= 0) throw new IllegalArgumentException("Invalid floor selection.");
        return directory.resolve(buildingId + "-" + floorId + (demo ? "-demo.json" : "-real.json"));
    }

    private JsonObject read(Path path, long buildingId, long floorId, boolean demo) throws IOException {
        require(Files.size(path) <= MAX_BYTES, "The model is too large.");
        try (JsonReader reader = new JsonReader(new InputStreamReader(Files.newInputStream(path),
                StandardCharsets.UTF_8.newDecoder()))) {
            JsonElement data = new Gson().getAdapter(JsonElement.class).read(reader);
            require(reader.peek() == JsonToken.END_DOCUMENT, "Unexpected content after the model JSON.");
            JsonObject model = data.getAsJsonObject();
            validate(model, buildingId, floorId, demo);
            return model;
        } catch (IllegalStateException | IllegalArgumentException | ClassCastException | NullPointerException error) {
            throw new IOException("Invalid model JSON.", error);
        }
    }

    private static void validate(JsonObject model, long buildingId, long floorId, boolean demo) throws IOException {
        require(integer(model.get("schema_version")) == 1, "Unsupported model schema version.");
        require(VERSION.matcher(string(model.get("model_version"))).matches(), "Invalid model version.");
        require(integer(model.get("building_id")) == buildingId && integer(model.get("floor_id")) == floorId
                && string(model.get("mode")).equals(demo ? "demo" : "real"), "Model does not match the selected floor.");

        JsonArray vectors = model.getAsJsonArray("training_vectors");
        JsonArray labels = model.getAsJsonArray("training_labels");
        JsonArray bssids = model.getAsJsonArray("bssids");
        long k = integer(model.get("k_neighbors"));
        require(k > 0 && k <= vectors.size() && vectors.size() == labels.size(), "Invalid KNN training rows.");
        require(bssids.size() > 0, "Model feature vocabulary is empty.");
        Set<String> vocabulary = new HashSet<>();
        for (JsonElement bssid : bssids) {
            String value = string(bssid);
            require(BSSID.matcher(value).matches() && vocabulary.add(value), "Invalid model feature vocabulary.");
        }

        Set<Long> points = new HashSet<>();
        for (JsonElement item : model.getAsJsonArray("reference_points")) {
            JsonObject point = item.getAsJsonObject();
            long id = integer(point.get("id"));
            require(id > 0 && points.add(id), "Invalid model reference point.");
            number(point.get("x"));
            number(point.get("y"));
            string(point.get("point_code"));
        }
        for (int i = 0; i < vectors.size(); i++) {
            JsonArray vector = vectors.get(i).getAsJsonArray();
            require(vector.size() == bssids.size() && points.contains(integer(labels.get(i))), "Invalid model training row.");
            for (JsonElement value : vector) {
                require(Math.abs(number(value)) <= Float.MAX_VALUE, "Invalid model training feature.");
            }
        }

        JsonObject prep = model.getAsJsonObject("preprocessing");
        require(Math.abs(number(prep.get("missing_rssi"))) <= Float.MAX_VALUE, "Invalid missing RSSI value.");
        require(integer(prep.get("minimum_matched_aps")) == (demo ? 1 : 2), "Invalid model overlap rule.");
        JsonArray range = prep.getAsJsonArray("rssi_range");
        require(range.size() == 2 && integer(range.get(0)) <= integer(range.get(1)), "Invalid RSSI range.");
        strings(prep, "bssid_format", "bssid_normalization", "duplicate_bssid", "unknown_bssid",
                "feature_dtype", "query_dtype");

        JsonObject distance = model.getAsJsonObject("distance");
        require(string(distance.get("metric")).equals("euclidean")
                && distance.get("parameters").isJsonObject(), "Invalid model distance metric.");
        JsonObject search = model.getAsJsonObject("search");
        String algorithm = string(search.get("algorithm"));
        strings(search, "sklearn_version", "numpy_version", "equal_distance_policy");
        require(integer(search.get("leaf_size")) > 0, "Invalid search leaf size.");
        if (algorithm.equals("brute")) {
            String implementation = string(search.get("implementation"));
            require(implementation.equals("sklearn_argkmin") || implementation.equals("numpy_argpartition"),
                    "Unsupported brute-force search.");
            if (implementation.equals("sklearn_argkmin")) {
                strings(search, "strategy");
                require(integer(search.get("chunk_size")) > 0 && integer(search.get("openmp_threads")) > 0,
                        "Invalid search settings.");
            }
        } else {
            require(algorithm.equals("kd_tree") || algorithm.equals("ball_tree"), "Unsupported model search.");
            JsonObject tree = search.getAsJsonObject("tree");
            strings(tree, "data_dtype");
            for (String key : new String[]{"dual_tree", "breadth_first", "sort_results"}) {
                require(tree.get(key).getAsJsonPrimitive().isBoolean(), "Invalid tree search settings.");
            }
            require(tree.getAsJsonArray("row_indices").size() == vectors.size()
                    && tree.getAsJsonArray("node_fields").size() > 0
                    && tree.getAsJsonArray("nodes").size() > 0 && tree.getAsJsonArray("bounds").size() > 0,
                    "Incomplete search tree.");
        }

        JsonObject weighting = model.getAsJsonObject("weighting");
        strings(weighting, "method", "zero_distance", "class_vote", "class_tie_break", "coordinates", "rounding");
        integer(weighting.get("coordinate_decimals"));
        integer(weighting.get("neighbor_decimals"));
        JsonObject confidence = model.getAsJsonObject("confidence");
        strings(confidence, "formula");
        for (String key : new String[]{"signal_weight", "overlap_weight", "distance_scale", "low_below"}) {
            number(confidence.get(key));
        }
        integer(confidence.get("decimals"));
        integer(confidence.get("low_if_matched_aps_below"));
        JsonArray clamp = confidence.getAsJsonArray("clamp");
        require(clamp.size() == 2 && number(clamp.get(0)) <= number(clamp.get(1)), "Invalid confidence clamp.");
    }

    private static void strings(JsonObject object, String... keys) throws IOException {
        for (String key : keys) string(object.get(key));
    }

    private static String string(JsonElement item) throws IOException {
        JsonPrimitive primitive = item.getAsJsonPrimitive();
        require(primitive.isString() && !primitive.getAsString().isEmpty(), "Missing model text field.");
        return primitive.getAsString();
    }

    private static long integer(JsonElement item) throws IOException {
        require(item.getAsJsonPrimitive().isNumber(), "Invalid model integer.");
        try {
            return item.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException error) {
            throw new IOException("Invalid model integer.", error);
        }
    }

    private static double number(JsonElement item) throws IOException {
        require(item.getAsJsonPrimitive().isNumber() && Double.isFinite(item.getAsDouble()), "Invalid model number.");
        return item.getAsDouble();
    }

    private static void require(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }
}
