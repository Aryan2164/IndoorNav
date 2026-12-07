import math
import random
import argparse
from pathlib import Path
import json

parser = argparse.ArgumentParser(description="Generate a disposable synthetic Wi-Fi CSV.")
parser.add_argument("--output", type=Path, required=True, help="New output CSV. Existing files are never overwritten.")
args = parser.parse_args()
random.seed(42)

# Reference Points: code -> (x, y, description, room_code)
REF_POINTS = [
    ("P1", 5.0, 20.0, "Main Entrance - Lobby", "ENTRANCE"),
    ("P2", 14.0, 20.0, "Reception Counter Area", "RECEPTION"),
    ("P3", 22.0, 20.0, "Main Corridor West near Room 101", "CORRIDOR_W"),
    ("P4", 36.0, 20.0, "Main Corridor Central near Stairs", "CORRIDOR_C"),
    ("P5", 50.0, 20.0, "Main Corridor East near AI Lab", "CORRIDOR_E"),
    ("P6", 22.0, 30.0, "Room 101 - Seminar Hall Center", "ROOM_101"),
    ("P7", 36.0, 30.0, "Room 102 - Faculty Lounge Center", "ROOM_102"),
    ("P8", 50.0, 30.0, "Advanced AI Laboratory Center", "ROOM_LAB"),
    ("P9", 36.0, 11.0, "North Staircase Landing 1st Floor", "STAIRS"),
    ("P10", 15.0, 11.0, "Restroom and Utility Hallway", "RESTROOM"),
]

# Wi-Fi Access Points: bssid, ssid, freq, x, y
APS = [
    ("00:11:22:33:44:01", "IndoorNav-AP1-Entrance", 2412, 5.0, 20.0),
    ("00:11:22:33:44:02", "IndoorNav-AP2-West", 2437, 22.0, 20.0),
    ("00:11:22:33:44:03", "IndoorNav-AP3-Center", 5180, 36.0, 20.0),
    ("00:11:22:33:44:04", "IndoorNav-AP4-East", 5240, 50.0, 20.0),
    ("00:11:22:33:44:05", "IndoorNav-AP5-Seminar", 2462, 22.0, 30.0),
    ("00:11:22:33:44:06", "IndoorNav-AP6-Lab", 5745, 50.0, 30.0),
]

def calculate_rssi(px, py, apx, apy, has_wall=False):
    dist = math.sqrt((px - apx)**2 + (py - apy)**2)
    if dist < 0.5:
        dist = 0.5
    # Log-distance path loss: P(d) = P0 - 10*n*log10(d) - wall_loss + noise
    p0 = -36.0
    n = 2.4
    wall_loss = 6.0 if has_wall else 0.0
    noise = random.gauss(0.0, 2.0) # Shadow fading standard deviation 2 dB
    rssi = p0 - (10.0 * n * math.log10(dist)) - wall_loss + noise
    # Access point receiver sensitivity threshold (-95 dBm)
    return int(round(max(-95, min(-30, rssi))))

# Check if path crosses wall between corridor (Y=20) and rooms (Y>22 or Y<18)
def check_wall(px, py, apx, apy):
    # Simplified check: if one is inside a room and the other is outside, add wall attenuation
    p_in_room = (py > 22 or py < 18)
    ap_in_room = (apy > 22 or apy < 18)
    return p_in_room != ap_in_room

# Generate samples
samples = []
sessions = []
readings = []

session_id = 1
reading_id = 1
base_timestamp = 1732300000000 # Fixed recent epoch

csv_lines = ["session_id,reference_point_id,point_code,x,y,bssid,rssi,frequency_mhz,timestamp"]

for p_idx, (p_code, px, py, p_desc, r_code) in enumerate(REF_POINTS, start=1):
    # Generate 25 scans per reference point
    session_uuid = f"sess-ref-{p_idx:02d}-init"
    sessions.append({
        "id": session_id,
        "uuid": session_uuid,
        "building_id": 1,
        "floor_id": 1,
        "ref_point_id": p_idx,
        "collector": "admin_surveyor",
        "device": "Pixel 7 Pro",
        "notes": f"Baseline calibration scan for {p_code} ({p_desc})",
        "sample_count": 25,
        "status": "COMPLETED"
    })
    
    for s in range(25):
        t = base_timestamp + (p_idx * 100000) + (s * 3000)
        for ap_idx, (bssid, ssid, freq, apx, apy) in enumerate(APS, start=1):
            wall = check_wall(px, py, apx, apy)
            rssi = calculate_rssi(px, py, apx, apy, wall)
            # AP detection probability: if RSSI < -88, might drop sometimes
            if rssi < -88 and random.random() < 0.25:
                continue
            readings.append({
                "id": reading_id,
                "session_id": session_id,
                "ref_point_id": p_idx,
                "bssid": bssid,
                "rssi": rssi,
                "freq": freq,
                "timestamp": t
            })
            csv_lines.append(f"{session_id},{p_idx},{p_code},{px},{py},{bssid},{rssi},{freq},{t}")
            reading_id += 1
            
    session_id += 1

# Write CSV for ML service
with args.output.open("x", encoding="utf-8") as file:
    file.write("\n".join(csv_lines))
print(f"Generated {len(readings)} synthetic readings at {args.output}.")
