# Physical Android verification

Use a real Android phone with working Wi-Fi and Location Services. Android 14 requires appropriate Wi-Fi and location permissions for scanning. Install the debug APK built with SDK 34.

1. Configure and start the Real Mode backend. Find the laptop's Wi-Fi IP address with `ipconfig` and set `INDOORNAV_BIND_ADDRESS` to that address before launch. Ensure TCP 8080 is permitted on the trusted local network. The phone and laptop must be on the same network or hotspot.
2. In the app's **Settings**, enter `http://<laptop-ip>:8080/`. Set Real Mode. Verify that the correct building and floor names appear. Grant the permission prompts and enable Location Services when required.
3. In **Admin**, sign in as a surveyor. In **Wi-Fi Survey**, select a reference point and collect accepted fresh scans at a measured location. Confirm one scan increments the count once. Repeat quickly enough to trigger throttling, and confirm the count does not increase on cached or empty results.
4. Close and reopen the app before upload. Repeat the same building, floor and point selection. The active batch and progress should reappear. Sign in again after process restart.
5. Disconnect the phone from the network, queue the saved session, and restore the network. Reopen the point after the job runs. Confirm the session appears exactly once in the dashboard. Retry the same batch if needed and verify that the database does not duplicate it.
6. Repeat with independent sessions for each reference point. An administrator verifies the sessions and trains the selected floor model. Record whether independent metrics are available.
7. Refresh Android positioning using actual scans. Verify the returned point and coordinates against surveyed locations. Repeat on a different floor and verify that its model selection changes. A floor without a trained model should show unavailable positioning.
8. Search for a room, route to its configured entrance and walk the actual path. Verify turn instructions, remaining distance and pause/resume behaviour after scan failure or network loss.

These procedures require genuine measurements. Report device model, Android version, environment, scan count and spatial error statistics. Use `docs/TEST_REPORT.md` to record results.
