# Implementation and verification plan

The baseline commit chain ends at `e19dfde`. The uncommitted workspace already contained a served dashboard and initial launcher corrections. Preserve those changes and the current application database.

1. Constrain the data path by building, floor and mode, enforce role and token checks, and validate scan identity at upload.
2. Apply additive V3/V4 migrations through Flyway. Run the isolated MySQL smoke harness on a fresh schema and a schema upgraded from V2.
3. Verify browser/Android integration with the same APIs. Use verified registered scans, independent session evaluation and scoped KNN model artifacts.
4. Check the Android APK, A* routing, selection and scan acceptance. Test real-device Room recovery, job retry, Wi-Fi cadence and movement on a measured floor.
5. Record results and limitations in the audit, changelog, test report and progress tracker.

Treat the test report as the source of verification status. For deployment, back up the database and separate model directory. Test restore and migration on an isolated copy before a live migration. Re-activate the previous model version through the authenticated API if a newly trained version underperforms.
