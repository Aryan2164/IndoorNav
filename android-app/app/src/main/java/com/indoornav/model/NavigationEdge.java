package com.indoornav.model;

import java.io.Serializable;

public class NavigationEdge implements Serializable {
    private Long id;
    private Long sourceNodeId;
    private Long targetNodeId;
    private double distanceMeters;
    private boolean bidirectional;
    private boolean accessible;

    public NavigationEdge() {}

    public NavigationEdge(Long id, Long sourceNodeId, Long targetNodeId, double distanceMeters, boolean bidirectional, boolean accessible) {
        this.id = id;
        this.sourceNodeId = sourceNodeId;
        this.targetNodeId = targetNodeId;
        this.distanceMeters = distanceMeters;
        this.bidirectional = bidirectional;
        this.accessible = accessible;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSourceNodeId() { return sourceNodeId; }
    public void setSourceNodeId(Long sourceNodeId) { this.sourceNodeId = sourceNodeId; }
    public Long getTargetNodeId() { return targetNodeId; }
    public void setTargetNodeId(Long targetNodeId) { this.targetNodeId = targetNodeId; }
    public double getDistanceMeters() { return distanceMeters; }
    public void setDistanceMeters(double distanceMeters) { this.distanceMeters = distanceMeters; }
    public boolean isBidirectional() { return bidirectional; }
    public void setBidirectional(boolean bidirectional) { this.bidirectional = bidirectional; }
    public boolean isAccessible() { return accessible; }
    public void setAccessible(boolean accessible) { this.accessible = accessible; }
}
