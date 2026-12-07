package com.indoornav.backend.dto;

import java.util.List;

public class RouteResponse {
    private boolean pathFound;
    private double totalDistanceMeters;
    private int estimatedWalkSeconds;
    private List<RouteNodeDto> pathNodes;
    private List<String> turnByTurnInstructions;
    private String destinationName;
    private String message;

    public RouteResponse() {}

    public boolean isPathFound() { return pathFound; }
    public void setPathFound(boolean pathFound) { this.pathFound = pathFound; }

    public double getTotalDistanceMeters() { return totalDistanceMeters; }
    public void setTotalDistanceMeters(double totalDistanceMeters) { this.totalDistanceMeters = totalDistanceMeters; }

    public int getEstimatedWalkSeconds() { return estimatedWalkSeconds; }
    public void setEstimatedWalkSeconds(int estimatedWalkSeconds) { this.estimatedWalkSeconds = estimatedWalkSeconds; }

    public List<RouteNodeDto> getPathNodes() { return pathNodes; }
    public void setPathNodes(List<RouteNodeDto> pathNodes) { this.pathNodes = pathNodes; }

    public List<String> getTurnByTurnInstructions() { return turnByTurnInstructions; }
    public void setTurnByTurnInstructions(List<String> turnByTurnInstructions) { this.turnByTurnInstructions = turnByTurnInstructions; }

    public String getDestinationName() { return destinationName; }
    public void setDestinationName(String destinationName) { this.destinationName = destinationName; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
