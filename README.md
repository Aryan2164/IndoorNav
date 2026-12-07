# IndoorNav

IndoorNav is an MCA project for estimating indoor locations from existing Wi-Fi infrastructure and routing users through a measured floor plan. GPS alone usually provides insufficient indoor accuracy. IndoorNav compares scans to a surveyed radio map and routes through explicitly configured walkable edges.

The Android app uses Java, XML, MVVM, Retrofit, Room and Canvas. Spring Boot provides authorization and a REST API backed by MySQL in Real Mode. FastAPI serves distance-weighted Scikit-learn KNN models persisted with Joblib. Both Java clients implement A* routing. The web administration dashboard is served by Spring Boot.

## Phase 1 presentation prototype

- Browse a floor map, zoom and pan, search or filter rooms, and select a destination.
- Choose a starting room for A* shortest-path routing over the configured graph. Navigation displays the route, distance, estimated time and directions.
- Use online Wi-Fi positioning or download a floor-scoped KNN model for offline positioning. Survey scans can be collected locally and queued for authorized upload.
- Download the floor package to use the map, room search and manual routing offline. Manual room-to-room routing needs the saved graph and room entrances, with no location scan required.

### Demonstrate offline navigation

1. With the server running, select the presentation building and floor. In **Admin**, sign in, tap **Download Offline Model**, then **Download Offline Floor Data**. Confirm both are available.
2. Switch Home to **Offline**. Disconnect the phone from the server and reopen the app. Open **View Map**, then **Search Destination**, search for a room and tap **Go**.
3. Choose a starting room with a configured entrance. Verify the highlighted route, distance and directions. For a separate positioning demo, keep the Wi-Fi radio and Location Services enabled and tap **Update Location** inside the surveyed area.

### Known limitations and future scope

Routes stay on one floor and require connected, measured navigation edges. Wi-Fi positioning depends on fresh scans, surveyed AP coverage and a compatible downloaded model. Android can throttle scans, and equivalent-distance KNN ties can differ slightly between Android and Python. Real-site accuracy still requires on-device measurement.

Experimental PDR remains available under **Settings → Sensor Diagnostics**. The presentation Navigation screen hides PDR controls and trace output. Future work includes validating PDR in the field, improving map matching and sensor fusion, and supporting multi-floor routes.

## Requirements

- Java 17 or 21 and Maven 3.9 on PATH. The Windows launcher can use a local Maven 3.9.9 installation under `springboot-backend/.tools`.
- Python 3.13 and the pinned ML dependencies.
- MySQL 8.0 for Real Mode. The demo uses its own persistent H2 database.
- Android Studio, SDK 34, and Java 17 or 21 for Android builds.

From the project root in PowerShell:

```powershell
python -m venv .\ml-service\.venv
.\ml-service\.venv\Scripts\python.exe -m pip install -r .\ml-service\requirements.txt
$env:INDOORNAV_PYTHON = (Resolve-Path .\ml-service\.venv\Scripts\python.exe).Path
```

Copy `env.example.ps1` to `.env.local.ps1` if you want reusable local configuration. Fill in private values locally and run `. .\.env.local.ps1` in the same shell. Set `INDOORNAV_ADMIN_PASSWORD` to create an administrator, and `INDOORNAV_SURVEYOR_PASSWORD` to create a survey account. Existing database accounts retain their passwords. Rotate any accounts that used earlier example passwords. Train or roll back a model only after setting the same `INDOORNAV_ML_TOKEN` for both services.

## Run the demo

```powershell
.\start_all.bat -Mode demo
```

The launcher starts FastAPI on loopback, starts the H2 demo backend and opens the dashboard once both respond. Logs are in `.runtime`. The demo database is under `springboot-backend/data`. The dashboard selects Demo Mode on a demo-only database. Drill into the preconfigured floor and calculate a route between graph nodes. For a positioning demonstration, sign in as admin and use **Retrain** on the preconfigured demo floor, then submit demo readings in the dashboard or use **Refresh Position** in Android Demo Mode. Demo metrics measure the bundled synthetic data. The old unscoped Joblib files remain on disk. Train a scoped demo or real-floor model through the dashboard to serve predictions.

Stop the two launcher-owned services with `.\stop_all.bat`. Standalone processes can be stopped with Ctrl+C in their own terminal.

## Run Real Mode

1. Start MySQL and create the empty target database. `.\database\setup_mysql.bat` creates or finds `indoornav_db` without importing sample data.
2. Set `INDOORNAV_DB_USERNAME`, `INDOORNAV_DB_PASSWORD` and, for a custom database, `INDOORNAV_DB_URL`. Give the migration account the required schema permissions.
3. Set the admin and surveyor passwords and the shared ML token. Use a dedicated `INDOORNAV_MODEL_DIR` for each independent database.
4. Run `.\start_all.bat -Mode real`. Spring Boot migrates MySQL through Flyway and validates the schema. This profile starts without demo buildings or synthetic training.
5. Open the dashboard, select Real Mode, sign in and create a building, floors and reference points. Measure room dimensions and door coordinates. Add a node for each room entrance and connect nodes only along measured, walkable paths.

For a database already managed by Flyway, back up the schema/data and verify the migration on a copy first. V3 makes unevaluated metrics nullable. V4 adds an independent scan registry, AP observation metadata and separate demo/real access-point keys. V1 and V2 remain unchanged. Stop if Flyway flags an existing checksum or data constraint. Older imports without reliable scan identity remain available for review and export.

## Build and connect Android

Open the `android-app` folder in Android Studio and use the installed SDK. For a command-line build set `JAVA_HOME` and `ANDROID_HOME`, then run:

```powershell
Push-Location android-app
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
Pop-Location
```

The debug APK is under `android-app/app/build/outputs/apk/debug/`. On a physical phone use the same trusted Wi-Fi network or hotspot as the laptop. Before starting the backend, set `INDOORNAV_BIND_ADDRESS` to the laptop's LAN IP, allow the backend port in any existing firewall policy for that network, and enter `http://<laptop-ip>:8080/` in Android Settings. Android emulators use `http://10.0.2.2:8080/` by default. Android accepts HTTP for localhost and private IPv4 addresses. Use HTTPS for other hosts. FastAPI stays on loopback. The Android demo uses synthetic scan inputs and labels them accordingly.

## Calibrate, train and navigate

1. Select Real Mode, the correct building and floor on Android. In **Admin**, sign in as a surveyor or administrator. Credentials last for the app session.
2. In **Wi-Fi Survey**, choose a reference point and an independent scan target. Hold the phone at the measured point. Scan at Android's permitted cadence. Cached and empty scans are diagnostic only. Reopen the survey to resume a saved session. A floor and its reference points must be synced once to reopen that configuration offline.
3. Queue each session for upload. The app retains it until the backend confirms the upload ID. Reopen the same reference point to review progress. Sign in again after a process restart so pending uploads can continue.
4. Collect at least two independent sessions per point, preferably with different times and device orientations. Approve genuine calibration sessions in the dashboard.
5. Train for the selected floor. Evaluate real scores only when the evaluation is marked `independent_sessions`. Repeat collection if evaluation is unavailable.
6. Search for a destination. Choose a starting room for manual routing, or choose Current location and take a fresh positioning scan. An unreliable location pauses location-based guidance.
7. Verify actual accuracy at surveyed points that were held out by session, plus additional check points that were excluded from training. Report mean, median, P90 and worst-case spatial errors with sample counts.

See the [architecture](docs/ARCHITECTURE.md), [API contract](docs/API_SPECIFICATION.md), [Wi-Fi collection guide](docs/WIFI_FINGERPRINTING_GUIDE.md), [A* notes](docs/NAVIGATION_ASTAR.md), [physical phone steps](docs/PHYSICAL_DEVICE_SETUP.md), [audit](docs/PROJECT_AUDIT.md) and [test report](docs/TEST_REPORT.md).

## Troubleshooting and scope

| Symptom | Check |
|---|---|
| Empty real dashboard | Choose Real Mode and sign in to configure a building. A new MySQL database starts empty. |
| Training rejected | Check the shared token, selected floor, verified independent scans and configured K. |
| A model has no accuracy metrics | The data lacks enough independent sessions with coverage in both training and test. |
| Android shows cached scans | Wait for Android to allow another scan. Cached results cannot contribute to training. |
| Phone cannot reach server | Check the backend LAN address, phone Wi-Fi, port 8080 and firewall configuration. |
| Route unavailable | Add exactly one entrance node for the destination room and connect it to the floor graph. |

Routes are single-floor. A bounded nearest-waypoint lookup uses configured graph geometry. Production validation of wall-aware map matching, calibrated uncertainty and multi-floor navigation remain future work. Physical-device collection and real-world accuracy require on-site measurements. See the test report for the exact verification boundary.

## Project objectives and architecture

IndoorNav reduces the effort of finding rooms inside a surveyed building. Phase 1 covers floor-scoped positioning, interactive maps, room search and shortest paths, with downloaded data for offline use.

```mermaid
flowchart LR
    Android[Android app] --> API[Spring Boot REST API]
    Dashboard[Web dashboard] --> API
    API --> DB[(MySQL / Demo H2)]
    API --> ML[FastAPI and scikit-learn KNN]
    API -->|Model and floor download| Local[Android internal storage]
    Local --> Offline[On-device KNN and A* routing]
```

| Directory | Contents |
|---|---|
| `android-app/` | Java/XML, Canvas maps, Room, Retrofit, offline model and floor store |
| `springboot-backend/` | REST services, Flyway migrations, Java A* and served HTML/CSS/JS dashboard |
| `ml-service/` | FastAPI, scikit-learn, scoped Joblib persistence, synthetic demo input and tests |
| `database/` | Database setup and synthetic demo SQL |
| `docs/`, `tests/` | Architecture, operating guides and integration checks |

### How positioning and routing work

An administrator draws the floor and its walkable graph. An Android surveyor measures RSSI at labeled reference points and uploads independent sessions for approval. KNN aligns a fresh scan to the model's BSSID features, compares the signal pattern with training samples and uses distance-weighted neighbors to estimate a reference point. The app can reject uncertain estimates. A* instead searches navigation nodes joined by measured walkable edges, prioritizing distance traveled plus estimated distance to the destination.

Use the included synthetic demo dataset for a fresh evaluation setup. For a real building, survey your own reference points and train a fresh scoped model as described above. Real captures, device traces and saved model binaries stay local.

### Local verification commands

```powershell
mvn -f springboot-backend/pom.xml test
.\ml-service\.venv\Scripts\python.exe -m pip install -r .\ml-service\requirements-dev.txt
.\ml-service\.venv\Scripts\python.exe -m pytest ml-service/tests -q
```

The web dashboard is available at http://localhost:8080/ when Spring Boot is running. It is served by Spring Boot and does not require a separate web server. See [verification scope](docs/TEST_REPORT.md) for documented results and device-test limits.

## Academic submission

IndoorNav – Smart Indoor Navigation System is a Phase 1 MCA Semester III prototype for Innovative Project-I (MCA-241), Department of Computer Applications, NIT Kurukshetra. Author details can be added with the submitter's approval.
