-- =============================================================================
-- IndoorNav V2: Demo/Real Segregation, Scan Grouping, Idempotency & Constraints
-- Non-destructive migration safe for existing MySQL 8.0+ databases.
-- =============================================================================

-- 1. Fix default user role from ROLE_ADMIN to ROLE_USER
ALTER TABLE users MODIFY COLUMN role VARCHAR(30) NOT NULL DEFAULT 'ROLE_USER';

-- 2. Add is_demo flag across all domain tables (defaults to FALSE for real data)
ALTER TABLE buildings            ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE floors               ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE rooms                ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE reference_points     ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE wifi_access_points   ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE fingerprint_sessions ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE fingerprint_readings ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE navigation_nodes     ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE navigation_edges     ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE location_feedback    ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE ml_model_versions    ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT FALSE;

-- 3. Add idempotency key to fingerprint_sessions
ALTER TABLE fingerprint_sessions
    ADD COLUMN client_upload_id VARCHAR(64) NULL,
    ADD CONSTRAINT uk_fps_client_upload_id UNIQUE (client_upload_id);

-- 4. Add scan_uuid, measured_at, uploaded_at to fingerprint_readings & fix is_verified default
ALTER TABLE fingerprint_readings
    ADD COLUMN scan_uuid VARCHAR(64) NOT NULL DEFAULT '',
    ADD COLUMN measured_at TIMESTAMP NULL,
    ADD COLUMN uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    MODIFY COLUMN is_verified BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE fingerprint_readings
SET scan_uuid = UUID()
WHERE scan_uuid = '' OR scan_uuid IS NULL;

CREATE INDEX idx_fpr_scan_uuid ON fingerprint_readings (scan_uuid);

-- 5. Add floor_id and dataset_mode to ml_model_versions
ALTER TABLE ml_model_versions
    ADD COLUMN floor_id BIGINT NULL,
    ADD COLUMN dataset_mode VARCHAR(20) NOT NULL DEFAULT 'REAL',
    ADD CONSTRAINT fk_ml_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE SET NULL;

CREATE INDEX idx_ml_floor_active ON ml_model_versions (floor_id, is_active);

-- 6. Room uniqueness per floor
ALTER TABLE rooms
    ADD CONSTRAINT uk_floor_room_number UNIQUE (floor_id, room_number);

-- 7. Domain integrity check constraints
ALTER TABLE floors
    ADD CONSTRAINT chk_floor_width  CHECK (width_meters > 0),
    ADD CONSTRAINT chk_floor_height CHECK (height_meters > 0);

ALTER TABLE navigation_edges
    ADD CONSTRAINT chk_edge_dist CHECK (distance_meters > 0);

ALTER TABLE fingerprint_readings
    ADD CONSTRAINT chk_rssi_range CHECK (rssi BETWEEN -110 AND -15);

-- 8. Indexes for mode filtering
CREATE INDEX idx_buildings_is_demo ON buildings (is_demo);
CREATE INDEX idx_fps_is_demo       ON fingerprint_sessions (is_demo);
