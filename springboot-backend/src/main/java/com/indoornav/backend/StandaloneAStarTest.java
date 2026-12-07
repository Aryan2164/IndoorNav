package com.indoornav.backend.test;

import com.indoornav.backend.dto.RouteNodeDto;
import com.indoornav.backend.dto.RouteResponse;
import com.indoornav.backend.entity.NavigationEdge;
import com.indoornav.backend.entity.NavigationNode;
import com.indoornav.backend.service.AStarPathFinder;

import java.util.ArrayList;
import java.util.List;

public class StandaloneAStarTest {
    public static void main(String[] args) {
        System.out.println("Running Standalone A* Pathfinding Verification...");

        NavigationNode n1 = new NavigationNode();
        n1.setId(1L); n1.setNodeCode("N1"); n1.setXCoordinate(5.0); n1.setYCoordinate(20.0); n1.setLabel("Entrance");

        NavigationNode n2 = new NavigationNode();
        n2.setId(2L); n2.setNodeCode("N2"); n2.setXCoordinate(14.0); n2.setYCoordinate(20.0); n2.setLabel("Reception");

        NavigationNode n3 = new NavigationNode();
        n3.setId(3L); n3.setNodeCode("N3"); n3.setXCoordinate(22.0); n3.setYCoordinate(20.0); n3.setLabel("Corridor West");

        NavigationNode n6 = new NavigationNode();
        n6.setId(6L); n6.setNodeCode("N6"); n6.setXCoordinate(22.0); n2.setYCoordinate(22.0); n6.setLabel("Room 101 Door");

        NavigationNode n11 = new NavigationNode();
        n11.setId(11L); n11.setNodeCode("N11"); n11.setXCoordinate(22.0); n11.setYCoordinate(30.0); n11.setLabel("Room 101 Center");

        List<NavigationNode> nodes = List.of(n1, n2, n3, n6, n11);
        List<NavigationEdge> edges = List.of(
            new NavigationEdge(n1, n2, 9.0, true, true),
            new NavigationEdge(n2, n3, 8.0, true, true),
            new NavigationEdge(n3, n6, 2.0, true, true),
            new NavigationEdge(n6, n11, 8.0, true, true)
        );

        RouteResponse resp = AStarPathFinder.findPath(n1, n11, nodes, edges, "Room 101");
        if (!resp.isPathFound()) {
            System.err.println("FAILED: Path not found!");
            System.exit(1);
        }

        System.out.println("Path Found: " + resp.isPathFound());
        System.out.println("Total Distance: " + resp.getTotalDistanceMeters() + " meters");
        System.out.println("Estimated Time: " + resp.getEstimatedWalkSeconds() + " seconds");
        System.out.println("Waypoints (" + resp.getPathNodes().size() + "):");
        for (RouteNodeDto n : resp.getPathNodes()) {
            System.out.println("  -> " + n.getNodeCode() + " (" + n.getLabel() + ") at (" + n.getX() + ", " + n.getY() + ") dist: " + n.getDistanceFromStart() + "m");
        }
        System.out.println("Turn-by-turn guidance:");
        for (String step : resp.getTurnByTurnInstructions()) {
            System.out.println("  * " + step);
        }
        System.out.println("SUCCESS: A* algorithm verified!");
    }
}
