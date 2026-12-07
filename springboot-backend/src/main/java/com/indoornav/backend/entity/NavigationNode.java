package com.indoornav.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "navigation_nodes", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"floor_id", "node_code"})
})
public class NavigationNode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "floor_id", nullable = false)
    @JsonIgnore
    private Floor floor;

    @Column(name = "node_code", nullable = false, length = 50)
    private String nodeCode;

    @Column(name = "node_type", nullable = false, length = 30)
    private String nodeType = "CORRIDOR"; // CORRIDOR, ROOM_DOOR, ENTRANCE, STAIRS, ELEVATOR

    @Column(name = "x_coordinate", nullable = false)
    private double xCoordinate;

    @Column(name = "y_coordinate", nullable = false)
    private double yCoordinate;

    @Column(length = 100)
    private String label;

    @Column(name = "associated_room_id")
    private Long associatedRoomId;

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public NavigationNode() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Floor getFloor() { return floor; }
    public void setFloor(Floor floor) { this.floor = floor; }

    public String getNodeCode() { return nodeCode; }
    public void setNodeCode(String nodeCode) { this.nodeCode = nodeCode; }

    public String getNodeType() { return nodeType; }
    public void setNodeType(String nodeType) { this.nodeType = nodeType; }

    public double getXCoordinate() { return xCoordinate; }
    public void setXCoordinate(double xCoordinate) { this.xCoordinate = xCoordinate; }

    public double getYCoordinate() { return yCoordinate; }
    public void setYCoordinate(double yCoordinate) { this.yCoordinate = yCoordinate; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public Long getAssociatedRoomId() { return associatedRoomId; }
    public void setAssociatedRoomId(Long associatedRoomId) { this.associatedRoomId = associatedRoomId; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
