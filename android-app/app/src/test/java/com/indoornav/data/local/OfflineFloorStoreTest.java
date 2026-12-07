package com.indoornav.data.local;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.indoornav.data.remote.IndoorNavApiService;
import com.indoornav.data.remote.OfflineFloorDownload;
import com.indoornav.model.*;
import com.indoornav.navigation.AStarRouter;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Response;
import okhttp3.ResponseBody;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import java.util.List;

import static org.junit.Assert.*;

public class OfflineFloorStoreTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private static final String SERVER = "https://offline-test.invalid/";

    @Test public void localPackagePersistsAndIsolatesScope() throws Exception {
        OfflineFloorStore.Data data = testFloor();
        open(SERVER).save(3, 4, false, data);
        OfflineFloorStore reopened = open(SERVER);
        OfflineFloorStore.Data saved = reopened.load(3, 4, false);
        assertEquals(data.modelVersion, saved.modelVersion);
        assertEquals(data.downloadedAt, saved.downloadedAt);
        assertEquals(20, saved.floor.getWidthMeters(), 0);
        assertEquals(7, saved.rooms.get(0).getDoorX(), 0);
        assertEquals(1, saved.referencePoints.size());
        assertFalse(saved.graph.edges.get(0).isAccessible());
        assertNull(reopened.load(3, 4, true));
        assertNull(reopened.load(3, 5, false));
        assertNull(reopened.load(2, 4, false));
        assertNull(open("https://other.invalid/").load(3, 4, false));
    }

    @Test public void roomSearchAndAStarRunOnSavedPackageWithoutBackend() throws Exception {
        open(SERVER).save(3, 4, false, testFloor());
        OfflineFloorStore.Data saved = open(SERVER).load(3, 4, false);
        assertEquals("North Lab", saved.search(" LAB ", "lab").get(0).getRoomName());
        assertEquals(1, saved.search("204", "ALL").size());
        assertTrue(saved.search("204", "OFFICE").isEmpty());
        assertTrue(saved.hasWalkableGraph());
        RouteResult route = route(saved);
        assertTrue(route.isPathFound());
        assertEquals(7, route.getTotalDistanceMeters(), 0);
        assertEquals(3, route.getPathNodes().size());
        assertFalse(route.getTurnByTurnInstructions().isEmpty());

        saved.graph.edges = List.of(saved.graph.edges.get(0));
        open(SERVER).save(3, 4, false, saved);
        assertFalse(route(open(SERVER).load(3, 4, false)).isPathFound());
        saved.graph.nodes = List.of();
        saved.graph.edges = List.of();
        open(SERVER).save(3, 4, false, saved);
        OfflineFloorStore.Data empty = open(SERVER).load(3, 4, false);
        assertFalse(empty.hasWalkableGraph());
        assertEquals(1, empty.search("lab", "ALL").size());
    }

    @Test public void invalidGraphOrScopeCannotReplacePreviousPackage() throws Exception {
        OfflineFloorStore store = open(SERVER);
        store.save(3, 4, false, testFloor());
        OfflineFloorStore.Data invalid = testFloor();
        invalid.downloadedAt++;
        invalid.graph.edges.get(0).setTargetNodeId(90L);
        assertThrows(IOException.class, () -> store.save(3, 4, false, invalid));
        assertThrows(IOException.class, () -> store.save(3, 5, false, testFloor()));
        assertThrows(IOException.class, () -> OfflineFloorStore.readGraph(JsonParser.parseString(
                "{\"floorId\":4,\"nodes\":[{\"id\":1,\"x\":2}],\"edges\":[]}").getAsJsonObject()));
        assertEquals(testFloor().downloadedAt, store.load(3, 4, false).downloadedAt);
        assertTrue(route(store.load(3, 4, false)).isPathFound());
    }

    @Test public void downloadsExistingApiPayloadsAndPreservesSavedDataOnNetworkFailure() throws Exception {
        OfflineFloorStore.Data fixture = testFloor();
        String exportedModel = OfflineModelStoreTest.model(3, 4, "real", fixture.modelVersion);
        new OfflineModelStore(folder.getRoot(), SERVER).save(3, 4, false,
                new ByteArrayInputStream(exportedModel.getBytes(StandardCharsets.UTF_8)));
        Gson gson = new Gson();
        Map<String, String> responses = Map.of(
                "/api/buildings?isDemo=false", gson.toJson(List.of(fixture.building)),
                "/api/buildings/3/floors?isDemo=false", gson.toJson(List.of(fixture.floor)),
                "/api/rooms/floor/4?isDemo=false", gson.toJson(fixture.rooms),
                "/api/fingerprints/reference-points/4?isDemo=false", gson.toJson(fixture.referencePoints),
                "/api/navigation/graph/4", gson.toJson(fixture.graph));
        AtomicBoolean fail = new AtomicBoolean();
        List<String> requests = new ArrayList<>();
        OkHttpClient client = new OkHttpClient.Builder().addInterceptor(chain -> {
            String key = chain.request().url().encodedPath();
            String query = chain.request().url().encodedQuery();
            if (query != null) key += "?" + query;
            requests.add(key);
            if (fail.get() && key.endsWith("/graph/4")) throw new IOException("Disconnected");
            String json = responses.get(key);
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(json == null ? 404 : 200).message("Fixture")
                    .body(ResponseBody.create(json == null ? "{}" : json, MediaType.get("application/json"))).build();
        }).build();
        IndoorNavApiService api = new Retrofit.Builder().baseUrl(SERVER).client(client)
                .addConverterFactory(GsonConverterFactory.create()).build().create(IndoorNavApiService.class);
        OfflineFloorDownload.download(folder.getRoot(), SERVER, fixture.floor, false, api);
        assertEquals(5, requests.size());
        assertTrue(requests.containsAll(responses.keySet()));
        OfflineFloorStore.Data original = open(SERVER).load(3, 4, false);
        fail.set(true);
        assertThrows(IOException.class, () -> OfflineFloorDownload.download(
                folder.getRoot(), SERVER, fixture.floor, false, api));
        int downloadRequests = requests.size();
        OfflineFloorStore.Data offline = open(SERVER).load(3, 4, false);
        assertEquals(original.downloadedAt, offline.downloadedAt);
        assertEquals(1, offline.search("North", "ALL").size());
        assertTrue(route(offline).isPathFound());
        assertEquals(downloadRequests, requests.size());
    }

    private OfflineFloorStore open(String server) {
        return new OfflineFloorStore(folder.getRoot(), server);
    }

    private static RouteResult route(OfflineFloorStore.Data data) {
        List<NavigationNode> nodes = data.graph.nodes;
        return AStarRouter.findPath(nodes.get(0), nodes.get(2), nodes, data.graph.edges, "North Lab");
    }

    private static OfflineFloorStore.Data testFloor() {
        OfflineFloorStore.Data data = new OfflineFloorStore.Data();
        data.downloadedAt = 1000;
        data.modelVersion = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        data.building = new Building(3L, "Example", "", "", 1);
        data.floor = new Floor(4L, 3L, 1, "First floor", 20, 20);
        data.rooms = List.of(new Room(10L, 4L, "204", "North Lab", "LAB", 8, 3, 2, 2, 7, 3, ""));
        data.referencePoints = List.of(new ReferencePoint(15L, 4L, "A", 0, 3, ""));
        data.graph = new OfflineFloorStore.Graph();
        data.graph.floorId = 4L;
        data.graph.nodes = List.of(new NavigationNode(1L, "A", "WAYPOINT", 0, 3, "A", null),
                new NavigationNode(2L, "B", "WAYPOINT", 3, 3, "B", null),
                new NavigationNode(3L, "C", "DOOR", 7, 3, "North Lab", 10L));
        data.graph.edges = List.of(new NavigationEdge(1L, 1L, 2L, 3, true, false),
                new NavigationEdge(2L, 2L, 3L, 4, true, true),
                new NavigationEdge(3L, 1L, 3L, 10, false, true));
        return data;
    }
}
