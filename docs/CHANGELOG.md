# IndoorNav — Project Changelog

All notable changes to the IndoorNav Smart Indoor Navigation System will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## Final pending corrections ? 2026-11-26

- Cancelled pending scans when their Android floor or survey point changes, refreshed map floor choices, and invalidated routes when the selected floor changes.
- Queued upload work even during an active job and verified the exact server acknowledgement before clearing a batch.
- Cleared stale dashboard selections on mode changes and preserved floor-plan metadata during dimension edits.
- Added acknowledgement, dashboard regression and CORS coverage, expanded the isolated Chromium CRUD workflow, and added a final device test guide.


## [Unreleased] ? Integration audit and corrections

- Added per-building, per-floor, per-mode KNN artifacts, independent session evaluation, atomic activation and authenticated rollback.
- Added V3/V4 for nullable evaluation metrics, independent scan registration and separated demo/real access-point keys.
- Connected Android selection, permission-aware scan acceptance, persistent survey capture, queued uploads and authenticated admin actions to actual API contracts.
- Added dashboard record editing, room entrance controls, scoped health and metrics, and local style assets.
- Fixed reference-point JSON coordinates and removed JPA proxy serialization from survey responses after isolated MySQL tests exposed both issues.
- Corrected weighted A* routing, position validity checks and Windows service ownership. Documented demo and real run modes and the physical-device verification procedure.

## [1.4.0-phase4] - 2026-11-26 (Phase 4: Security & Role-Based Authentication)
### Added
- `CustomUserDetailsService.java`, `UserInitializer.java`, `AuthController.java`, and `SecurityAuthorizationTest.java`.
- `X-Internal-Token` shared secret protection on FastAPI `/train` (`INDOORNAV_ML_TOKEN`).

### Changed
- Replaced `InMemoryUserDetailsManager` and `.anyRequest().permitAll()` in `SecurityConfig.java` with DB-backed `BCrypt` authentication, `ADMIN`/`SURVEYOR`/`USER` role guards, and externalized CORS origins.
- Removed silent fallback to `use_default_dataset` in `MlIntegrationService.java` when real DB readings are empty.
- Added Basic Auth header injection + `Authorization` log redaction to Android `ApiClient.java`.

---

## [1.3.0-phase3] - 2026-11-26 (Phase 3: Complete Spring Boot Backend CRUD & Validation)
### Added
- `ReferencePointController.java` and `NavigationAdminController.java` for full reference-point and navigation-graph CRUD.
- `ConflictException.java` (HTTP 409) and `ValidationException.java` (HTTP 422).
- `NavigationNodeDto.java` and `NavigationEdgeDto.java`.
- Fingerprint session stats, verification (`/verify`, `/reject`), idempotent `clientUploadId`, and feedback review endpoints.

### Changed
- Added `PUT`/`DELETE` and `isDemo` filtering to `FloorController`, `RoomController`, `BuildingController`, and `FingerprintController`.
- Added BSSID regex, RSSI `[-110, -15]`, and positive dimension/coordinate validation to DTOs.

---

## [1.2.0-phase2] - 2026-11-26 (Phase 2: Database Corrections & Flyway Migrations)
### Added
- `springboot-backend/src/main/resources/db/migration/V1__initial_schema.sql` & `V2__add_demo_segregation_and_integrity.sql`.
- `database/clean_schema.sql` and `database/demo_dataset.sql` (non-colliding IDs `10001+`, `is_demo = TRUE`).

### Changed
- Added `flyway-core` and `flyway-mysql` to `pom.xml` and enabled Flyway in `application.properties`.
- Updated all 12 JPA entities to include `isDemo`, `scanUuid`, `clientUploadId`, `measuredAt`, `uploadedAt`, `floorId`, `datasetMode`, `verified = false`, and `role = "ROLE_USER"`.

---

## [1.1.0-phase1] - 2026-11-26 (Phase 1: Real Mode vs Demo Mode Separation)
### Changed
- **Android**: Removed silent demo fallbacks from `MainActivity`, `NavigationActivity`, `HomeViewModel`, `MapViewModel`, `SearchViewModel`, `FingerprintCollectorViewModel`, and `AdminViewModel`. Real Mode now displays explicit error messages instead of fabricating locations or rooms.
- **Android (`IndoorNavApp.java`)**: Added mode-change listener registry to clear stale state on mode switch.
- **Spring Boot (`DataInitializer.java`)**: Restricted automatic demo data seeding to `h2` and `demo` profiles only.
- **Python ML (`ml-service/main.py`)**: Disabled automatic synthetic training on startup (unless `INDOORNAV_DEMO_AUTO_TRAIN=true`) and removed silent fallback to `fingerprints_demo.csv` in `/train`.

---

## [1.0.0-audit] - 2026-11-25 (Phase 0: Baseline Checkpoint & Audit)
### Added
- Git repository initialization and baseline commit: `Baseline checkpoint before project correction and real-world implementation`.
- `docs/PROJECT_AUDIT.md`: Detailed audit report verifying silent data fabrications, privilege escalation defaults, hardcoded fallbacks, and missing CRUD operations.
- `docs/IMPLEMENTATION_PLAN.md`: Actionable phase-by-phase implementation plan covering Phases 0 to 5.
- `docs/CHANGELOG.md`: Project change tracking document.
- `docs/TEST_REPORT.md`: Baseline testing verification report.
- Standard vector adaptive launcher icons (`ic_launcher.xml`, `ic_launcher_round.xml`).
- Downloaded and placed `gradle-wrapper.jar` for Gradle 8.9.
- Portable Maven 3.9.9 configuration and zero-config H2 profile for Spring Boot.

### Fixed
- Fixed Gradle Groovy buildscript syntax conflict with `FAIL_ON_PROJECT_REPOS`.
- Fixed Android Studio JDK 25 conflict by configuring `org.gradle.java.home` to OpenJDK 21 at `<local project path>`.
- Fixed `WifiScannerManager.java` compilation error by replacing `SystemClock.elapsedRealtimeMicros()` with `SystemClock.elapsedRealtimeNanos() / 1000L`.
- Verified Android debug APK assembly (`app-debug.apk` 6.82 MB).
