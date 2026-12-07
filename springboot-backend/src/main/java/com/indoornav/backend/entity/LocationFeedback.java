package com.indoornav.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "location_feedback")
public class LocationFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "floor_id", nullable = false)
    private Long floorId;

    @Column(name = "predicted_x", nullable = false)
    private double predictedX;

    @Column(name = "predicted_y", nullable = false)
    private double predictedY;

    @Column(name = "actual_x", nullable = false)
    private double actualX;

    @Column(name = "actual_y", nullable = false)
    private double actualY;

    @Column(name = "error_distance_meters")
    private Double errorDistanceMeters;

    @Column(name = "scan_data_json", nullable = false, columnDefinition = "LONGTEXT")
    private String scanDataJson;

    @Column(nullable = false, length = 30)
    private String status = "PENDING_VERIFICATION"; // PENDING_VERIFICATION, APPROVED, REJECTED

    @Column(name = "user_comment", columnDefinition = "TEXT")
    private String userComment;

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    public LocationFeedback() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public double getPredictedX() { return predictedX; }
    public void setPredictedX(double predictedX) { this.predictedX = predictedX; }

    public double getPredictedY() { return predictedY; }
    public void setPredictedY(double predictedY) { this.predictedY = predictedY; }

    public double getActualX() { return actualX; }
    public void setActualX(double actualX) { this.actualX = actualX; }

    public double getActualY() { return actualY; }
    public void setActualY(double actualY) { this.actualY = actualY; }

    public Double getErrorDistanceMeters() { return errorDistanceMeters; }
    public void setErrorDistanceMeters(Double errorDistanceMeters) { this.errorDistanceMeters = errorDistanceMeters; }

    public String getScanDataJson() { return scanDataJson; }
    public void setScanDataJson(String scanDataJson) { this.scanDataJson = scanDataJson; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getUserComment() { return userComment; }
    public void setUserComment(String userComment) { this.userComment = userComment; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
}
