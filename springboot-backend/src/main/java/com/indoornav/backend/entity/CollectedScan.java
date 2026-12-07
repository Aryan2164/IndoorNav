package com.indoornav.backend.entity;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "collected_scans", indexes = @Index(name = "idx_collected_scans_session", columnList = "session_id"))
public class CollectedScan implements Persistable<String> {
    @Id
    @Column(name = "scan_id", length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private FingerprintSession session;

    @Column(name = "timestamp_millis", nullable = false)
    private long timestampMillis;

    @Override public String getId() { return id; }
    @Override public boolean isNew() { return true; }

    protected CollectedScan() {}

    public CollectedScan(String id, FingerprintSession session, long timestampMillis) {
        this.id = id;
        this.session = session;
        this.timestampMillis = timestampMillis;
    }
}
