package com.indoornav.model;

import java.io.Serializable;

public class NavigationNode implements Serializable {
    private Long id;
    private String nodeCode;
    private String nodeType;
    private double x;
    private double y;
    private String label;
    private Long associatedRoomId;

    public NavigationNode() {}

    public NavigationNode(Long id, String nodeCode, String nodeType, double x, double y, String label, Long associatedRoomId) {
        this.id = id;
        this.nodeCode = nodeCode;
        this.nodeType = nodeType;
        this.x = x;
        this.y = y;
        this.label = label;
        this.associatedRoomId = associatedRoomId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
}
