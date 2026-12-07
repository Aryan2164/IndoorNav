package com.indoornav.util;

public class Constants {
    public static final String PREF_KEY_SERVER_URL = "server_base_url";
    public static final String PREF_KEY_DEMO_MODE = "demo_mode_enabled";

    // Intent extras
    public static final String EXTRA_BUILDING_ID = "extra_building_id";
    public static final String EXTRA_FLOOR_ID = "extra_floor_id";
    public static final String EXTRA_DESTINATION_ROOM_ID = "extra_dest_room_id";
    public static final String EXTRA_DESTINATION_NAME = "extra_dest_name";
    public static final String EXTRA_DESTINATION_X = "extra_dest_x";
    public static final String EXTRA_DESTINATION_Y = "extra_dest_y";

    // Wi-Fi Scanning Limits
    public static final int SCAN_TIMEOUT_MS = 10000;
    public static final int SAMPLES_PER_CALIBRATION_POINT = 25;
}
