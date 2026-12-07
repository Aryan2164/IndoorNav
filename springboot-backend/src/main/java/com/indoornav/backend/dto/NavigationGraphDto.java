package com.indoornav.backend.dto;

import java.util.List;

public class NavigationGraphDto {
    private int componentCount;

    public int getComponentCount() { return componentCount; }
    public void setComponentCount(int count) { componentCount = count; }
    private Long floorId;
    private List<NodeDto> nodes;
    private List<EdgeDto> edges;

    public static class NodeDto {
        private Long id;
        private String nodeCode;
        private String nodeType;
        private double x;
        private double y;
        private String label;
        private Long associatedRoomId;

        public NodeDto() {}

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

    public static class EdgeDto {
        private Long id;
        private Long sourceNodeId;
        private Long targetNodeId;
        private double distanceMeters;
        private boolean bidirectional;
        private boolean accessible;

        public EdgeDto() {}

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

    public NavigationGraphDto() {}

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public List<NodeDto> getNodes() { return nodes; }
    public void setNodes(List<NodeDto> nodes) { this.nodes = nodes; }
    public List<EdgeDto> getEdges() { return edges; }
    public void setEdges(List<EdgeDto> edges) { this.edges = edges; }
}
