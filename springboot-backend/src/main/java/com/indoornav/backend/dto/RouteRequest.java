package com.indoornav.backend.dto;

import jakarta.validation.constraints.NotNull;

public class RouteRequest {
    @NotNull(message = "Floor ID is required")
    private Long floorId;
    private Double startX;
    private Double startY;
    private Long startNodeId;
    private Long destinationRoomId;
    private Long destinationNodeId;
    private boolean accessibleOnly = false;

    public RouteRequest() {}

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public Double getStartX() { return startX; }
    public void setStartX(Double startX) { this.startX = startX; }

    public Double getStartY() { return startY; }
    public void setStartY(Double startY) { this.startY = startY; }

    public Long getStartNodeId() { return startNodeId; }
    public void setStartNodeId(Long startNodeId) { this.startNodeId = startNodeId; }

    public Long getDestinationRoomId() { return destinationRoomId; }
    public void setDestinationRoomId(Long destinationRoomId) { this.destinationRoomId = destinationRoomId; }

    public Long getDestinationNodeId() { return destinationNodeId; }
    public void setDestinationNodeId(Long destinationNodeId) { this.destinationNodeId = destinationNodeId; }

    public boolean isAccessibleOnly() { return accessibleOnly; }
    public void setAccessibleOnly(boolean accessibleOnly) { this.accessibleOnly = accessibleOnly; }
}
