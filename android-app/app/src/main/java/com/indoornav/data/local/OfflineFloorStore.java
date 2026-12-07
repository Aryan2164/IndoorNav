package com.indoornav.data.local;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.indoornav.model.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class OfflineFloorStore {
    private static final Gson GSON = new Gson();
    private static final long MAX_BYTES = 16L * 1024 * 1024;
    private final Path directory;

    public static final class Graph {
        public Long floorId;
        public List<NavigationNode> nodes;
        public List<NavigationEdge> edges;
    }

    public static final class Data {
        public int schemaVersion = 1;
        public Building building;
        public Floor floor;
        public boolean demo;
        public long downloadedAt;
        public String modelVersion;
        public List<Room> rooms;
        public List<ReferencePoint> referencePoints;
        public Graph graph;
        public String mapImageBase64;

        public boolean hasWalkableGraph() {
            return !graph.nodes.isEmpty() && !graph.edges.isEmpty();
        }

        public List<Room> search(String query, String category) {
            return filterRooms(rooms, query, category);
        }
    }

    /** Verify wire fields before Gson can turn missing numeric or boolean values into zero or false. */
    public static Graph readGraph(JsonObject graph) throws IOException {
        try {
            graph.get("floorId").getAsBigDecimal().longValueExact();
            for (JsonElement element : graph.getAsJsonArray("nodes")) {
                JsonObject node = element.getAsJsonObject();
                node.get("id").getAsBigDecimal().longValueExact();
                JsonElement room = node.get("associatedRoomId");
                if (room != null && !room.isJsonNull()) room.getAsBigDecimal().longValueExact();
                require(finite(node.get("x").getAsDouble(), node.get("y").getAsDouble()), "Invalid node coordinates.");
            }
            for (JsonElement element : graph.getAsJsonArray("edges")) {
                JsonObject edge = element.getAsJsonObject();
                edge.get("id").getAsBigDecimal().longValueExact();
                edge.get("sourceNodeId").getAsBigDecimal().longValueExact();
                edge.get("targetNodeId").getAsBigDecimal().longValueExact();
                require(Double.isFinite(edge.get("distanceMeters").getAsDouble())
                        && edge.getAsJsonPrimitive("accessible").isBoolean()
                        && edge.getAsJsonPrimitive("bidirectional").isBoolean(), "Invalid edge details.");
            }
            return GSON.fromJson(graph, Graph.class);
        } catch (RuntimeException error) {
            throw new IOException("Invalid navigation graph.", error);
        }
    }

    public static List<Room> filterRooms(List<Room> rooms, String query, String category) {
        String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Room> matches = new ArrayList<>();
        for (Room room : rooms) {
            if ((category == null || "ALL".equalsIgnoreCase(category) || category.equalsIgnoreCase(room.getRoomType()))
                    && (normalized.isEmpty() || contains(room.getRoomName(), normalized)
                        || contains(room.getRoomNumber(), normalized))) matches.add(room);
        }
        return matches;
    }

    private static boolean contains(String field, String query) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(query);
    }

    public OfflineFloorStore(File filesDir, String server) {
        directory = filesDir.toPath().resolve("offline-floors")
                .resolve(UUID.nameUUIDFromBytes(server.getBytes(StandardCharsets.UTF_8)).toString());
    }

    public Data load(long building, long floor, boolean demo) throws IOException {
        Path file = path(building, floor, demo);
        if (Files.notExists(file)) return null;
        require(Files.size(file) <= MAX_BYTES, "Floor data exceeds the size limit.");
        try (Reader input = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Data data = GSON.fromJson(input, Data.class);
            validate(data, building, floor, demo);
            return data;
        } catch (JsonParseException error) {
            throw new IOException("Invalid offline floor data.", error);
        }
    }

    public void save(long building, long floor, boolean demo, Data data) throws IOException {
        validate(data, building, floor, demo);
        byte[] json = GSON.toJson(data).getBytes(StandardCharsets.UTF_8);
        require(json.length <= MAX_BYTES, "Floor data exceeds the size limit.");
        Files.createDirectories(directory);
        Path temp = Files.createTempFile(directory, "pending-", ".json");
        try {
            try (FileOutputStream out = new FileOutputStream(temp.toFile())) {
                out.write(json);
                out.getFD().sync();
            }
            Files.move(temp, path(building, floor, demo), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private Path path(long building, long floor, boolean demo) {
        return directory.resolve(building + "-" + floor + (demo ? "-demo.json" : "-real.json"));
    }

    private static void validate(Data data, long building, long floor, boolean demo) throws IOException {
        require(data != null && data.schemaVersion == 1 && data.demo == demo && data.downloadedAt > 0
                && data.modelVersion != null && data.modelVersion.matches("[0-9a-f]{32}"), "Invalid floor package metadata.");
        require(data.building != null && Objects.equals(data.building.getId(), building)
                && text(data.building.getName()) && data.floor != null && Objects.equals(data.floor.getId(), floor)
                && Objects.equals(data.floor.getBuildingId(), building) && text(data.floor.getFloorName())
                && finite(data.floor.getWidthMeters(), data.floor.getHeightMeters())
                && data.floor.getWidthMeters() > 0 && data.floor.getHeightMeters() > 0, "Invalid floor scope or dimensions.");
        require(data.rooms != null && data.referencePoints != null && data.graph != null
                && Objects.equals(data.graph.floorId, floor) && data.graph.nodes != null && data.graph.edges != null,
                "Incomplete floor package.");
        String imageUrl = data.floor.getMapImageUrl();
        require(imageUrl == null || imageUrl.trim().isEmpty() || text(data.mapImageBase64), "Floor image is missing.");
        Set<Long> rooms = new HashSet<>();
        for (Room room : data.rooms) {
            require(room != null && addId(rooms, room.getId()) && Objects.equals(room.getFloorId(), floor)
                    && text(room.getRoomName()) && text(room.getRoomNumber()) && text(room.getRoomType())
                    && finite(room.getCenterX(), room.getCenterY(), room.getDoorX(), room.getDoorY(),
                        room.getWidthMeters(), room.getHeightMeters())
                    && room.getWidthMeters() >= 0 && room.getHeightMeters() >= 0, "Invalid room geometry or scope.");
        }
        Set<Long> references = new HashSet<>();
        for (ReferencePoint point : data.referencePoints) {
            require(point != null && addId(references, point.getId()) && Objects.equals(point.getFloorId(), floor)
                    && text(point.getPointCode()) && finite(point.getXCoordinate(), point.getYCoordinate()),
                    "Invalid reference point.");
        }
        Set<Long> nodes = new HashSet<>();
        for (NavigationNode node : data.graph.nodes) {
            require(node != null && addId(nodes, node.getId()) && finite(node.getX(), node.getY())
                    && (node.getAssociatedRoomId() == null || rooms.contains(node.getAssociatedRoomId())),
                    "Invalid navigation node.");
        }
        Set<Long> edges = new HashSet<>();
        for (NavigationEdge edge : data.graph.edges) {
            require(edge != null && addId(edges, edge.getId()) && nodes.contains(edge.getSourceNodeId())
                    && nodes.contains(edge.getTargetNodeId()) && Double.isFinite(edge.getDistanceMeters())
                    && edge.getDistanceMeters() >= 0, "Invalid navigation edge.");
        }
    }

    private static boolean addId(Set<Long> ids, Long id) { return id != null && id > 0 && ids.add(id); }

    private static boolean text(String value) { return value != null && !value.trim().isEmpty(); }

    private static boolean finite(double... values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }

    private static void require(boolean ok, String message) throws IOException {
        if (!ok) throw new IOException(message);
    }
}
