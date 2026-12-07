# IndoorNav test report

Run date 2026-11-26. Windows, Python 3.13, JDK 21 and Android SDK 34. The original repository, live MySQL databases and checked-in Joblib files were kept separate from the integration fixtures.

## Automated checks

| Check | Result | Evidence |
|---|---|---|
| Baseline ML suite | PASS | 9 tests before this audit's edits. |
| Final ML suite | PASS | 13 tests. Scoped model selection, normalization, overlap, holdout, independent scans, persistence, rollback, concurrent request rejection and token checks. |
| Offline synthetic evaluation | PASS | 250 scans, 200 training and 50 testing, 10 reference points. Output was labelled synthetic. No model artifacts were written. The fixture generator also refused to overwrite an existing output. |
| Backend Maven suite | PASS | 10 tests, including weighted A*, null and invalid nodes, negative edge rejection and role authorization. |
| MySQL 8.0.44 and Spring/FastAPI smoke | PASS | Fresh migrations and Hibernate validation, V2 upgrade preserving a record, scoped CRUD, isolated fixture upload/retry, verification, CSV export, floor-specific training, model history/rollback, prediction, feedback, routes and persistence. |
| Android debug APK and JVM tests | PASS | Build succeeded. 11 tests cover routing, scan processing/freshness and restriction of cleartext server addresses. |
| Dashboard JavaScript tests | PASS | 4 tests for mode selection, safe labels, auth, record update and route failure state. |
| Headless Chromium and Windows launcher | PASS | Local assets, Demo Mode, sign-in/sign-out, demo model training, route, building/floor/room creation, room update, unauthorized write, and release of ports 8000/8080. |
| Android lint | PASS | Zero errors, 157 warnings. The initial offline attempt failed to resolve IntelliJ core and Kotlin compiler 31.4.1. Downloaded both from Google into an isolated Maven cache and reran lint with that cache. |
| Physical device installation, runtime permissions, scanning and movement | BLOCKED | A connected phone and measured site were unavailable for in-session instrumentation. |
| Android Room recovery, job queue retries and Android sign-in on a phone | NOT TESTED | The implementation builds. Follow the device checklist to validate runtime behaviour. |
| Real-world KNN positioning accuracy | BLOCKED | Requires genuine Wi-Fi captures under independent sessions and measured coordinates. |
| Dashboard exhaustive button/field workflow | NOT TESTED | API integration and representative browser cases were verified separately. |

Synthetic fixtures used in automated tests only exercise contract behaviour. They supply no field-accuracy evidence.

## Reproduce

- Python from `ml-service`: `python -m pytest -q`.
- Backend from `springboot-backend` with JDK 21: `mvnw.cmd test`. If the test JVM cannot attach Mockito instrumentation, pass `"-DargLine=-Djdk.attach.allowAttachSelf=true -XX:+EnableDynamicAgentLoading"`.
- From project root after the backend suite: `python tests/smoke_mysql.py --mysql-bin "<installed MySQL 8 bin directory>"`. The harness initializes its own temporary MySQL instance with loopback-only random ports and tests fresh and upgraded schemas.
- Android from `android-app`: `gradlew.bat :app:assembleDebug :app:testDebugUnitTest`. Lint is a separate `gradlew.bat :app:lintDebug` task.
- Dashboard from project root: `node --test tests/dashboard.test.cjs`.
- The Chromium script `node tests/smoke_dashboard.cjs "<Chromium executable>"` is for an isolated demo service with a temporary database, a private model directory, and `INDOORNAV_SMOKE_ADMIN_PASSWORD` matching its temporary admin. It writes test records into that disposable database.

Follow [physical-device verification](PHYSICAL_DEVICE_SETUP.md) for the unexecuted field checks.

## Final pending corrections pass

| Check | Result |
|---|---|
| Python | PASS, 13 tests |
| Spring Boot roles, CORS and routing | PASS, 11 tests |
| Android JVM and debug APK | PASS, 12 tests and APK assembled |
| Android lint | PASS, zero errors and 157 warnings. Reviewed security and runtime categories. The local HTTP configuration supports laptop LAN testing and Android still restricts cleartext destinations. |
| Dashboard JavaScript | PASS, 6 tests |
| Chromium and Windows launcher | PASS, isolated demo training, routing, login, unauthorized write, creation and deletion of all six record kinds, and room and edge updates. Shutdown released both service ports. |
| Isolated MySQL migration and integration | PASS on sequential rerun. Fresh schema, V2 upgrade, CRUD, scoped ML workflow and persistence. The first run overlapped a launcher recompilation of Maven classes and was invalidated. |
| Android Room process recovery, Android sign-in and job scheduling on a device | NOT TESTED |
| Physical Wi-Fi timing, LAN connection, actual walking and measured accuracy | BLOCKED without a phone and measured site |

Use [the final device guide](FINAL_DEVICE_TEST_GUIDE.md) for the physical checks.

## Publication snapshot verification

The clean index export built the Android debug APK and ran 50 tests: 48 passed and two tests requiring private phone traces were skipped. The export also passed 17 Python tests and seven dashboard tests. The backend compiled and passed all 13 tests from the export with the existing Byte Buddy agent preloaded for this Windows environment. These checks used local tool and dependency caches. A fresh MySQL installation and physical-phone evaluation were outside this verification run.
