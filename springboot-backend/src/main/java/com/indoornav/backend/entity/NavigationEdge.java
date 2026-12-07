package com.indoornav.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "navigation_edges", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"source_node_id", "target_node_id"})
})
public class NavigationEdge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "source_node_id", nullable = false)
    private NavigationNode sourceNode;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "target_node_id", nullable = false)
    private NavigationNode targetNode;

    @Column(name = "distance_meters", nullable = false)
    private double distanceMeters;

    @Column(name = "is_bidirectional", nullable = false)
    private boolean bidirectional = true;

    @Column(name = "is_accessible", nullable = false)
    private boolean accessible = true;

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public NavigationEdge() {}

    public NavigationEdge(NavigationNode sourceNode, NavigationNode targetNode, double distanceMeters, boolean bidirectional, boolean accessible) {
        this.sourceNode = sourceNode;
        this.targetNode = targetNode;
        this.distanceMeters = distanceMeters;
        this.bidirectional = bidirectional;
        this.accessible = accessible;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public NavigationNode getSourceNode() { return sourceNode; }
    public void setSourceNode(NavigationNode sourceNode) { this.sourceNode = sourceNode; }

    public NavigationNode getTargetNode() { return targetNode; }
    public void setTargetNode(NavigationNode targetNode) { this.targetNode = targetNode; }

    public double getDistanceMeters() { return distanceMeters; }
    public void setDistanceMeters(double distanceMeters) { this.distanceMeters = distanceMeters; }

    public boolean isBidirectional() { return bidirectional; }
    public void setBidirectional(boolean bidirectional) { this.bidirectional = bidirectional; }

    public boolean isAccessible() { return accessible; }
    public void setAccessible(boolean accessible) { this.accessible = accessible; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
