package com.indoornav.navigation;

import com.indoornav.model.NavigationEdge;
import com.indoornav.model.NavigationNode;
import com.indoornav.model.RouteResult;

import java.util.*;

public class AStarRouter {

    private static class NodeRecord implements Comparable<NodeRecord> {
        final Long nodeId;
        final double fScore;
        NodeRecord(Long nodeId, double fScore) {
            this.nodeId = nodeId;
            this.fScore = fScore;
        }
        @Override
        public int compareTo(NodeRecord o) {
            return Double.compare(this.fScore, o.fScore);
        }
    }

    public static RouteResult findPath(
            NavigationNode startNode,
            NavigationNode goalNode,
            List<NavigationNode> allNodes,
            List<NavigationEdge> allEdges,
            String destinationName
    ) {
        RouteResult result = new RouteResult();
        result.setDestinationName(destinationName != null ? destinationName : goalNode == null ? null : goalNode.getLabel());

        if (startNode == null || goalNode == null) {
            result.setPathFound(false);
            result.setMessage("Start or goal node is null");
            return result;
        }

        Map<Long, NavigationNode> nodeMap = new HashMap<>();
        for (NavigationNode node : allNodes) {
            if (node != null && node.getId() != null) nodeMap.put(node.getId(), node);
        }
        if (!nodeMap.containsKey(startNode.getId()) || !nodeMap.containsKey(goalNode.getId())) {
            result.setPathFound(false);
            result.setMessage("Start and destination must belong to the supplied graph.");
            return result;
        }
        startNode = nodeMap.get(startNode.getId());
        goalNode = nodeMap.get(goalNode.getId());

        if (startNode.getId().equals(goalNode.getId())) {
            result.setPathFound(true);
            result.setTotalDistanceMeters(0.0);
            result.setEstimatedWalkSeconds(0);
            result.setPathNodes(Collections.singletonList(startNode));
            result.setTurnByTurnInstructions(Collections.singletonList("You are already at your destination: " + result.getDestinationName()));
            return result;
        }

        Map<Long, List<NavigationEdge>> adjacency = new HashMap<>();
        double heuristicScale = 1.0;
        for (NavigationEdge e : allEdges) {
            if (e == null) continue;
            NavigationNode source = nodeMap.get(e.getSourceNodeId());
            NavigationNode target = nodeMap.get(e.getTargetNodeId());
            if (source == null || target == null || !Double.isFinite(e.getDistanceMeters()) || e.getDistanceMeters() < 0) continue;
            double geometricDistance = distance(source, target);
            if (geometricDistance > 0) {
                heuristicScale = Math.min(heuristicScale, e.getDistanceMeters() / geometricDistance);
            }
            adjacency.computeIfAbsent(e.getSourceNodeId(), k -> new ArrayList<>()).add(e);
            if (e.isBidirectional()) {
                NavigationEdge rev = new NavigationEdge(e.getId(), e.getTargetNodeId(), e.getSourceNodeId(), e.getDistanceMeters(), true, e.isAccessible());
                adjacency.computeIfAbsent(e.getTargetNodeId(), k -> new ArrayList<>()).add(rev);
            }
        }

        PriorityQueue<NodeRecord> openSet = new PriorityQueue<>();
        Map<Long, Double> gScore = new HashMap<>();
        Map<Long, Long> cameFrom = new HashMap<>();
        Set<Long> closedSet = new HashSet<>();

        gScore.put(startNode.getId(), 0.0);
        openSet.add(new NodeRecord(startNode.getId(), heuristicScale * distance(startNode, goalNode)));

        boolean found = false;

        while (!openSet.isEmpty()) {
            NodeRecord current = openSet.poll();
            Long currentId = current.nodeId;

            if (currentId.equals(goalNode.getId())) {
                found = true;
                break;
            }

            if (closedSet.contains(currentId)) continue;
            closedSet.add(currentId);

            List<NavigationEdge> neighbors = adjacency.getOrDefault(currentId, Collections.emptyList());
            for (NavigationEdge edge : neighbors) {
                Long neighborId = edge.getTargetNodeId();
                if (closedSet.contains(neighborId)) continue;

                double tentativeG = gScore.get(currentId) + edge.getDistanceMeters();
                if (tentativeG < gScore.getOrDefault(neighborId, Double.POSITIVE_INFINITY)) {
                    cameFrom.put(neighborId, currentId);
                    gScore.put(neighborId, tentativeG);
                    NavigationNode neighborNode = nodeMap.get(neighborId);
                    double f = tentativeG + heuristicScale * distance(neighborNode, goalNode);
                    openSet.add(new NodeRecord(neighborId, f));
                }
            }
        }

        if (!found) {
            result.setPathFound(false);
            result.setMessage("No walkable route found to " + destinationName);
            return result;
        }

        // Reconstruct path
        List<NavigationNode> path = new ArrayList<>();
        Long curr = goalNode.getId();
        while (curr != null) {
            path.add(0, nodeMap.get(curr));
            curr = cameFrom.get(curr);
        }

        double totalDist = Math.round(gScore.get(goalNode.getId()) * 10.0) / 10.0;
        result.setPathFound(true);
        result.setTotalDistanceMeters(totalDist);
        result.setEstimatedWalkSeconds((int) Math.round(totalDist / 1.2));
        result.setPathNodes(path);
        result.setTurnByTurnInstructions(generateGuidance(path, destinationName));

        return result;
    }

    public static NavigationNode findClosestNode(double x, double y, List<NavigationNode> nodes) {
        NavigationNode closest = null;
        double minDistance = Double.MAX_VALUE;
        for (NavigationNode n : nodes) {
            double d = Math.sqrt(Math.pow(n.getX() - x, 2) + Math.pow(n.getY() - y, 2));
            if (d < minDistance) {
                minDistance = d;
                closest = n;
            }
        }
        return closest;
    }

    private static double distance(NavigationNode a, NavigationNode b) {
        if (a == null || b == null) return 0.0;
        return Math.sqrt(Math.pow(a.getX() - b.getX(), 2) + Math.pow(a.getY() - b.getY(), 2));
    }

    private static List<String> generateGuidance(List<NavigationNode> path, String destinationName) {
        List<String> guidance = new ArrayList<>();
        if (path == null || path.isEmpty()) return guidance;

        if (path.size() == 1) {
            guidance.add("You are at " + path.get(0).getLabel());
            return guidance;
        }

        guidance.add("Start at " + path.get(0).getLabel());

        for (int i = 0; i < path.size() - 1; i++) {
            NavigationNode curr = path.get(i);
            NavigationNode next = path.get(i + 1);
            double dist = Math.round(distance(curr, next) * 10.0) / 10.0;

            if (i == 0) {
                guidance.add(String.format("Walk straight %.1f meters towards %s", dist, next.getLabel()));
            } else {
                NavigationNode prev = path.get(i - 1);
                double v1x = curr.getX() - prev.getX();
                double v1y = curr.getY() - prev.getY();
                double v2x = next.getX() - curr.getX();
                double v2y = next.getY() - curr.getY();

                double dot = v1x * v2x + v1y * v2y;
                double det = v1x * v2y - v1y * v2x;
                double angle = Math.toDegrees(Math.atan2(det, dot));

                if (Math.abs(angle) < 25.0) {
                    guidance.add(String.format("Continue straight for %.1f meters towards %s", dist, next.getLabel()));
                } else if (angle > 25.0) {
                    guidance.add(String.format("Turn right and walk %.1f meters towards %s", dist, next.getLabel()));
                } else {
                    guidance.add(String.format("Turn left and walk %.1f meters towards %s", dist, next.getLabel()));
                }
            }
        }

        guidance.add("Arrive at your destination: " + destinationName);
        return guidance;
    }
}
