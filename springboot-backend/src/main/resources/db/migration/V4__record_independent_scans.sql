CREATE TABLE collected_scans (
    scan_id VARCHAR(64) PRIMARY KEY,
    session_id BIGINT NOT NULL,
    timestamp_millis BIGINT NOT NULL,
    CONSTRAINT fk_collected_scan_session FOREIGN KEY (session_id) REFERENCES fingerprint_sessions(id) ON DELETE CASCADE,
    INDEX idx_collected_scans_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE fingerprint_readings
    ADD COLUMN ssid VARCHAR(255) NULL,
    ADD COLUMN observed_at_millis BIGINT NULL;

ALTER TABLE wifi_access_points
    DROP INDEX bssid,
    ADD CONSTRAINT uk_wap_bssid_mode UNIQUE (bssid, is_demo);
