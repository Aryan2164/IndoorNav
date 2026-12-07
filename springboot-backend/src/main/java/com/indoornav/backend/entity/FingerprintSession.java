package com.indoornav.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fingerprint_sessions")
public class FingerprintSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_uuid", nullable = false, unique = true, length = 64)
    private String sessionUuid;

    @Column(name = "client_upload_id", unique = true, length = 64)
    private String clientUploadId;

    @Column(name = "building_id", nullable = false)
    private Long buildingId;

    @Column(name = "floor_id", nullable = false)
    private Long floorId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reference_point_id", nullable = false)
    private ReferencePoint referencePoint;

    @Column(name = "collector_name", length = 100)
    private String collectorName;

    @Column(name = "device_model", length = 100)
    private String deviceModel;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "sample_count", nullable = false)
    private int sampleCount = 0;

    @Column(nullable = false, length = 30)
    private String status = "COMPLETED"; // IN_PROGRESS, COMPLETED, VERIFIED, REJECTED

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FingerprintReading> readings = new ArrayList<>();

    public FingerprintSession() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSessionUuid() { return sessionUuid; }
    public void setSessionUuid(String sessionUuid) { this.sessionUuid = sessionUuid; }

    public String getClientUploadId() { return clientUploadId; }
    public void setClientUploadId(String clientUploadId) { this.clientUploadId = clientUploadId; }

    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public ReferencePoint getReferencePoint() { return referencePoint; }
    public void setReferencePoint(ReferencePoint referencePoint) { this.referencePoint = referencePoint; }

    public String getCollectorName() { return collectorName; }
    public void setCollectorName(String collectorName) { this.collectorName = collectorName; }

    public String getDeviceModel() { return deviceModel; }
    public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public int getSampleCount() { return sampleCount; }
    public void setSampleCount(int sampleCount) { this.sampleCount = sampleCount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public List<FingerprintReading> getReadings() { return readings; }
    public void setReadings(List<FingerprintReading> readings) { this.readings = readings; }
}
