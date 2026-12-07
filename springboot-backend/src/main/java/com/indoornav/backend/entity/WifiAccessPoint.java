package com.indoornav.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "wifi_access_points", uniqueConstraints =
        @UniqueConstraint(name = "uk_wap_bssid_mode", columnNames = {"bssid", "is_demo"}))
public class WifiAccessPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String bssid;

    @Column(length = 100)
    private String ssid;

    @Column(name = "frequency_mhz")
    private Integer frequencyMhz;

    @Column(name = "building_id")
    private Long buildingId;

    @Column(name = "floor_id")
    private Long floorId;

    @Column(name = "estimated_x")
    private Double estimatedX;

    @Column(name = "estimated_y")
    private Double estimatedY;

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt = LocalDateTime.now();

    public WifiAccessPoint() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getBssid() { return bssid; }
    public void setBssid(String bssid) { this.bssid = bssid; }

    public String getSsid() { return ssid; }
    public void setSsid(String ssid) { this.ssid = ssid; }

    public Integer getFrequencyMhz() { return frequencyMhz; }
    public void setFrequencyMhz(Integer frequencyMhz) { this.frequencyMhz = frequencyMhz; }

    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public Double getEstimatedX() { return estimatedX; }
    public void setEstimatedX(Double estimatedX) { this.estimatedX = estimatedX; }

    public Double getEstimatedY() { return estimatedY; }
    public void setEstimatedY(Double estimatedY) { this.estimatedY = estimatedY; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(LocalDateTime lastSeenAt) { this.lastSeenAt = lastSeenAt; }
}
