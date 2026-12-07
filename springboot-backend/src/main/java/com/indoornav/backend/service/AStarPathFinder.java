package com.indoornav.backend.service;

import com.indoornav.backend.dto.RouteNodeDto;
import com.indoornav.backend.dto.RouteResponse;
import com.indoornav.backend.entity.NavigationEdge;
import com.indoornav.backend.entity.NavigationNode;

import java.util.*;

public class AStarPathFinder {

    public static class NodeRecord implements Comparable<NodeRecord> {
        public final Long nodeId;
        public final double fScore;

        public NodeRecord(Long nodeId, double fScore) {
            this.nodeId = nodeId;
            this.fScore = fScore;
        }

        @Override
        public int compareTo(NodeRecord o) {
            return Double.compare(this.fScore, o.fScore);
        }
    }

    public static RouteResponse findPath(
            NavigationNode startNode,
            NavigationNode goalNode,
            List<NavigationNode> allNodes,
            List<NavigationEdge> allEdges,
            String destinationLabel
    ) {
        RouteResponse response = new RouteResponse();
        response.setDestinationName(destinationLabel != null ? destinationLabel : goalNode == null ? null : goalNode.getLabel());

        if (startNode == null || goalNode == null) {
            response.setPathFound(false);
            response.setMessage("Start or goal node is null");
            return response;
        }

        Map<Long, NavigationNode> nodeMap = new HashMap<>();
        for (NavigationNode node : allNodes) {
            if (node != null && node.getId() != null) nodeMap.put(node.getId(), node);
        }
        if (!nodeMap.containsKey(startNode.getId()) || !nodeMap.containsKey(goalNode.getId())) {
            response.setPathFound(false);
            response.setMessage("Start and destination must belong to the supplied graph.");
            return response;
        }
        startNode = nodeMap.get(startNode.getId());
        goalNode = nodeMap.get(goalNode.getId());

        if (startNode.getId().equals(goalNode.getId())) {
            response.setPathFound(true);
            response.setTotalDistanceMeters(0.0);
            response.setEstimatedWalkSeconds(0);
            response.setPathNodes(List.of(new RouteNodeDto(
                    startNode.getId(), startNode.getNodeCode(), startNode.getNodeType(),
                    startNode.getXCoordinate(), startNode.getYCoordinate(), startNode.getLabel(), 0.0
            )));
            response.setTurnByTurnInstructions(List.of("You are already at your destination."));
            response.setMessage("Start and destination are identical.");
            return response;
        }

        Map<Long, List<NavigationEdge>> adjacency = new HashMap<>();
        double heuristicScale = 1.0;
        for (NavigationEdge e : allEdges) {
            if (e == null || e.getSourceNode() == null || e.getTargetNode() == null) continue;
            NavigationNode source = nodeMap.get(e.getSourceNode().getId());
            NavigationNode target = nodeMap.get(e.getTargetNode().getId());
            if (source == null || target == null || !Double.isFinite(e.getDistanceMeters()) || e.getDistanceMeters() < 0) continue;
            double geometricDistance = distance(source, target);
            if (geometricDistance > 0) {
                heuristicScale = Math.min(heuristicScale, e.getDistanceMeters() / geometricDistance);
            }
            adjacency.computeIfAbsent(e.getSourceNode().getId(), k -> new ArrayList<>()).add(e);
            if (e.isBidirectional()) {
                NavigationEdge reverse = new NavigationEdge(e.getTargetNode(), e.getSourceNode(), e.getDistanceMeters(), true, e.isAccessible());
                adjacency.computeIfAbsent(e.getTargetNode().getId(), k -> new ArrayList<>()).add(reverse);
            }
        }

        // A* data structures
        PriorityQueue<NodeRecord> openSet = new PriorityQueue<>();
        Map<Long, Double> gScore = new HashMap<>();
        Map<Long, Long> cameFrom = new HashMap<>();
        Set<Long> closedSet = new HashSet<>();

        gScore.put(startNode.getId(), 0.0);
        openSet.add(new NodeRecord(startNode.getId(), heuristicScale * heuristic(startNode, goalNode)));

        boolean pathFound = false;

        while (!openSet.isEmpty()) {
            NodeRecord current = openSet.poll();
            Long currentId = current.nodeId;

            if (currentId.equals(goalNode.getId())) {
                pathFound = true;
                break;
            }

            if (closedSet.contains(currentId)) {
                continue;
            }
            closedSet.add(currentId);

            List<NavigationEdge> neighbors = adjacency.getOrDefault(currentId, Collections.emptyList());
            for (NavigationEdge edge : neighbors) {
                Long neighborId = edge.getTargetNode().getId();
                if (closedSet.contains(neighborId)) {
                    continue;
                }

                double tentativeG = gScore.get(currentId) + edge.getDistanceMeters();
                if (tentativeG < gScore.getOrDefault(neighborId, Double.POSITIVE_INFINITY)) {
                    cameFrom.put(neighborId, currentId);
                    gScore.put(neighborId, tentativeG);
                    NavigationNode neighborNode = nodeMap.get(neighborId);
                    double f = tentativeG + heuristicScale * heuristic(neighborNode, goalNode);
                    openSet.add(new NodeRecord(neighborId, f));
                }
            }
        }

        if (!pathFound) {
            response.setPathFound(false);
            response.setMessage("No walkable path found between " + startNode.getLabel() + " and " + goalNode.getLabel());
            return response;
        }

        // Reconstruct path
        List<Long> pathNodeIds = new ArrayList<>();
        Long curr = goalNode.getId();
        while (curr != null) {
            pathNodeIds.add(0, curr);
            curr = cameFrom.get(curr);
        }

        List<RouteNodeDto> routeNodes = new ArrayList<>();

        for (Long nId : pathNodeIds) {
            NavigationNode node = nodeMap.get(nId);
            routeNodes.add(new RouteNodeDto(
                    node.getId(), node.getNodeCode(), node.getNodeType(),
                    node.getXCoordinate(), node.getYCoordinate(), node.getLabel(),
                    Math.round(gScore.get(nId) * 10.0) / 10.0
            ));
        }

        double totalDist = Math.round(gScore.get(goalNode.getId()) * 10.0) / 10.0;
        response.setPathFound(true);
        response.setTotalDistanceMeters(totalDist);
        // Average indoor walking speed: 1.2 m/s
        response.setEstimatedWalkSeconds((int) Math.round(totalDist / 1.2));
        response.setPathNodes(routeNodes);
        response.setTurnByTurnInstructions(generateInstructions(routeNodes, response.getDestinationName()));
        response.setMessage("Optimal route calculated successfully.");

        return response;
    }

    private static double heuristic(NavigationNode a, NavigationNode b) {
        if (a == null || b == null) return 0.0;
        return distance(a, b);
    }

    private static double distance(NavigationNode a, NavigationNode b) {
        double dx = a.getXCoordinate() - b.getXCoordinate();
        double dy = a.getYCoordinate() - b.getYCoordinate();
        return Math.sqrt(dx * dx + dy * dy);
    }

    public static List<String> generateInstructions(List<RouteNodeDto> nodes, String destinationName) {
        List<String> instructions = new ArrayList<>();
        if (nodes == null || nodes.isEmpty()) {
            return instructions;
        }

        if (nodes.size() == 1) {
            instructions.add("You are at " + nodes.get(0).getLabel());
            return instructions;
        }

        instructions.add("Start at " + nodes.get(0).getLabel());

        for (int i = 0; i < nodes.size() - 1; i++) {
            RouteNodeDto curr = nodes.get(i);
            RouteNodeDto next = nodes.get(i + 1);
            double dist = Math.round((next.getDistanceFromStart() - curr.getDistanceFromStart()) * 10.0) / 10.0;

            if (i == 0) {
                instructions.add(String.format("Walk straight %.1f meters towards %s", dist, next.getLabel()));
            } else {
                RouteNodeDto prev = nodes.get(i - 1);
                double v1x = curr.getX() - prev.getX();
                double v1y = curr.getY() - prev.getY();
                double v2x = next.getX() - curr.getX();
                double v2y = next.getY() - curr.getY();

                double angle = calculateTurnAngle(v1x, v1y, v2x, v2y);

                if (Math.abs(angle) < 25.0) {
                    instructions.add(String.format("Continue straight for %.1f meters towards %s", dist, next.getLabel()));
                } else if (angle > 25.0) {
                    instructions.add(String.format("Turn right and walk %.1f meters towards %s", dist, next.getLabel()));
                } else {
                    instructions.add(String.format("Turn left and walk %.1f meters towards %s", dist, next.getLabel()));
                }
            }
        }

        instructions.add(String.format("Arrive at your destination: %s", destinationName));
        return instructions;
    }

    private static double calculateTurnAngle(double v1x, double v1y, double v2x, double v2y) {
        double dot = v1x * v2x + v1y * v2y;
        double det = v1x * v2y - v1y * v2x; // 2D cross product
        return Math.toDegrees(Math.atan2(det, dot));
    }
}
