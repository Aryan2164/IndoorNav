package com.indoornav.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class NavigationNodeDto {
    private Long id;
    @NotNull(message = "Floor ID is required")
    private Long floorId;
    @NotBlank(message = "Node code is required")
    private String nodeCode;
    private String nodeType = "CORRIDOR";
    @Min(value = 0, message = "X coordinate must be >= 0")
    private double x;
    @Min(value = 0, message = "Y coordinate must be >= 0")
    private double y;
    private String label;
    private Long associatedRoomId;
    private boolean demo = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public String getNodeCode() { return nodeCode; }
    public void setNodeCode(String nodeCode) { this.nodeCode = nodeCode; }
    public String getNodeType() { return nodeType; }
    public void setNodeType(String nodeType) { this.nodeType = nodeType; }
    public double getX() { return x; }
    public void setX(double x) { this.x = x; }
    public double getY() { return y; }
    public void setY(double y) { this.y = y; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public Long getAssociatedRoomId() { return associatedRoomId; }
    public void setAssociatedRoomId(Long associatedRoomId) { this.associatedRoomId = associatedRoomId; }
    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }
}
