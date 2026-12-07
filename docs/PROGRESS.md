# IndoorNav implementation progress

Updated 2026-11-26. Current phase is integration and evidence collection across phases 1–14.

## Checkpoint

The starting HEAD was `e19dfde`, with 22 modified tracked files and one untracked demo profile. The pre-audit snapshot recorded working files, a binary diff and HEAD before edits. A retained [implementation checkpoint](../.runtime/checkpoints/implementation-2026-11-26.zip) contains the current files and diff. Existing dashboard changes were retained. No application database or model was overwritten during automated tests.

## Completed implementation checkpoints

- Scoped model serving, evaluation, on-disk versioning and rollback were implemented in FastAPI and Spring Boot. ML tests use disposable stores.
- The Android app uses server-backed building and floor selection. Scan acceptance is tied to a request and fresh AP timestamps. Room retains scan batches and JobScheduler performs retryable idempotent uploads.
- Both A* routers use a cost-compatible heuristic. Routes use configured room entrances, and Android pauses when positioning is unavailable.
- The authoritative dashboard supports editing and deleting scoped records and obtains metrics through Spring Boot.
- MySQL V3/V4 migrations, configuration examples, launcher ownership and local dependency instructions were added.

## Tests and pending validation

- Baseline ML suite passed 9 tests. The expanded ML suite passed 13.
- The final backend suite passed 10 tests. The Android debug APK assembled and passed 11 JVM tests. The dashboard passed 4 Node tests.
- An initial isolated MySQL run successfully applied V1–V4 with Hibernate validation and exposed an acronym-related coordinate JSON bug. The DTO now has explicit coordinate property names.
- Android lint passed with zero errors and 157 warnings after the missing dependencies were retrieved. Physical Wi-Fi and real-world accuracy need a phone, a measured building and genuine independent sessions.

## Files and next step

Implementation changes are under Android, Spring Boot, ML, database and the Windows launchers. New files include V3/V4, scoped model storage, Room survey records and upload job, `tests/smoke_mysql.py`, environment/dependency examples and `AGENTS.md`. Use `git status --short` for the exact live list. Run the remaining on-device checks in [PHYSICAL_DEVICE_SETUP.md](PHYSICAL_DEVICE_SETUP.md) and record field accuracy separately from fixture metrics.

## Changed files against the starting Git HEAD

This includes the preserved edits already present at the start of the audit.

### Modified (99)

- `.gitignore`
- `README.md`
- `android-app/app/src/main/AndroidManifest.xml`
- `android-app/app/src/main/java/com/indoornav/IndoorNavApp.java`
- `android-app/app/src/main/java/com/indoornav/data/local/IndoorNavDao.java`
- `android-app/app/src/main/java/com/indoornav/data/local/IndoorNavDatabase.java`
- `android-app/app/src/main/java/com/indoornav/data/remote/ApiClient.java`
- `android-app/app/src/main/java/com/indoornav/data/remote/IndoorNavApiService.java`
- `android-app/app/src/main/java/com/indoornav/map/IndoorMapView.java`
- `android-app/app/src/main/java/com/indoornav/model/PositionPrediction.java`
- `android-app/app/src/main/java/com/indoornav/model/WifiScanSample.java`
- `android-app/app/src/main/java/com/indoornav/navigation/AStarRouter.java`
- `android-app/app/src/main/java/com/indoornav/ui/AdminActivity.java`
- `android-app/app/src/main/java/com/indoornav/ui/DataCollectionActivity.java`
- `android-app/app/src/main/java/com/indoornav/ui/MainActivity.java`
- `android-app/app/src/main/java/com/indoornav/ui/MapActivity.java`
- `android-app/app/src/main/java/com/indoornav/ui/NavigationActivity.java`
- `android-app/app/src/main/java/com/indoornav/viewmodel/AdminViewModel.java`
- `android-app/app/src/main/java/com/indoornav/viewmodel/FingerprintCollectorViewModel.java`
- `android-app/app/src/main/java/com/indoornav/viewmodel/HomeViewModel.java`
- `android-app/app/src/main/java/com/indoornav/viewmodel/MapViewModel.java`
- `android-app/app/src/main/java/com/indoornav/viewmodel/NavigationViewModel.java`
- `android-app/app/src/main/java/com/indoornav/viewmodel/SearchViewModel.java`
- `android-app/app/src/main/java/com/indoornav/wifi/WifiScannerManager.java`
- `android-app/app/src/main/res/layout/activity_admin.xml`
- `android-app/app/src/main/res/layout/activity_data_collection.xml`
- `android-app/app/src/main/res/layout/activity_main.xml`
- `android-app/app/src/main/res/xml/network_security_config.xml`
- `android-app/app/src/test/java/com/indoornav/AStarRouterTest.java`
- `android-app/gradle.properties`
- `database/demo_dataset.sql`
- `database/generate_demo_data.py`
- `database/sample_data.sql`
- `database/setup_mysql.bat`
- `docs/API_SPECIFICATION.md`
- `docs/ARCHITECTURE.md`
- `docs/CHANGELOG.md`
- `docs/IMPLEMENTATION_PLAN.md`
- `docs/NAVIGATION_ASTAR.md`
- `docs/PHYSICAL_DEVICE_SETUP.md`
- `docs/PROGRESS.md`
- `docs/PROJECT_AUDIT.md`
- `docs/TEST_REPORT.md`
- `docs/WIFI_FINGERPRINTING_GUIDE.md`
- `ml-service/main.py`
- `ml-service/model.py`
- `ml-service/start_ml_service.bat`
- `ml-service/tests/test_ml_service.py`
- `ml-service/train_offline.py`
- `open_web_dashboard.bat`
- `springboot-backend/mvnw.cmd`
- `springboot-backend/run_backend.bat`
- `springboot-backend/run_backend.ps1`
- `springboot-backend/src/main/java/com/indoornav/backend/IndoorNavApplication.java`
- `springboot-backend/src/main/java/com/indoornav/backend/config/DataInitializer.java`
- `springboot-backend/src/main/java/com/indoornav/backend/config/SecurityConfig.java`
- `springboot-backend/src/main/java/com/indoornav/backend/config/UserInitializer.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/BuildingController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/FingerprintController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/FloorController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/MlController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/NavigationAdminController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/NavigationController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/PositioningController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/ReferencePointController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/controller/RoomController.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/FeedbackRequest.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/FingerprintUploadRequest.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/MlTrainRequest.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/NavigationGraphDto.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/PredictPositionRequest.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/PredictPositionResponse.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/ReferencePointDto.java`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/WifiScanReadingDto.java`
- `springboot-backend/src/main/java/com/indoornav/backend/entity/FingerprintReading.java`
- `springboot-backend/src/main/java/com/indoornav/backend/entity/MlModelVersion.java`
- `springboot-backend/src/main/java/com/indoornav/backend/entity/WifiAccessPoint.java`
- `springboot-backend/src/main/java/com/indoornav/backend/exception/GlobalExceptionHandler.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/FingerprintReadingRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/FloorRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/LocationFeedbackRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/MlModelVersionRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/NavigationNodeRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/ReferencePointRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/WifiAccessPointRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/service/AStarPathFinder.java`
- `springboot-backend/src/main/java/com/indoornav/backend/service/BuildingService.java`
- `springboot-backend/src/main/java/com/indoornav/backend/service/FingerprintService.java`
- `springboot-backend/src/main/java/com/indoornav/backend/service/MlIntegrationService.java`
- `springboot-backend/src/main/java/com/indoornav/backend/service/NavigationService.java`
- `springboot-backend/src/main/java/com/indoornav/backend/service/PositioningService.java`
- `springboot-backend/src/main/resources/application-h2.properties`
- `springboot-backend/src/main/resources/application.properties`
- `springboot-backend/src/main/resources/static/index.html`
- `springboot-backend/src/test/java/com/indoornav/backend/AStarPathFinderTest.java`
- `start_all.bat`
- `start_all.ps1`
- `stop_all.bat`
- `web-dashboard/index.html`

### Added (30)

- `AGENTS.md`
- `android-app/app/src/main/java/com/indoornav/data/local/SelectionCache.java`
- `android-app/app/src/main/java/com/indoornav/data/local/SurveyScan.java`
- `android-app/app/src/main/java/com/indoornav/data/local/SurveySession.java`
- `android-app/app/src/main/java/com/indoornav/data/local/SurveyUploadJob.java`
- `android-app/app/src/main/java/com/indoornav/data/remote/ServerAddress.java`
- `android-app/app/src/main/res/layout/spinner_selection.xml`
- `android-app/app/src/test/java/com/indoornav/ServerAddressTest.java`
- `android-app/app/src/test/java/com/indoornav/wifi/WifiScanFreshnessTest.java`
- `env.example.ps1`
- `ml-service/model_store.py`
- `ml-service/requirements-dev.txt`
- `ml-service/requirements.txt`
- `springboot-backend/src/main/java/com/indoornav/backend/dto/FingerprintSessionDto.java`
- `springboot-backend/src/main/java/com/indoornav/backend/entity/CollectedScan.java`
- `springboot-backend/src/main/java/com/indoornav/backend/repository/CollectedScanRepository.java`
- `springboot-backend/src/main/java/com/indoornav/backend/service/ModelScope.java`
- `springboot-backend/src/main/resources/application-demo.properties`
- `springboot-backend/src/main/resources/db/migration/V3__allow_unevaluated_model_metrics.sql`
- `springboot-backend/src/main/resources/db/migration/V4__record_independent_scans.sql`
- `springboot-backend/src/main/resources/static/css/dashboard.css`
- `springboot-backend/src/main/resources/static/css/fontawesome-license.txt`
- `springboot-backend/src/main/resources/static/css/fontawesome.min.css`
- `springboot-backend/src/main/resources/static/css/solid.min.css`
- `springboot-backend/src/main/resources/static/css/tailwind-license.txt`
- `springboot-backend/src/main/resources/static/webfonts/fa-solid-900.woff2`
- `stop_all.ps1`
- `tests/dashboard.test.cjs`
- `tests/smoke_dashboard.cjs`
- `tests/smoke_mysql.py`

### Removed from the working tree (1)

- `android-app/local.properties`

## Final pending corrections checkpoint

Software checks used the existing structure and isolated fixtures. Android capture, survey job, map and navigation changes are in `WifiScannerManager.java`, `DataCollectionActivity.java`, `MainActivity.java`, `MapActivity.java`, `NavigationActivity.java` and `SurveyUploadJob.java`. Regression coverage changed in `SurveyUploadJobTest.java`, `SecurityAuthorizationTest.java`, `tests/dashboard.test.cjs` and `tests/smoke_dashboard.cjs`. The served dashboard and five status/guide documents were updated.

Python 13, Spring Boot 11, Android JVM 12 and Node 6 tests passed. Android APK and lint passed, with zero lint errors and 157 warnings. Expanded Chromium CRUD, launcher shutdown, and isolated MySQL fresh-schema and V2 upgrade checks passed. Remaining device checks include Wi-Fi freshness under Android throttling, Room process recovery and retry, phone login, calibration accuracy and walking. Resume with [the final device guide](FINAL_DEVICE_TEST_GUIDE.md).

## GitHub submission preparation

Prepared an isolated publication index with source, dependency manifests, migrations and synthetic demo fixtures. Kept private captures, model artifacts, presentations and generated files local.
