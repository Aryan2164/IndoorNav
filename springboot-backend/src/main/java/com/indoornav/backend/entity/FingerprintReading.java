package com.indoornav.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "fingerprint_readings", indexes = {
    @Index(name = "idx_fpr_ref_point", columnList = "reference_point_id"),
    @Index(name = "idx_fpr_bssid", columnList = "bssid"),
    @Index(name = "idx_fpr_scan_uuid", columnList = "scan_uuid")
})
public class FingerprintReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    @JsonIgnore
    private FingerprintSession session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reference_point_id", nullable = false)
    private ReferencePoint referencePoint;

    @Column(nullable = false, length = 32)
    private String bssid;

    @Column(nullable = false)
    private int rssi;

    private String ssid;

    @Column(name = "observed_at_millis")
    private Long observedAtMillis;

    @Column(name = "frequency_mhz")
    private Integer frequencyMhz;

    @Column(name = "timestamp_millis", nullable = false)
    private long timestampMillis;

    @Column(name = "scan_uuid", nullable = false, length = 64)
    private String scanUuid = "";

    @Column(name = "measured_at")
    private LocalDateTime measuredAt;

    @Column(name = "uploaded_at")
    private LocalDateTime uploadedAt = LocalDateTime.now();

    @Column(name = "is_verified", nullable = false)
    private boolean verified = false;

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public FingerprintReading() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public FingerprintSession getSession() { return session; }
    public void setSession(FingerprintSession session) { this.session = session; }

    public ReferencePoint getReferencePoint() { return referencePoint; }
    public void setReferencePoint(ReferencePoint referencePoint) { this.referencePoint = referencePoint; }

    public String getBssid() { return bssid; }
    public void setBssid(String bssid) { this.bssid = bssid; }

    public int getRssi() { return rssi; }
    public void setRssi(int rssi) { this.rssi = rssi; }

    public String getSsid() { return ssid; }
    public void setSsid(String ssid) { this.ssid = ssid; }
    public Long getObservedAtMillis() { return observedAtMillis; }
    public void setObservedAtMillis(Long observedAtMillis) { this.observedAtMillis = observedAtMillis; }
    public Integer getFrequencyMhz() { return frequencyMhz; }
    public void setFrequencyMhz(Integer frequencyMhz) { this.frequencyMhz = frequencyMhz; }

    public long getTimestampMillis() { return timestampMillis; }
    public void setTimestampMillis(long timestampMillis) { this.timestampMillis = timestampMillis; }

    public boolean isVerified() { return verified; }
    public void setVerified(boolean verified) { this.verified = verified; }

    public String getScanUuid() { return scanUuid; }
    public void setScanUuid(String scanUuid) { this.scanUuid = scanUuid; }

    public LocalDateTime getMeasuredAt() { return measuredAt; }
    public void setMeasuredAt(LocalDateTime measuredAt) { this.measuredAt = measuredAt; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
