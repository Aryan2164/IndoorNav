import os
import pytest
import pandas as pd
from fastapi.testclient import TestClient

import sys
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

import main
from model_store import ModelStore

client = TestClient(main.app)
DEMO = {"building_id": 10, "floor_id": 20, "mode": "demo"}
TOKEN = {"X-Internal-Token": "test-token"}
DEMO_TRAIN = {
    **DEMO, "use_default_dataset": True,
    "demo_reference_points": {f"P{i}": i + 100 for i in range(1, 11)},
}


@pytest.fixture(scope="module", autouse=True)
def isolated_models(tmp_path_factory):
    with pytest.MonkeyPatch.context() as patch:
        root = tmp_path_factory.mktemp("model-store")
        patch.setattr(main, "model_store", ModelStore(root))
        patch.setenv("INDOORNAV_ML_TOKEN", "test-token")
        response = client.post("/train", json=DEMO_TRAIN, headers=TOKEN)
        assert response.status_code == 200, response.text
        yield root

def test_health_check():
    response = client.get("/health")
    assert response.status_code == 200
    data = response.json()
    assert data["status"] == "UP"
    assert data["service"] == "indoornav-ml-service"

def test_model_status():
    response = client.get("/model/status", params=DEMO)
    assert response.status_code == 200
    data = response.json()
    assert data["model_loaded"] is True
    assert data["algorithm"] == "KNN"
    assert data["total_known_bssids"] == 6

def test_model_metrics():
    response = client.get("/model/metrics", params=DEMO)
    assert response.status_code == 200
    data = response.json()
    assert "accuracy" in data
    assert "mean_error_meters" in data
    assert "median_error_meters" in data
    assert "p90_error_meters" in data

def test_predict_successful():
    payload = {
        **DEMO,
        "readings": [
            {"bssid": "00:11:22:33:44:01", "rssi": -45, "frequency_mhz": 2412},
            {"bssid": "00:11:22:33:44:02", "rssi": -65, "frequency_mhz": 2437},
            {"bssid": "00:11:22:33:44:03", "rssi": -72, "frequency_mhz": 5180}
        ]
    }
    response = client.post("/predict", json=payload)
    assert response.status_code == 200
    data = response.json()
    assert "predicted_reference_point_id" in data
    assert "estimated_x" in data
    assert "estimated_y" in data
    assert "confidence" in data
    assert "nearest_neighbors" in data
    assert len(data["nearest_neighbors"]) > 0

def test_predict_missing_ap_floor_handling():
    # Only 1 known AP provided; others should be treated as missing (-100 dBm)
    payload = {
        **DEMO,
        "readings": [
            {"bssid": "00:11:22:33:44:04", "rssi": -40, "frequency_mhz": 5240}
        ]
    }
    response = client.post("/predict", json=payload)
    assert response.status_code == 200
    data = response.json()
    assert data["matched_aps_count"] == 1
    assert data["total_known_aps"] == 6

def test_predict_unmatched_bssids_error():
    # When no known APs are detected, do not fabricate results; return 400 error
    payload = {
        **DEMO,
        "readings": [
            {"bssid": "AA:BB:CC:DD:EE:FF", "rssi": -50, "frequency_mhz": 2412}
        ]
    }
    response = client.post("/predict", json=payload)
    assert response.status_code == 400
    assert "None of the scanned BSSIDs match" in response.json()["detail"]

def test_predict_empty_readings_error():
    payload = {
        **DEMO,
        "readings": []
    }
    response = client.post("/predict", json=payload)
    assert response.status_code in [400, 422]

def test_train_endpoint_with_default_data():
    assert client.post("/train", json=DEMO_TRAIN).status_code == 403
    response = client.post("/train", json=DEMO_TRAIN, headers=TOKEN)
    assert response.status_code == 200, response.text
    metrics = response.json()["metrics"]
    assert metrics["evaluation"] == "synthetic_scan_holdout"
    assert 0 <= metrics["accuracy"] <= 1


def test_training_is_disabled_without_configured_token(monkeypatch):
    monkeypatch.delenv("INDOORNAV_ML_TOKEN", raising=False)
    assert client.post("/train", json=DEMO_TRAIN).status_code == 403


def test_demo_predictions_are_isolated():
    readings = [{"bssid": "00:11:22:33:44:01", "rssi": -45}]
    for scope in ({**DEMO, "mode": "real"}, {**DEMO, "floor_id": 21}, {**DEMO, "building_id": 11}):
        assert client.post("/predict", json={**scope, "readings": readings}).status_code == 503
    assert client.post("/train", json={**DEMO_TRAIN, "mode": "real"}, headers=TOKEN).status_code == 422


def real_records():
    records = []
    for session in range(1, 5):
        for point in (1, 2):
            for ap in (1, 2):
                records.append({
                    "session_id": session, "scan_id": f"{session}-{point}", "reference_point_id": point,
                    "point_code": f"P{point}", "x": point * 5.0, "y": 4.0,
                    "bssid": f"AA:BB:CC:DD:EE:0{ap}", "rssi": -20 - point * 15 - ap,
                })
    return records


def test_independent_evaluation_and_version_rollback(isolated_models, monkeypatch):
    scope = {**DEMO, "mode": "real"}
    payload = {**scope, "records": real_records(), "k_neighbors": 2}
    first = client.post("/train", json=payload, headers=TOKEN)
    assert first.status_code == 200, first.text
    assert first.json()["metrics"]["evaluation"] == "independent_sessions"
    assert first.json()["metrics"]["total_samples"] == 8
    second = client.post("/train", json=payload, headers=TOKEN)
    assert second.status_code == 200, second.text
    assert first.json()["version"] != second.json()["version"]
    assert client.get("/model/export", params=scope, headers=TOKEN).json()["model_version"] == second.json()["version"]
    monkeypatch.setattr(main, "model_store", ModelStore(isolated_models))
    assert client.get("/model/status", params=scope).json()["version"] == second.json()["version"]
    endpoint = "/model/active/" + first.json()["version"]
    assert client.put(endpoint, params=scope).status_code == 403
    assert client.put(endpoint, params=DEMO, headers=TOKEN).status_code == 404
    assert client.put(endpoint, params=scope, headers=TOKEN).status_code == 200
    assert client.get("/model/status", params=scope).json()["version"] == first.json()["version"]
    assert client.get("/model/export", params=scope, headers=TOKEN).json()["model_version"] == first.json()["version"]
    scans = [{"bssid": "aa:bb:cc:dd:ee:01", "rssi": -39}, {"bssid": "aa:bb:cc:dd:ee:02", "rssi": -40}]
    assert client.post("/predict", json={**scope, "readings": scans[:1]}).status_code == 422
    assert client.post("/predict", json={**scope, "readings": scans}).status_code == 200


def test_unavailable_evaluation_and_inconsistent_scan():
    records = [row for row in real_records() if row["session_id"] == 1]
    model = main.WifiFingerprintModel(k_neighbors=1)
    metrics = model.train(pd.DataFrame(records), independent=True)
    assert metrics["evaluation"] == "unavailable"
    assert metrics["test_samples"] == 0
    assert "accuracy" not in metrics
    records[0]["reference_point_id"] = 2
    with pytest.raises(ValueError, match="inconsistent"):
        model.train(pd.DataFrame(records), independent=True)


def test_rejects_overlapping_training():
    with main.training_lock:
        response = client.post("/train", json=DEMO_TRAIN, headers=TOKEN)
    assert response.status_code == 409

def test_export_requires_token_and_exact_scope(tmp_path, monkeypatch):
    monkeypatch.setattr(main, "model_store", ModelStore(tmp_path))
    assert client.post("/train", json=DEMO_TRAIN, headers=TOKEN).status_code == 200
    endpoint = "/model/export"
    assert client.get(endpoint, params=DEMO).status_code == 403
    assert client.get(endpoint, params=DEMO, headers={"X-Internal-Token": "bad"}).status_code == 403
    for override in ({"building_id": 999}, {"floor_id": 999}, {"mode": "real"}):
        assert client.get(endpoint, params={**DEMO, **override}, headers=TOKEN).status_code == 404
    assert client.get(endpoint, params={**DEMO, "floor_id": 0}, headers=TOKEN).status_code == 422


@pytest.mark.parametrize("mode", ["demo", "real"])
def test_export_reproduces_online_prediction(mode):
    import math
    import numpy as np
    from sklearn.neighbors import KNeighborsClassifier

    scope = {**DEMO, "mode": mode}
    if mode == "real":
        trained = client.post("/train", json={**scope, "records": real_records(), "k_neighbors": 2}, headers=TOKEN)
        assert trained.status_code == 200
    response = client.get("/model/export", params=scope, headers=TOKEN)
    assert response.status_code == 200
    assert response.headers["cache-control"] == "no-store"
    exported = response.json()
    active = client.get("/model/status", params=scope).json()
    assert exported["schema_version"] == 1
    assert exported["model_version"] == active["version"]
    assert {key: exported[key] for key in scope} == scope
    assert TOKEN["X-Internal-Token"] not in response.text

    prep, search = exported["preprocessing"], exported["search"]
    fixtures = exported["training_vectors"]
    labels = np.asarray(exported["training_labels"])
    fitted = KNeighborsClassifier(n_neighbors=exported["k_neighbors"], weights="distance",
                                 algorithm=search["algorithm"], leaf_size=search["leaf_size"],
                                 metric=exported["distance"]["metric"])
    fitted.fit(np.asarray(fixtures, dtype=prep["feature_dtype"]), labels)
    if "tree" in search:
        assert fitted._tree.get_arrays()[1].tolist() == search["tree"]["row_indices"]
    points = {point["id"]: point for point in exported["reference_points"]}
    first, second = exported["bssids"][:2]
    # Includes strongest-duplicate preprocessing, missing features and exact-distance ties.
    scans = [[{"bssid": first.upper(), "rssi": -90}, {"bssid": first, "rssi": -37},
              {"bssid": second, "rssi": -38}, {"bssid": "ff:ff:ff:ff:ff:ff", "rssi": -30}]]
    scans.append([{"bssid": bssid, "rssi": int(rssi)}
                  for bssid, rssi in zip(exported["bssids"], fixtures[0]) if rssi != prep["missing_rssi"]])
    for readings in scans:
        online = client.post("/predict", json={**scope, "readings": readings})
        assert online.status_code == 200
        prediction = online.json()
        assert prediction["model_version"] == exported["model_version"]
        strongest = {}
        for reading in readings:
            address = reading["bssid"].strip().lower()
            strongest[address] = max(strongest.get(address, -120), reading["rssi"])
        query = np.array([[strongest.get(bssid, prep["missing_rssi"]) for bssid in exported["bssids"]]],
                         dtype=prep["query_dtype"])
        result_distances, result_rows = fitted.kneighbors(query)
        distances, rows = result_distances[0], result_rows[0]
        exact = distances == 0
        weights = exact.astype(float) if exact.any() else 1 / distances
        neighbor_labels = labels[rows]
        votes = {label: weights[neighbor_labels == label].sum() for label in set(neighbor_labels)}
        winner = min(votes, key=lambda label: (-votes[label], label))
        assert prediction["predicted_reference_point_id"] == winner == fitted.predict(query)[0]
        normalized = weights / weights.sum()
        weighting = exported["weighting"]
        for axis in ("x", "y"):
            expected = round(sum(float(weight * points[label][axis]) for weight, label in zip(normalized, neighbor_labels)),
                             weighting["coordinate_decimals"])
            assert prediction["estimated_" + axis] == expected
        assert [entry["reference_point_id"] for entry in prediction["nearest_neighbors"]] == neighbor_labels.tolist()
        confidence = exported["confidence"]
        matched = len(set(strongest).intersection(exported["bssids"]))
        score = round(confidence["signal_weight"] * math.exp(-float(distances[0]) / confidence["distance_scale"])
                      + confidence["overlap_weight"] * matched / len(exported["bssids"]), confidence["decimals"])
        assert prediction["confidence"] == score
        assert prediction["is_low_confidence"] == (matched < confidence["low_if_matched_aps_below"]
                                                   or score < confidence["low_below"])

def test_requested_k_is_exported_and_oversized_k_keeps_active_model():
    scope = {**DEMO, "mode": "real"}
    payload = {**scope, "records": real_records(), "k_neighbors": 5}
    trained = client.post("/train", json=payload, headers=TOKEN)
    assert trained.status_code == 200, trained.text
    assert trained.json()["metrics"]["k_neighbors"] == 5
    rejected = client.post("/train", json={**payload, "k_neighbors": 9}, headers=TOKEN)
    assert rejected.status_code == 422
    assert "Only 8 training scans" in rejected.json()["detail"]
    assert client.get("/model/status", params=scope).json()["k_neighbors"] == 5
    exported = client.get("/model/export", params=scope, headers=TOKEN).json()
    assert exported["schema_version"] == 1
    assert exported["k_neighbors"] == 5
    assert exported["model_version"] == trained.json()["version"]
