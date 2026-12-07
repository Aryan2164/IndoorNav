package com.indoornav.backend;

import com.indoornav.backend.dto.RouteNodeDto;
import com.indoornav.backend.dto.RouteResponse;
import com.indoornav.backend.entity.NavigationEdge;
import com.indoornav.backend.entity.NavigationNode;
import com.indoornav.backend.service.AStarPathFinder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class AStarPathFinderTest {

    private List<NavigationNode> nodes;
    private List<NavigationEdge> edges;

    @BeforeEach
    public void setupGraph() {
        nodes = new ArrayList<>();
        edges = new ArrayList<>();

        // Create 5 corridor waypoints in line: N1(0,0) - N2(10,0) - N3(20,0) - N4(20,10) - N5(20,20)
        NavigationNode n1 = createNode(1L, "N1", 0.0, 0.0, "Entrance");
        NavigationNode n2 = createNode(2L, "N2", 10.0, 0.0, "Corridor Point 1");
        NavigationNode n3 = createNode(3L, "N3", 20.0, 0.0, "Junction");
        NavigationNode n4 = createNode(4L, "N4", 20.0, 10.0, "North Hallway");
        NavigationNode n5 = createNode(5L, "N5", 20.0, 20.0, "Room 101");

        nodes.addAll(List.of(n1, n2, n3, n4, n5));

        edges.add(new NavigationEdge(n1, n2, 10.0, true, true));
        edges.add(new NavigationEdge(n2, n3, 10.0, true, true));
        edges.add(new NavigationEdge(n3, n4, 10.0, true, true));
        edges.add(new NavigationEdge(n4, n5, 10.0, true, true));
    }

    private NavigationNode createNode(Long id, String code, double x, double y, String label) {
        NavigationNode n = new NavigationNode();
        n.setId(id);
        n.setNodeCode(code);
        n.setXCoordinate(x);
        n.setYCoordinate(y);
        n.setLabel(label);
        return n;
    }

    @Test
    public void testAStarPathFindingSuccessful() {
        NavigationNode start = nodes.get(0); // N1
        NavigationNode goal = nodes.get(4);  // N5

        RouteResponse response = AStarPathFinder.findPath(start, goal, nodes, edges, "Room 101");

        assertTrue(response.isPathFound(), "Path should be found between N1 and N5");
        assertEquals(40.0, response.getTotalDistanceMeters(), 0.1, "Total distance should be 40.0m");
        assertEquals(5, response.getPathNodes().size(), "Path should visit 5 nodes");

        List<RouteNodeDto> path = response.getPathNodes();
        assertEquals(1L, path.get(0).getId());
        assertEquals(2L, path.get(1).getId());
        assertEquals(3L, path.get(2).getId());
        assertEquals(4L, path.get(3).getId());
        assertEquals(5L, path.get(4).getId());

        // Verify turn-by-turn instructions
        assertNotNull(response.getTurnByTurnInstructions());
        assertFalse(response.getTurnByTurnInstructions().isEmpty());
        // Verify destination instruction
        String lastInstruction = response.getTurnByTurnInstructions().get(response.getTurnByTurnInstructions().size() - 1);
        assertTrue(lastInstruction.contains("Room 101"));
    }

    @Test
    public void testStartEqualsDestination() {
        NavigationNode start = nodes.get(0);
        RouteResponse response = AStarPathFinder.findPath(start, start, nodes, edges, "Entrance");

        assertTrue(response.isPathFound());
        assertEquals(0.0, response.getTotalDistanceMeters(), 0.01);
        assertEquals(1, response.getPathNodes().size());
    }

    @Test
    public void testUnreachableDestination() {
        NavigationNode isolatedNode = createNode(99L, "N99", 100.0, 100.0, "Isolated Basement");
        nodes.add(isolatedNode);

        NavigationNode start = nodes.get(0);
        RouteResponse response = AStarPathFinder.findPath(start, isolatedNode, nodes, edges, "Isolated Basement");

        assertFalse(response.isPathFound(), "Should not find path to isolated node");
        assertTrue(response.getMessage().toLowerCase().contains("no walkable path"));
    }

    @Test
    void findsCheapestRouteWhenCostsDifferFromGeometry() {
        NavigationNode start = createNode(10L, "A", 0, 0, "Start");
        NavigationNode goal = createNode(11L, "B", 2, 0, "Goal");
        NavigationNode via = createNode(12L, "C", 100, 0, "Via");
        RouteResponse route = AStarPathFinder.findPath(start, goal, List.of(start, goal, via), List.of(
                new NavigationEdge(start, goal, 7, false, true),
                new NavigationEdge(start, via, 1, false, true),
                new NavigationEdge(via, goal, 1, false, true)), null);
        assertTrue(route.isPathFound());
        assertEquals(2.0, route.getTotalDistanceMeters());
        assertEquals(12L, route.getPathNodes().get(1).getId());
        assertEquals(2.0, route.getPathNodes().get(2).getDistanceFromStart());
    }

    @Test
    void rejectsMissingEndpointsAndIgnoresNegativeEdges() {
        assertFalse(AStarPathFinder.findPath(nodes.get(0), null, nodes, edges, null).isPathFound());
        assertFalse(AStarPathFinder.findPath(nodes.get(0), nodes.get(1), nodes,
                List.of(new NavigationEdge(nodes.get(0), nodes.get(1), -1, false, true)), null).isPathFound());
    }
}
