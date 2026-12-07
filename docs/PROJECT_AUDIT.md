# IndoorNav consolidated audit

## Scope and baseline

The starting HEAD was `e19dfde`. The Git history contained Phases 1–4, but the implementation used a shared ML model, fixed Android floor IDs, incomplete browser administration and unsafe legacy seed scripts. The working tree included changes from the earlier fixes. A non-destructive pre-audit ZIP captured the actual tracked and untracked workspace state and binary patch. MySQL runs used new temporary databases, and ML tests used temporary model directories.

The audit recorded 24 grouped findings. 18 are fixed and verified, four are partially fixed, one is implemented but untested, and one is blocked. The latter six need physical-device or field verification.

## Findings

| ID | Confirmed condition | Classification and evidence |
|---|---|---|
| 01 | A single KNN model could receive real and demo requests across floors. | FIXED AND VERIFIED. Python scope tests and MySQL workflow. |
| 02 | Row splitting mixed related scans and built the vocabulary before splitting. | FIXED AND VERIFIED. Whole-session tests, training-only fit and explicit unavailable evaluation. |
| 03 | The model relied on a private classifier attribute and could substitute coordinates. | FIXED AND VERIFIED. Public stored training labels and prediction regression tests. |
| 04 | Models overwrote shared artifacts and lacked scoped rollback. | FIXED AND VERIFIED. Temporary-store persistence, rollback and concurrency tests. |
| 05 | ML tests and offline scripts targeted active model files. | FIXED AND VERIFIED. Tests isolate model stores and offline training requires explicit inputs. |
| 06 | Android ignored the selected building/floor or used fixed record IDs. | PARTIALLY FIXED. Shared scoped selection and cache compile successfully. Device UI switching is pending. |
| 07 | Cached and duplicate scans were treated as fresh training samples. | PARTIALLY FIXED. Freshness rules pass JVM tests. Android OS broadcast/throttling behaviour requires a phone. |
| 08 | Surveys accumulated readings in memory and lost progress on restart. | IMPLEMENTED BUT UNTESTED. Room migration, survey records and confirmed job queue build. Device process-death and network retry tests remain. |
| 09 | Android could display default coordinates or synthetic confidence. | FIXED AND VERIFIED. Hardcoded position path removed. Model confidence-flag mapping and real API errors are covered by integration tests. |
| 10 | Hardcoded credentials, unrestricted controller CORS declarations and absent Android account UI conflicted with endpoint roles. | PARTIALLY FIXED. BCrypt and role tests pass, configured credentials are checked, and the Android account UI builds. Phone sign-in and a full origin matrix were not executed. |
| 11 | Fingerprint uploads lacked enforced scan identity and robust count/deduplication. | FIXED AND VERIFIED. MySQL upload, duplicate request and duplicate scan checks. |
| 12 | Existing schema could not represent unevaluated metrics or independent scan metadata. | FIXED AND VERIFIED. V1–V4 fresh migration, V2 upgrade and Hibernate validation. |
| 13 | Legacy SQL could import demo data into the real database and overwrite rows. | FIXED AND VERIFIED. Installer no longer imports sample data and the real integration schema stays empty until configured. Standalone optional fixture import was not used for real deployment. |
| 14 | Floor/building cascades and invalid graph associations threatened integrity. | FIXED AND VERIFIED. Scoped validation and deletion guards exercised in isolated MySQL. |
| 15 | Browser administration was create-only for most records and could retain stale responses. | FIXED AND VERIFIED. Editor manages all six entity kinds. Browser checks cover representative actions and error cases. |
| 16 | Dashboard data and positioning links depended on fixed ports and browser CDN assets. | FIXED AND VERIFIED. Same-origin requests and local Tailwind/Font Awesome assets. |
| 17 | A* could return the wrong weighted route, overstate distance or fail on missing endpoints. | FIXED AND VERIFIED. Java weighted-detour, missing-node and negative-edge tests. |
| 18 | Navigation used stale or hardcoded positions and an unbounded nearest-node route start. | PARTIALLY FIXED. Position expiration and projection on route segments are implemented. Actual walking/rerouting and wall-aware matching remain outside verified coverage. |
| 19 | Launchers had fixed paths, timing-based readiness and shutdown-by-port. | FIXED AND VERIFIED. Explicit profiles, dependency and health checks, and launcher-owned process shutdown. |
| 20 | Reference-point coordinates silently became zero because of Jackson acronym naming. | NEW REGRESSION FOUND DURING INTEGRATION, FIXED AND VERIFIED. Explicit JSON properties and isolated MySQL bounds/position tests. |
| 21 | Survey verification returned a lazy entity proxy and produced HTTP 500. | NEW REGRESSION FOUND DURING INTEGRATION, FIXED AND VERIFIED. Session DTO and MySQL verification tests. |
| 22 | Real radio-map accuracy was never measured on genuine fingerprints. | BLOCKED. Requires physical reference points, independent sessions and a measured field trial. |
| 23 | Android lint dependencies were initially unavailable in the local offline Gradle cache. | FIXED AND VERIFIED. The missing Google artifacts were cached separately. Lint completed with zero errors and 157 warnings. |
| 24 | A launch test exposed listeners that survived termination of their wrapper shells. | NEW REGRESSION FOUND DURING INTEGRATION, FIXED AND VERIFIED. Track and stop owned listener PIDs with start timestamps. |

## Remaining boundaries

Android hardware behaviour, real measurements, Room recovery on a phone, device sign-in, and on-site route accuracy need the [physical-device checklist](PHYSICAL_DEVICE_SETUP.md). Floor plan routing is single-floor and assumes properly measured, walkable edges. The KNN reliability values are heuristic. Existing real databases and active model files were outside the test environment.

## Final pending corrections pass

| Area | Status | Evidence or remaining check |
|---|---|---|
| Android selection and scanning | PARTIAL | Floor changes cancel the previous scan, point changes cancel survey capture, and repeated taps preserve the original scan target. The map refreshes its floor options. Verify selection and Android Wi-Fi broadcast behaviour on a phone. |
| Survey synchronization | PARTIAL | New work can join a running job, failed confirmation stays pending, and exact upload-ID matching passes a JVM test. Room recovery and retry after device disconnection remain NOT TESTED. |
| Authentication and CORS | PARTIAL | CORS preflights and existing role tests passed. Chromium sign-in and sign-out passed. Phone login and LAN connectivity remain NOT TESTED. |
| Navigation | PARTIAL | A changed floor invalidates the route and an old navigation screen cannot clear the new floor position. A* regression tests passed. Actual walking and rerouting remain BLOCKED. |
| Dashboard | FIXED | Mode changes invalidate stale data and dimension edits preserve the image and scale. Chromium exercised creation and deletion of all six record kinds, room and edge updates, demo training and unauthorized writes. |
| Physical calibration | BLOCKED | Requires a phone and measured floor. Follow [the final device guide](FINAL_DEVICE_TEST_GUIDE.md). |

## Publication review

Earlier Git snapshots contain a literal database credential setting and SDK configuration. Use a clean publication snapshot and keep the working repository and its history locally. Rotate any still-active historical credentials. Current MySQL and ML credentials are supplied through environment variables. The exported phone replay is optional in the local test suite and excluded from the submission.
