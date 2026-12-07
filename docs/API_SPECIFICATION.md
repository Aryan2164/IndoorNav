# IndoorNav API contract

The browser and Android use Spring Boot on port 8080. Examples use camelCase. Spring sends snake_case requests to loopback FastAPI on port 8000. Run the backend with explicit real or demo configuration before using these endpoints.

## Read and administration

| Endpoint | Access and scope |
|---|---|
| `GET /api/auth/me` | Basic Auth credentials required. Returns account name and roles. |
| `GET /api/buildings?isDemo=false` | Public buildings for the chosen mode. |
| `GET /api/buildings/{id}/floors?isDemo=false` | Public floors for the selected building and mode. |
| `GET /api/rooms/floor/{floorId}?isDemo=false` | Public floor rooms. |
| `GET /api/rooms/search?query=Lab&buildingId=…&floorId=…` | Public search. Building and floor filters can be supplied together. |
| `GET /api/reference-points/floor/{floorId}?isDemo=false` | Public active reference points. Use `includeInactive=true` for the editor. Coordinate properties are `xCoordinate` and `yCoordinate`. |
| `POST /api/{buildings,floors,rooms,reference-points}` | Admin creation. |
| `PUT` or `DELETE /api/{buildings,floors,rooms,reference-points}/{id}` | Admin editing/deletion. Dependencies can prevent deletion. |
| `GET /api/navigation/graph/{floorId}` | Public graph with `nodes`, `edges`, and weakly connected `componentCount`. |
| `POST /api/admin/navigation/{nodes,edges}` and `PUT`/`DELETE …/{id}` | Admin configuration. Associate a room's entrance node through `associatedRoomId`. |
| `POST /api/navigation/route` | Public route on one `floorId`. Use `startNodeId` or bounded `startX` and `startY`. Use `destinationRoomId` or `destinationNodeId`. Optional `accessibleOnly`. |

The route response reports `pathFound`, nodes with cumulative configured edge distance, total distance, estimated walk time and directions. A successful HTTP response can report that a path is unavailable.

## Survey and feedback

`POST /api/fingerprints` requires the surveyor or admin role. Send `buildingId`, `floorId`, `referencePointId`, stable `clientUploadId`, `demo` and `readings`. Every reading requires `bssid`, `rssi`, `scanUuid` and `timestampMillis`. Optional fields are `ssid`, `frequencyMhz` and `observedAtMillis`. The APs belonging to one scan share its ID and timestamp. Upload acknowledgement includes the session ID, upload ID, scan count and status. Repeating a completed upload ID for the same scope returns the saved session. Reusing a scan ID in a different upload returns 409.

Surveyors and admins can read `GET /api/fingerprints/sessions` and `/stats` by `floorId` and optional `isDemo`. Admins can verify and reject via `POST /api/fingerprints/sessions/{id}/verify` and `/reject`. `GET /api/fingerprints/export` is admin-only and accepts `buildingId`, `floorId`, `isDemo` and `verifiedOnly`. Its `independent_scan` column distinguishes registered scans from legacy rows.

`POST /api/position/feedback` accepts the floor ID, mode flag, predicted and actual coordinates, and an optional comment. Admins review `GET /api/position/feedback/pending?floorId=…` and use `POST /api/position/feedback/{id}/approve` or `/reject`.

## Positioning and models

- `POST /api/position/predict` takes `floorId`, optional `demo` for a mode agreement check, and `readings` with BSSID, RSSI and optional frequency/SSID. A response includes the matched AP count, heuristic reliability, `lowConfidence`, coordinates and `modelVersion`. Real Mode requires at least two known APs.
- `GET /api/ml/status` without a floor reports service health. Supply `floorId` for the selected floor's model status.
- `GET /api/ml/metrics?floorId=…` returns measured metrics available for that model. Missing independent evaluation is explicit and omits accuracy and distance percentiles.
- `POST /api/ml/train` is admin-only. Send `floorId`, optional `demo`, `kNeighbors`, `testSize` and `useDefaultDataset`. Synthetic sample training requires a demo floor with matching reference points. Real training consumes only verified registered scans scoped to the selected floor.
- `PUT /api/ml/active/{version}?floorId=…` is admin-only. It activates a previously trained version of that floor and mode.

Managed FastAPI calls carry `X-Internal-Token`. FastAPI keys models by `building_id`, `floor_id` and `mode`. Both services must share the private token. The ML service stays on loopback in the supported launchers.

HTTP 400 denotes malformed requests or validation failures, 401 missing or invalid authentication, 403 insufficient role, 404 missing entities, 409 duplicate/conflicting state, 422 invalid coordinates, relationships or scan input, and 503 unavailable positioning or service support.
