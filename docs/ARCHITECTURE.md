# Architecture

Android and the browser call Spring Boot. Spring Boot resolves a floor's building and dataset mode from its database and constructs the snake_case FastAPI model request. Android and the browser use camelCase at the public API boundary. MySQL is the authoritative deployment database. A separate H2 file supports a local demonstration. H2 in-memory is a test profile.

## Components

| Component | Responsibility |
|---|---|
| Android app | Building/floor selection, hardware scans, Room survey queue, Retrofit authentication, Canvas map and A* guidance |
| Spring Boot | Scoped CRUD, role checks, scan validation/deduplication, verified datasets, training orchestration, navigation and dashboard |
| MySQL | Persistent building data, users, collection sessions, scans and readings, graph and model audit metadata |
| FastAPI | One active model per building/floor/mode, protected training and rollback, feature transformation and KNN prediction |
| Web dashboard | Floor plan forms, graph configuration, route tools, survey and feedback review, model status and training |

## Data model

A building owns floors. A floor owns rooms, reference points, feedback and graph nodes. A node can identify a room entrance and edges connect same-floor nodes. Each survey session belongs to one building, floor and reference point. The collected-scans registry retains a unique scan ID, shared wall-clock timestamp and session relationship. Every Wi-Fi observation carries the scan ID, BSSID and RSSI. Frequency, original observation time and SSID are retained when available. Access points are cataloged by BSSID and dataset mode. Relationships are checked before upload or model use.

The Android Room database has separate session and scan rows. Each scan row stores its complete set of observations. JobScheduler attempts queued uploads over a connected network. The same session upload ID is reused across retries, and the queue is confirmed only after the server returns that ID.

The active FastAPI model version is stored as an atomic pointer within its scoped directory. The corresponding artifact contains classifier, labels, feature vocabulary, reference points and metrics. Spring records model-version metadata separately. Keep a model directory dedicated to one database instance. Use a single FastAPI worker for the in-process training and activation lock.

## Security and deployment

The Spring Boot API validates database-backed BCrypt credentials and roles before administration or survey operations. FastAPI listens on loopback and checks the shared token for model changes. The real profile requires MySQL. The demo profile seeds a fictional floor into its local H2 database. Environment defaults bind Spring to loopback. Use trusted LAN HTTP only for local development and TLS if credentials cross an untrusted network.
