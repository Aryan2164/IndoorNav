# Final device test guide

Use a measured test floor, a physical Android phone and a trusted local Wi-Fi network. Use a dedicated MySQL test database and model directory so the exercise leaves any existing installation intact.

## Start Windows services

From the IndoorNav project root in PowerShell:

```powershell
python -m venv .\ml-service\.venv
.\ml-service\.venv\Scripts\python.exe -m pip install -r .\ml-service\requirements.txt
Copy-Item .\env.example.ps1 .\.env.local.ps1
notepad .\.env.local.ps1
```

Set these variables in the local file. Use the laptop's private IPv4 address from `ipconfig`.

| Variable | Value |
|---|---|
| `INDOORNAV_BIND_ADDRESS` | Laptop LAN address, such as `<laptop-ip>` |
| `INDOORNAV_DB_URL` | JDBC URL for your already created, dedicated MySQL test database |
| `INDOORNAV_DB_USERNAME`, `INDOORNAV_DB_PASSWORD` | MySQL account with permissions for that database and its migrations |
| `INDOORNAV_ADMIN_PASSWORD`, `INDOORNAV_SURVEYOR_PASSWORD` | Private passwords for the initial `admin` and `surveyor` accounts |
| `INDOORNAV_ML_TOKEN` | Private shared token for Spring Boot and FastAPI |
| `INDOORNAV_PYTHON`, `INDOORNAV_MODEL_DIR` | Absolute paths to the virtual environment's `python.exe` and a dedicated model directory |

```powershell
. .\.env.local.ps1
.\start_all.bat -Mode real
```

Open `http://<laptop-lan-ip>:8080/` on the laptop. Sign in to the dashboard as `admin`. The real database starts empty when newly created. FastAPI remains on loopback. Stop the services with `.\stop_all.bat`.

## Install, connect and configure

1. Use `android-app\app\build\outputs\apk\debug\app-debug.apk`. Install via Android Studio or, with USB debugging enabled and the phone visible in `adb devices`, run `adb install -r .\android-app\app\build\outputs\apk\debug\app-debug.apk`.
2. Connect the phone to the same network as the laptop. In app Settings enter `http://<laptop-lan-ip>:8080/`. Enable Real Mode, Wi-Fi and Location Services. Grant the requested Location and Nearby Wi-Fi permissions. In Android **Admin**, sign in as `surveyor`.
3. In dashboard Real Mode, create a building and floor. Enter measured dimensions. Create rooms with actual door coordinates and place reference points at marked locations. Add one entrance node per destination room and connect same-floor nodes along walkable paths with measured distances.
4. On the phone, choose the same building and floor. Confirm the map, room search, survey points and model all follow that selection. Switch floors and confirm old positions and routes disappear. Reopen the app and check that the valid selection returns.

## Collect and evaluate

1. At each marked point, collect genuine scans at the cadence Android permits. Verify that a fresh scan increments the count once and that throttled, duplicate and empty scans leave it unchanged. Switch points during a scan and confirm the earlier scan never appears under the new point.
2. With an existing saved session, close and reopen the app and select the same point. Verify that its scans and count remain. Queue an upload while disconnected, restore Wi-Fi, and sign in again if the app process restarted. Confirm the dashboard shows exactly one session and that the phone clears the pending batch only after confirmation.
3. Collect at least two independent sessions per point, at different times or under different conditions. Approve genuine sessions in the dashboard and train on the specific floor. Verify that another, untrained floor remains without a model.
4. Record held-out session counts and actual spatial errors at surveyed points. Record accuracy, mean, median, P90 and maximum error when independent evaluation is available. Collect separate sessions if the model reports that evaluation is unavailable.
5. Search for a room and walk the route to its configured entrance. Compare turn instructions and the remaining distance against the walk. Test an unreachable destination, step off the route, interrupt Wi-Fi, and verify that stale or low-confidence positions clear guidance until a fresh result returns.

## Expected results and troubleshooting

- **Phone cannot connect.** Check the laptop IP address, Wi-Fi network, TCP 8080 firewall rule and access-point isolation.
- **Login or upload fails.** Check the account role and session. Use the surveyor for uploads and the administrator for approval and training. An existing account keeps its existing password.
- **Scan count stalls.** Enable Wi-Fi and Location, verify permissions, and wait for Android to allow another hardware scan. Cached readings are diagnostic.
- **Training is rejected.** Check the selected floor, verified sessions, shared token and K value. Compare only metrics from independent sessions.
- **Route is unavailable.** Check the entrance association, connected edges and freshness of the selected floor's position.

Record device model, Android version, site, date, expected and observed results, and PASS or FAIL for each step. These physical checks remain **BLOCKED** in the current workstation session until a phone and measured floor are available.
