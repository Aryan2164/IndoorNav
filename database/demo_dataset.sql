-- Disposable, empty indoornav_demo_db only. Apply Flyway first.
-- Do not run with mysql --force. Fixed-ID collisions must abort the transaction.
USE indoornav_demo_db;
START TRANSACTION;

INSERT INTO buildings (id, name, description, address, total_floors, is_demo)
VALUES (10001, '[DEMO] Tech Innovation Hub', 'Academic & Computer Science Research Center', 'Campus Green Block B', 1, TRUE);

INSERT INTO floors (id, building_id, floor_number, floor_name, width_meters, height_meters, grid_scale_pixels_per_meter, is_demo)
VALUES (10001, 10001, 1, 'Floor 1 - Main Floor', 60.0, 40.0, 20.0, TRUE);

INSERT INTO rooms (id, floor_id, room_number, room_name, room_type, center_x, center_y, width_meters, height_meters, door_x, door_y, description, is_demo) VALUES
(10001, 10001, 'ENTRANCE',  '[DEMO] Main Building Entrance',     'ENTRANCE',  5.0,  20.0, 6.0,  4.0,  5.0,  20.0, 'Main entrance', TRUE),
(10002, 10001, 'RECEPTION', '[DEMO] Reception and Helpdesk',     'RECEPTION', 14.0, 20.0, 8.0,  4.0,  14.0, 20.0, 'Reception desk', TRUE),
(10003, 10001, 'ROOM-101',  '[DEMO] Room 101 - Seminar Hall',    'CLASSROOM', 22.0, 30.0, 14.0, 12.0, 22.0, 22.0, 'Seminar hall', TRUE),
(10004, 10001, 'ROOM-102',  '[DEMO] Room 102 - Faculty Lounge',  'OFFICE',    36.0, 30.0, 10.0, 12.0, 36.0, 22.0, 'Faculty lounge', TRUE),
(10005, 10001, 'LAB-103',   '[DEMO] Advanced AI Laboratory',     'LAB',       50.0, 30.0, 14.0, 12.0, 50.0, 22.0, 'AI Lab', TRUE),
(10006, 10001, 'STAIRS-N',  '[DEMO] North Staircase & Fire Exit','STAIRS',    36.0, 11.0, 10.0, 10.0, 36.0, 18.0, 'North stairs', TRUE),
(10007, 10001, 'RESTROOM',  '[DEMO] Restrooms & Utility Area',   'RESTROOM',  15.0, 11.0, 10.0, 10.0, 15.0, 18.0, 'Restrooms', TRUE);

INSERT INTO reference_points (id, floor_id, point_code, x_coordinate, y_coordinate, description, is_active, is_demo) VALUES
(10001, 10001, 'P1',  5.0,  20.0, '[DEMO] Main Entrance Lobby', TRUE, TRUE),
(10002, 10001, 'P2',  14.0, 20.0, '[DEMO] Reception Counter Area', TRUE, TRUE),
(10003, 10001, 'P3',  22.0, 20.0, '[DEMO] Main Corridor West', TRUE, TRUE),
(10004, 10001, 'P4',  36.0, 20.0, '[DEMO] Main Corridor Central', TRUE, TRUE),
(10005, 10001, 'P5',  50.0, 20.0, '[DEMO] Main Corridor East', TRUE, TRUE),
(10006, 10001, 'P6',  22.0, 30.0, '[DEMO] Room 101 Center', TRUE, TRUE),
(10007, 10001, 'P7',  36.0, 30.0, '[DEMO] Room 102 Center', TRUE, TRUE),
(10008, 10001, 'P8',  50.0, 30.0, '[DEMO] AI Lab Center', TRUE, TRUE),
(10009, 10001, 'P9',  36.0, 11.0, '[DEMO] North Staircase Landing', TRUE, TRUE),
(10010, 10001, 'P10', 15.0, 11.0, '[DEMO] Restroom Hallway', TRUE, TRUE);

INSERT INTO wifi_access_points (id, bssid, ssid, frequency_mhz, building_id, floor_id, estimated_x, estimated_y, is_demo) VALUES
(10001, '00:11:22:33:44:01', 'IndoorNav-AP1-Entrance', 2412, 10001, 10001, 5.0,  20.0, TRUE),
(10002, '00:11:22:33:44:02', 'IndoorNav-AP2-West',     2437, 10001, 10001, 22.0, 20.0, TRUE),
(10003, '00:11:22:33:44:03', 'IndoorNav-AP3-Center',   5180, 10001, 10001, 36.0, 20.0, TRUE),
(10004, '00:11:22:33:44:04', 'IndoorNav-AP4-East',     5240, 10001, 10001, 50.0, 20.0, TRUE),
(10005, '00:11:22:33:44:05', 'IndoorNav-AP5-Seminar',  2462, 10001, 10001, 22.0, 30.0, TRUE),
(10006, '00:11:22:33:44:06', 'IndoorNav-AP6-Lab',      5745, 10001, 10001, 50.0, 30.0, TRUE);

INSERT INTO navigation_nodes (id, floor_id, node_code, node_type, x_coordinate, y_coordinate, label, associated_room_id, is_demo) VALUES
(10001, 10001, 'N1',  'ENTRANCE',  5.0,  20.0, '[DEMO] Main Entrance',   10001, TRUE),
(10002, 10001, 'N2',  'CORRIDOR',  14.0, 20.0, '[DEMO] Reception',       10002, TRUE),
(10003, 10001, 'N3',  'CORRIDOR',  22.0, 20.0, '[DEMO] West Junction',   NULL,  TRUE),
(10004, 10001, 'N4',  'CORRIDOR',  36.0, 20.0, '[DEMO] Central Junction',NULL,  TRUE),
(10005, 10001, 'N5',  'CORRIDOR',  50.0, 20.0, '[DEMO] East Junction',   NULL,  TRUE),
(10006, 10001, 'N6',  'ROOM_DOOR', 22.0, 22.0, '[DEMO] Room 101 Door',   10003, TRUE),
(10007, 10001, 'N7',  'ROOM_DOOR', 36.0, 22.0, '[DEMO] Room 102 Door',   10004, TRUE),
(10008, 10001, 'N8',  'ROOM_DOOR', 50.0, 22.0, '[DEMO] AI Lab Door',     10005, TRUE),
(10009, 10001, 'N9',  'ROOM_DOOR', 36.0, 18.0, '[DEMO] Stairs Door',     10006, TRUE),
(10010, 10001, 'N10', 'ROOM_DOOR', 15.0, 18.0, '[DEMO] Restroom Door',   10007, TRUE),
(10011, 10001, 'N11', 'CORRIDOR',  22.0, 30.0, '[DEMO] Room 101 Center', 10003, TRUE),
(10012, 10001, 'N12', 'CORRIDOR',  36.0, 30.0, '[DEMO] Room 102 Center', 10004, TRUE),
(10013, 10001, 'N13', 'CORRIDOR',  50.0, 30.0, '[DEMO] AI Lab Center',   10005, TRUE),
(10014, 10001, 'N14', 'STAIRS',    36.0, 11.0, '[DEMO] Stairs Inside',   10006, TRUE),
(10015, 10001, 'N15', 'CORRIDOR',  15.0, 11.0, '[DEMO] Restroom Inside', 10007, TRUE);

INSERT INTO navigation_edges (id, source_node_id, target_node_id, distance_meters, is_bidirectional, is_accessible, is_demo) VALUES
(10001, 10001, 10002, 9.0,  TRUE, TRUE,  TRUE),
(10002, 10002, 10003, 8.0,  TRUE, TRUE,  TRUE),
(10003, 10003, 10004, 14.0, TRUE, TRUE,  TRUE),
(10004, 10004, 10005, 14.0, TRUE, TRUE,  TRUE),
(10005, 10002, 10010, 2.2,  TRUE, TRUE,  TRUE),
(10006, 10010, 10015, 7.0,  TRUE, TRUE,  TRUE),
(10007, 10003, 10006, 2.0,  TRUE, TRUE,  TRUE),
(10008, 10006, 10011, 8.0,  TRUE, TRUE,  TRUE),
(10009, 10004, 10007, 2.0,  TRUE, TRUE,  TRUE),
(10010, 10007, 10012, 8.0,  TRUE, TRUE,  TRUE),
(10011, 10004, 10009, 2.0,  TRUE, FALSE, TRUE),
(10012, 10009, 10014, 7.0,  TRUE, FALSE, TRUE),
(10013, 10005, 10008, 2.0,  TRUE, TRUE,  TRUE),
(10014, 10008, 10013, 8.0,  TRUE, TRUE,  TRUE);
COMMIT;
