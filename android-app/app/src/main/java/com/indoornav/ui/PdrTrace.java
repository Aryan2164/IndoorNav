package com.indoornav.ui;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonNull;
import com.indoornav.model.Floor;
import com.indoornav.model.NavigationEdge;
import com.indoornav.model.NavigationNode;

import java.util.List;

final class PdrTrace {
    private static final int MAX_EVENTS = 36_000;
    private static final Gson GSON = new Gson();
    private final JsonObject trace = new JsonObject();
    private final JsonArray events = new JsonArray();

    PdrTrace(Floor floor, boolean demo, List<NavigationNode> nodes, List<NavigationEdge> edges) {
        trace.addProperty("schema_version", 2);
        trace.add("floor", GSON.toJsonTree(floor));
        trace.addProperty("demo", demo);
        trace.addProperty("map_axes", "x_right_y_down_meters");
        trace.addProperty("clock", "elapsed_realtime_nanos");
        trace.add("nodes", GSON.toJsonTree(nodes));
        trace.add("edges", GSON.toJsonTree(edges));
        trace.add("events", events);
    }

    void useAccelerometer() { trace.addProperty("schema_version", 3); }

    JsonObject event(String type, long timestamp, long deliveredAt) {
        JsonObject item = new JsonObject();
        item.addProperty("type", type);
        item.addProperty("timestamp_ns", timestamp);
        item.addProperty("delivered_ns", deliveredAt);
        if (events.size() < MAX_EVENTS) events.add(item);
        else trace.addProperty("truncated", true);
        return item;
    }

    static void number(JsonObject item, String key, double value) {
        if (Double.isFinite(value)) item.addProperty(key, value);
        else item.add(key, JsonNull.INSTANCE);
    }

    String json() { return GSON.toJson(trace); }
}
