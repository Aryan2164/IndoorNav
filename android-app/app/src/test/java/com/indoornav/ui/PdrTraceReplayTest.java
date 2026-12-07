package com.indoornav.ui;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.indoornav.model.Floor;
import com.indoornav.model.NavigationEdge;
import com.indoornav.model.NavigationNode;
import org.junit.Assume;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class PdrTraceReplayTest {
    @Test public void replaysRecordedInputsAndChecksAcceptedAndRejectedSteps() {
        var from = new NavigationNode(302L, "302", "ROOM_DOOR", 2.5, 4, "302", 302L);
        var toward = new NavigationNode(306L, "306", "CORRIDOR", 2.5, 6, "306", null);
        var trace = new PdrTrace(new Floor(4L, 3L, 1, "Fixture", 14, 8), false,
                List.of(from, toward), List.of(new NavigationEdge(1L, 302L, 306L, 2, false, true)));
        trace.event("counter", 1, 1).addProperty("reading", 100);
        trace.event("heading", 2, 2).addProperty("magnetic_smoothed_deg", 180);
        JsonObject align = trace.event("align", 3, 3);
        align.addProperty("start_node", 302);
        align.addProperty("toward_node", 306);
        align.addProperty("magnetic_deg", 180);
        align.addProperty("alignment_deg", 0);
        align.addProperty("step_length_m", 1.25);
        trace.event("counter", 4, 4).addProperty("reading", 101);
        expectedStep(trace.event("step", 4, 4), true, 5.25, null);
        trace.event("heading", 5, 5).addProperty("magnetic_smoothed_deg", 0);
        trace.event("counter", 6, 6).addProperty("reading", 102);
        expectedStep(trace.event("step", 6, 6), false, 5.25, "no_forward_edge");
        assertEquals(2, replay(trace.json()).steps());
    }

    @Test public void replaysExportedPhoneTrace() throws Exception {
        String file = System.getenv("INDOORNAV_PDR_TRACE");
        Assume.assumeTrue("Set INDOORNAV_PDR_TRACE to an exported JSON recording", file != null && !file.isBlank());
        assertTrue("Trace must contain measured steps", replay(new String(Files.readAllBytes(Paths.get(file)), StandardCharsets.UTF_8)).steps() > 0);
    }

    @Test public void hostelTraceDoesNotInventTimesForMissingDetectorEvents() throws Exception {
        try (var input = getClass().getResourceAsStream("/indoornav-pdr-1796409267401.json")) {
            Assume.assumeNotNull(input);
            var result = replay(new String(readFixture(input), StandardCharsets.UTF_8));
            assertEquals(13, result.steps());
            assertEquals(11, result.untimed());
            assertEquals(2, result.rejected());
            assertEquals(2.5, result.x(), 0);
            assertEquals(4, result.y(), 0);
        }
    }

    private static byte[] readFixture(java.io.InputStream input) throws java.io.IOException {
        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        return output.toByteArray();
    }

    private record ReplayResult(long steps, long untimed, long rejected, double x, double y) {}

    private static void expectedStep(JsonObject step, boolean accepted, double y, String reason) {
        step.addProperty("accepted", accepted);
        step.addProperty("matched_x", 2.5);
        step.addProperty("matched_y", y);
        if (reason != null) step.addProperty("reason", reason);
    }

    private static ReplayResult replay(String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        int version = root.get("schema_version").getAsInt();
        assertTrue(version >= 1 && version <= 3);
        boolean comparePositions = version >= 2;
        assertFalse("Export is incomplete", root.has("truncated"));
        Gson gson = new Gson();
        List<NavigationNode> nodes = Arrays.asList(gson.fromJson(root.get("nodes"), NavigationNode[].class));
        List<NavigationEdge> edges = Arrays.asList(gson.fromJson(root.get("edges"), NavigationEdge[].class));
        FloorPdrMatcher matcher = new FloorPdrMatcher(nodes, edges);
        PdrTrack track = new PdrTrack();
        ArrayDeque<JsonObject> expected = new ArrayDeque<>();
        for (JsonElement entry : root.getAsJsonArray("events")) {
            JsonObject event = entry.getAsJsonObject();
            if (event.get("type").getAsString().equals("step")) expected.add(event);
        }
        double[] raw = new double[2];
        double[] alignment = {0};
        AccelStepDetector detector = new AccelStepDetector();
        long steps = 0;
        long[] rejected = {0};
        PdrTrack.TimedPointListener match = (stepTime, x, y) -> {

            boolean accepted = matcher.move(x - raw[0], y - raw[1], alignment[0]);
            raw[0] = x;
            raw[1] = y;
            if (!accepted) rejected[0]++;
            if (!comparePositions) return;
            JsonObject recorded = expected.removeFirst();
            assertEquals(recorded.get("timestamp_ns").getAsLong(), stepTime);
            assertEquals(recorded.get("accepted").getAsBoolean(), accepted);
            if (!accepted) assertEquals(recorded.get("reason").getAsString(), matcher.rejection());
            assertEquals(recorded.get("matched_x").getAsDouble(), matcher.x(), 0.000001);
            assertEquals(recorded.get("matched_y").getAsDouble(), matcher.y(), 0.000001);
                    };
        for (JsonElement entry : root.getAsJsonArray("events")) {
            JsonObject event = entry.getAsJsonObject();
            long time = event.get("timestamp_ns").getAsLong();
            switch (event.get("type").getAsString()) {
                case "heading" -> {
                    JsonElement value = event.get("magnetic_smoothed_deg");
                    track.heading(time, value == null || value.isJsonNull() ? Double.NaN : value.getAsDouble());
                }
                case "detector" -> {
                    if (event.get("value").getAsFloat() > 0) track.stepDetected(time);
                }
                case "align" -> {
                    long id = event.get("start_node").getAsLong();
                    NavigationNode from = nodes.stream().filter(node -> node.getId() == id).findFirst().orElseThrow();
                    long toward = event.get("toward_node").getAsLong();
                    var edge = matcher.outgoing(from).stream().filter(segment -> segment.to.getId() == toward)
                            .findFirst().orElseThrow();
                    alignment[0] = FloorPdrMatcher.alignment(event.get("magnetic_deg").getAsDouble(), edge);
                    assertEquals(event.get("alignment_deg").getAsDouble(), alignment[0], 0.000001);
                    if (version == 3) track.start(time, event.get("step_length_m").getAsDouble());
                    else assertTrue(track.startWithBaseline(time, event.get("step_length_m").getAsDouble()));
                    matcher.start(from);
                }
                case "counter" -> {
                    long before = track.steps(), unplaced = track.unplaced(), untimed = track.untimed();
                    track.counterTimed(event.get("reading").getAsLong(), time, match);
                    steps += track.steps() - before;
                    if (event.has("step_increment")) {
                        assertEquals(event.get("step_increment").getAsLong(), track.steps() - before);
                        if (comparePositions) {
                            assertEquals(event.get("untimed").getAsLong(), track.untimed() - untimed);
                            assertEquals(event.get("missing_heading").getAsLong(),
                                    track.unplaced() - unplaced - (track.untimed() - untimed));
                        }
                    }
                }
                case "accelerometer" -> {
                    long peak = detector.sample(time, event.get("magnitude").getAsDouble());
                    assertEquals(event.get("peak_ns").getAsLong(), peak);
                    if (peak >= 0 && track.liveStep(peak, match)) steps++;
                }
                case "stop" -> track.stop();
                default -> { }
            }
        }
        if (comparePositions) assertTrue("Replay did not consume every recorded step", expected.isEmpty());
        return new ReplayResult(steps, track.untimed(), rejected[0], matcher.x(), matcher.y());
    }
}
