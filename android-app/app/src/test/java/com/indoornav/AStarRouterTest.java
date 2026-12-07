package com.indoornav;

import com.indoornav.model.NavigationEdge;
import com.indoornav.model.NavigationNode;
import com.indoornav.model.RouteResult;
import com.indoornav.navigation.AStarRouter;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class AStarRouterTest {

    private List<NavigationNode> nodes;
    private List<NavigationEdge> edges;

    @Before
    public void setUp() {
        nodes = new ArrayList<>();
        edges = new ArrayList<>();

        NavigationNode n1 = new NavigationNode(1L, "N1", "ENTRANCE", 5.0, 20.0, "Main Entrance", 1L);
        NavigationNode n2 = new NavigationNode(2L, "N2", "CORRIDOR", 14.0, 20.0, "Reception Corridor", 2L);
        NavigationNode n3 = new NavigationNode(3L, "N3", "CORRIDOR", 22.0, 20.0, "West Corridor", null);
        NavigationNode n6 = new NavigationNode(6L, "N6", "ROOM_DOOR", 22.0, 22.0, "Room 101 Door", 3L);
        NavigationNode n11 = new NavigationNode(11L, "N11", "CORRIDOR", 22.0, 30.0, "Room 101 Center", 3L);

        nodes.addAll(List.of(n1, n2, n3, n6, n11));

        edges.add(new NavigationEdge(1L, 1L, 2L, 9.0, true, true));
        edges.add(new NavigationEdge(2L, 2L, 3L, 8.0, true, true));
        edges.add(new NavigationEdge(3L, 3L, 6L, 2.0, true, true));
        edges.add(new NavigationEdge(4L, 6L, 11L, 8.0, true, true));
    }

    @Test
    public void testAStarFindPath() {
        NavigationNode start = nodes.get(0); // N1
        NavigationNode goal = nodes.get(4);  // N11 (Room 101 Center)

        RouteResult result = AStarRouter.findPath(start, goal, nodes, edges, "Room 101");

        assertTrue("Path must be found", result.isPathFound());
        assertEquals("Distance should be 27.0m", 27.0, result.getTotalDistanceMeters(), 0.1);
        assertEquals("Path must have 5 waypoints", 5, result.getPathNodes().size());

        assertNotNull(result.getTurnByTurnInstructions());
        assertFalse(result.getTurnByTurnInstructions().isEmpty());
    }

    @Test
    public void testAStarSameStartAndGoal() {
        NavigationNode start = nodes.get(0);
        RouteResult result = AStarRouter.findPath(start, start, nodes, edges, "Main Entrance");

        assertTrue(result.isPathFound());
        assertEquals(0.0, result.getTotalDistanceMeters(), 0.01);
        assertEquals(1, result.getPathNodes().size());
    }

    @Test
    public void testAStarUnreachableNode() {
        NavigationNode isolated = new NavigationNode(99L, "N99", "CORRIDOR", 100.0, 100.0, "Island", null);
        nodes.add(isolated);

        NavigationNode start = nodes.get(0);
        RouteResult result = AStarRouter.findPath(start, isolated, nodes, edges, "Island");

        assertFalse("Path should NOT be found to isolated node", result.isPathFound());
    }

    @Test
    public void testFindClosestNode() {
        // Position (13.5, 20.2) is closest to N2 (14.0, 20.0)
        NavigationNode closest = AStarRouter.findClosestNode(13.5, 20.2, nodes);
        assertNotNull(closest);
        assertEquals(2L, (long) closest.getId());
    }

    @Test
    public void choosesCheapDetourAndRejectsMissingGoal() {
        NavigationNode start = nodes.get(0);
        NavigationNode goal = nodes.get(1);
        NavigationNode detour = new NavigationNode(42L, "Detour", "CORRIDOR", 100.0, 100.0, "Detour", null);
        nodes.add(detour);
        List<NavigationEdge> weighted = List.of(
                new NavigationEdge(20L, start.getId(), goal.getId(), 7.0, false, true),
                new NavigationEdge(21L, start.getId(), detour.getId(), 1.0, false, true),
                new NavigationEdge(22L, detour.getId(), goal.getId(), 1.0, false, true)
        );
        assertEquals(2.0, AStarRouter.findPath(start, goal, nodes, weighted, null).getTotalDistanceMeters(), 0.01);
        assertFalse(AStarRouter.findPath(start, null, nodes, weighted, null).isPathFound());
    }
}
