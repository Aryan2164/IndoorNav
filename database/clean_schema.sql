-- =============================================================================
-- IndoorNav - Clean Production Database Schema (MySQL 8.0+)
-- Contains ONLY table definitions and integrity constraints — NO demo data.
-- =============================================================================

CREATE DATABASE IF NOT EXISTS indoornav_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE indoornav_db;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    role VARCHAR(30) NOT NULL DEFAULT 'ROLE_USER',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS buildings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    address VARCHAR(255),
    total_floors INT NOT NULL DEFAULT 1,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_buildings_is_demo (is_demo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS floors (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    building_id BIGINT NOT NULL,
    floor_number INT NOT NULL,
    floor_name VARCHAR(100) NOT NULL,
    width_meters DOUBLE NOT NULL DEFAULT 60.0,
    height_meters DOUBLE NOT NULL DEFAULT 40.0,
    map_image_url VARCHAR(255),
    grid_scale_pixels_per_meter DOUBLE NOT NULL DEFAULT 20.0,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_floors_building FOREIGN KEY (building_id) REFERENCES buildings(id) ON DELETE CASCADE,
    CONSTRAINT uk_building_floor UNIQUE (building_id, floor_number),
    CONSTRAINT chk_floor_width CHECK (width_meters > 0),
    CONSTRAINT chk_floor_height CHECK (height_meters > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS rooms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    floor_id BIGINT NOT NULL,
    room_number VARCHAR(50) NOT NULL,
    room_name VARCHAR(150) NOT NULL,
    room_type VARCHAR(50) NOT NULL DEFAULT 'OFFICE',
    center_x DOUBLE NOT NULL,
    center_y DOUBLE NOT NULL,
    width_meters DOUBLE NOT NULL DEFAULT 8.0,
    height_meters DOUBLE NOT NULL DEFAULT 6.0,
    door_x DOUBLE NOT NULL,
    door_y DOUBLE NOT NULL,
    description TEXT,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rooms_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE CASCADE,
    CONSTRAINT uk_floor_room_number UNIQUE (floor_id, room_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS reference_points (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    floor_id BIGINT NOT NULL,
    point_code VARCHAR(50) NOT NULL,
    x_coordinate DOUBLE NOT NULL,
    y_coordinate DOUBLE NOT NULL,
    description VARCHAR(200),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ref_points_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE CASCADE,
    CONSTRAINT uk_floor_point_code UNIQUE (floor_id, point_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS wifi_access_points (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bssid VARCHAR(32) NOT NULL UNIQUE,
    ssid VARCHAR(100),
    frequency_mhz INT,
    building_id BIGINT,
    floor_id BIGINT,
    estimated_x DOUBLE,
    estimated_y DOUBLE,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    last_seen_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_wap_building FOREIGN KEY (building_id) REFERENCES buildings(id) ON DELETE SET NULL,
    CONSTRAINT fk_wap_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS fingerprint_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_uuid VARCHAR(64) NOT NULL UNIQUE,
    client_upload_id VARCHAR(64) UNIQUE,
    building_id BIGINT NOT NULL,
    floor_id BIGINT NOT NULL,
    reference_point_id BIGINT NOT NULL,
    collector_name VARCHAR(100),
    device_model VARCHAR(100),
    notes TEXT,
    sample_count INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fps_building FOREIGN KEY (building_id) REFERENCES buildings(id) ON DELETE CASCADE,
    CONSTRAINT fk_fps_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE CASCADE,
    CONSTRAINT fk_fps_ref_point FOREIGN KEY (reference_point_id) REFERENCES reference_points(id) ON DELETE CASCADE,
    INDEX idx_fps_is_demo (is_demo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS fingerprint_readings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    reference_point_id BIGINT NOT NULL,
    bssid VARCHAR(32) NOT NULL,
    rssi INT NOT NULL,
    frequency_mhz INT,
    timestamp_millis BIGINT NOT NULL,
    scan_uuid VARCHAR(64) NOT NULL,
    measured_at TIMESTAMP NULL,
    uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_verified BOOLEAN NOT NULL DEFAULT FALSE,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fpr_session FOREIGN KEY (session_id) REFERENCES fingerprint_sessions(id) ON DELETE CASCADE,
    CONSTRAINT fk_fpr_ref_point FOREIGN KEY (reference_point_id) REFERENCES reference_points(id) ON DELETE CASCADE,
    CONSTRAINT chk_rssi_range CHECK (rssi BETWEEN -110 AND -15),
    INDEX idx_fpr_ref_point (reference_point_id),
    INDEX idx_fpr_bssid (bssid),
    INDEX idx_fpr_scan_uuid (scan_uuid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS navigation_nodes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    floor_id BIGINT NOT NULL,
    node_code VARCHAR(50) NOT NULL,
    node_type VARCHAR(30) NOT NULL DEFAULT 'CORRIDOR',
    x_coordinate DOUBLE NOT NULL,
    y_coordinate DOUBLE NOT NULL,
    label VARCHAR(100),
    associated_room_id BIGINT,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_nodes_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE CASCADE,
    CONSTRAINT fk_nodes_room FOREIGN KEY (associated_room_id) REFERENCES rooms(id) ON DELETE SET NULL,
    CONSTRAINT uk_floor_node_code UNIQUE (floor_id, node_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS navigation_edges (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_node_id BIGINT NOT NULL,
    target_node_id BIGINT NOT NULL,
    distance_meters DOUBLE NOT NULL,
    is_bidirectional BOOLEAN NOT NULL DEFAULT TRUE,
    is_accessible BOOLEAN NOT NULL DEFAULT TRUE,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_edges_source FOREIGN KEY (source_node_id) REFERENCES navigation_nodes(id) ON DELETE CASCADE,
    CONSTRAINT fk_edges_target FOREIGN KEY (target_node_id) REFERENCES navigation_nodes(id) ON DELETE CASCADE,
    CONSTRAINT uk_edge_pair UNIQUE (source_node_id, target_node_id),
    CONSTRAINT chk_edge_dist CHECK (distance_meters > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS location_feedback (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    floor_id BIGINT NOT NULL,
    predicted_x DOUBLE NOT NULL,
    predicted_y DOUBLE NOT NULL,
    actual_x DOUBLE NOT NULL,
    actual_y DOUBLE NOT NULL,
    error_distance_meters DOUBLE,
    scan_data_json LONGTEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_VERIFICATION',
    user_comment TEXT,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP NULL,
    CONSTRAINT fk_feedback_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ml_model_versions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    version_tag VARCHAR(50) NOT NULL UNIQUE,
    algorithm VARCHAR(50) NOT NULL DEFAULT 'KNN',
    k_neighbors INT NOT NULL DEFAULT 3,
    accuracy DOUBLE NOT NULL,
    mean_error_meters DOUBLE NOT NULL,
    median_error_meters DOUBLE NOT NULL,
    p90_error_meters DOUBLE NOT NULL,
    total_training_samples INT NOT NULL,
    model_file_path VARCHAR(255) NOT NULL,
    feature_meta_path VARCHAR(255) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT FALSE,
    floor_id BIGINT NULL,
    dataset_mode VARCHAR(20) NOT NULL DEFAULT 'REAL',
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ml_floor FOREIGN KEY (floor_id) REFERENCES floors(id) ON DELETE SET NULL,
    INDEX idx_ml_floor_active (floor_id, is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
