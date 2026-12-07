package com.indoornav.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.indoornav.model.*;
import com.indoornav.navigation.AStarRouter;

import java.util.ArrayList;
import java.util.List;

public class NavigationViewModel extends AndroidViewModel {

    private final MutableLiveData<RouteResult> currentRoute = new MutableLiveData<>();
    private final MutableLiveData<String> currentInstruction = new MutableLiveData<>("Ready to start navigation");
    private final MutableLiveData<Double> remainingDistanceMeters = new MutableLiveData<>(0.0);
    private final MutableLiveData<Integer> remainingSeconds = new MutableLiveData<>(0);
    private final MutableLiveData<Boolean> isNavigating = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isLowConfidence = new MutableLiveData<>(false);
    private final MutableLiveData<String> confidenceWarning = new MutableLiveData<>();

    private List<NavigationNode> cachedNodes = new ArrayList<>();
    private List<NavigationEdge> cachedEdges = new ArrayList<>();
    private NavigationNode destinationNode = null;
    private String destinationName = "";

    public NavigationViewModel(@NonNull Application application) {
        super(application);
    }

    public LiveData<RouteResult> getCurrentRoute() { return currentRoute; }
    public LiveData<String> getCurrentInstruction() { return currentInstruction; }
    public LiveData<Double> getRemainingDistanceMeters() { return remainingDistanceMeters; }
    public LiveData<Integer> getRemainingSeconds() { return remainingSeconds; }
    public LiveData<Boolean> getIsNavigating() { return isNavigating; }
    public LiveData<Boolean> getIsLowConfidence() { return isLowConfidence; }
    public LiveData<String> getConfidenceWarning() { return confidenceWarning; }

    public void setGraph(List<NavigationNode> nodes, List<NavigationEdge> edges) {
        this.cachedNodes = nodes != null ? nodes : new ArrayList<>();
        this.cachedEdges = edges != null ? edges : new ArrayList<>();
    }

    public void startNavigation(double startX, double startY, Room destinationRoom) {
        startRoute(nearbyNode(startX, startY), destinationRoom);
    }

    public void startNavigation(Room sourceRoom, Room destinationRoom) {
        NavigationNode start = entrance(sourceRoom);
        if (start == null) {
            stopNavigation();
            currentInstruction.setValue("No navigation entrance is configured for the starting room.");
            return;
        }
        startRoute(start, destinationRoom);
    }

    private NavigationNode entrance(Room room) {
        return cachedNodes.stream().filter(node -> room.getId().equals(node.getAssociatedRoomId()))
                .findFirst().orElse(null);
    }

    private void startRoute(NavigationNode start, Room room) {
        if (cachedNodes.isEmpty() || cachedEdges.isEmpty()) {
            stopNavigation();
            currentInstruction.setValue("This floor needs walkable nodes and edges.");
            return;
        }
        NavigationNode dest = entrance(room);
        if (dest == null) {
            stopNavigation();
            currentInstruction.setValue("Configure a navigation entrance for the destination room.");
            return;
        }
        destinationName = room.getRoomName();
        destinationNode = dest;
        calculateAndSetRoute(start, dest, destinationName);
        isNavigating.setValue(currentRoute.getValue().isPathFound());
    }

    public void updateEstimatedPosition(PositionPrediction prediction) {
        if (prediction == null) return;

        isLowConfidence.setValue(prediction.isLowConfidence());
        if (prediction.isLowConfidence()) {
            stopNavigation();
            confidenceWarning.setValue("Position reliability is too low to navigate.");
            return;
        }
        confidenceWarning.setValue(null);

        if (Boolean.TRUE.equals(isNavigating.getValue()) && destinationNode != null) {
            checkAndRerouteIfNeeded(prediction.getEstimatedX(), prediction.getEstimatedY());
        }
    }

    private void checkAndRerouteIfNeeded(double userX, double userY) {
        RouteResult route = currentRoute.getValue();
        if (route == null || route.getPathNodes().isEmpty()) return;

        List<NavigationNode> path = route.getPathNodes();
        double closest = Double.POSITIVE_INFINITY;
        double remaining = 0.0;
        double tail = 0.0;
        int instruction = 0;
        for (int i = path.size() - 2; i >= 0; i--) {
            NavigationNode from = path.get(i);
            NavigationNode to = path.get(i + 1);
            double dx = to.getX() - from.getX();
            double dy = to.getY() - from.getY();
            double lengthSquared = dx * dx + dy * dy;
            double fraction = lengthSquared == 0 ? 0 : Math.max(0, Math.min(1,
                    ((userX - from.getX()) * dx + (userY - from.getY()) * dy) / lengthSquared));
            double offset = Math.hypot(userX - from.getX() - fraction * dx, userY - from.getY() - fraction * dy);
            double edge = routeEdgeDistance(from, to);
            if (offset < closest) {
                closest = offset;
                remaining = tail + edge * (1 - fraction);
                instruction = i + 1;
            }
            tail += edge;
        }
        if (path.size() == 1) closest = Math.hypot(userX - destinationNode.getX(), userY - destinationNode.getY());
        if (closest > 4.0) {
            NavigationNode start = nearbyNode(userX, userY);
            calculateAndSetRoute(start, destinationNode, destinationName);
            isNavigating.setValue(currentRoute.getValue().isPathFound());
            return;
        }
        if (instruction < route.getTurnByTurnInstructions().size()) {
            currentInstruction.setValue(route.getTurnByTurnInstructions().get(instruction));
        }
        remainingDistanceMeters.setValue(remaining);
        remainingSeconds.setValue((int) Math.round(remaining / 1.2));
    }

    private NavigationNode nearbyNode(double x, double y) {
        NavigationNode candidate = AStarRouter.findClosestNode(x, y, cachedNodes);
        return candidate != null && Math.hypot(x - candidate.getX(), y - candidate.getY()) <= 4.0
                ? candidate : null;
    }

    private double routeEdgeDistance(NavigationNode from, NavigationNode to) {
        return cachedEdges.stream().filter(edge ->
                (edge.getSourceNodeId().equals(from.getId()) && edge.getTargetNodeId().equals(to.getId()))
                || (edge.isBidirectional() && edge.getSourceNodeId().equals(to.getId())
                    && edge.getTargetNodeId().equals(from.getId())))
                .mapToDouble(NavigationEdge::getDistanceMeters).min()
                .orElseThrow(() -> new IllegalStateException("Route edge is missing"));
    }

    private void calculateAndSetRoute(NavigationNode start, NavigationNode goal, String destName) {
        RouteResult result = AStarRouter.findPath(start, goal, cachedNodes, cachedEdges, destName);
        currentRoute.setValue(result);
        if (result.isPathFound()) {
            remainingDistanceMeters.setValue(result.getTotalDistanceMeters());
            remainingSeconds.setValue(result.getEstimatedWalkSeconds());
            if (!result.getTurnByTurnInstructions().isEmpty()) {
                currentInstruction.setValue(result.getTurnByTurnInstructions().get(0));
            }
        } else {
            currentInstruction.setValue(start == null ? "No nearby walkable waypoint." : "No route available to destination.");
            remainingDistanceMeters.setValue(0.0);
            remainingSeconds.setValue(0);
        }
    }

    public void stopNavigation() {
        isNavigating.setValue(false);
        currentRoute.setValue(null);
        currentInstruction.setValue("Navigation ended.");
        remainingDistanceMeters.setValue(0.0);
        remainingSeconds.setValue(0);
    }
}
