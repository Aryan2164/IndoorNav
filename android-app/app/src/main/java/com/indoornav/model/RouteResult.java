package com.indoornav.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class RouteResult implements Serializable {
    private boolean pathFound;
    private double totalDistanceMeters;
    private int estimatedWalkSeconds;
    private List<NavigationNode> pathNodes = new ArrayList<>();
    private List<String> turnByTurnInstructions = new ArrayList<>();
    private String destinationName;
    private String message;

    public RouteResult() {}

    public boolean isPathFound() { return pathFound; }
    public void setPathFound(boolean pathFound) { this.pathFound = pathFound; }
    public double getTotalDistanceMeters() { return totalDistanceMeters; }
    public void setTotalDistanceMeters(double totalDistanceMeters) { this.totalDistanceMeters = totalDistanceMeters; }
    public int getEstimatedWalkSeconds() { return estimatedWalkSeconds; }
    public void setEstimatedWalkSeconds(int estimatedWalkSeconds) { this.estimatedWalkSeconds = estimatedWalkSeconds; }
    public List<NavigationNode> getPathNodes() { return pathNodes; }
    public void setPathNodes(List<NavigationNode> pathNodes) { this.pathNodes = pathNodes; }
    public List<String> getTurnByTurnInstructions() { return turnByTurnInstructions; }
    public void setTurnByTurnInstructions(List<String> turnByTurnInstructions) { this.turnByTurnInstructions = turnByTurnInstructions; }
    public String getDestinationName() { return destinationName; }
    public void setDestinationName(String destinationName) { this.destinationName = destinationName; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
