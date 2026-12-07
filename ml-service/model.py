import os
import math
import joblib
import numpy as np
import pandas as pd
from typing import Dict, List, Tuple, Any, Optional
from sklearn.neighbors import KNeighborsClassifier
from sklearn.model_selection import GroupShuffleSplit, train_test_split
from datetime import datetime, timezone

DEFAULT_MISSING_RSSI = -100.0  # Floor RSSI in dBm when AP is not detected

class WifiFingerprintModel:
    def __init__(self, k_neighbors: int = 3, missing_rssi: float = DEFAULT_MISSING_RSSI):
        self.k_neighbors = k_neighbors
        self.missing_rssi = missing_rssi
        self.classifier: Optional[KNeighborsClassifier] = None
        self.training_labels = np.array([], dtype=int)
        self.known_bssids: List[str] = []
        self.ref_point_coords: Dict[int, Tuple[float, float, str]] = {} # id -> (x, y, code)
        self.metrics: Dict[str, Any] = {}
        self.last_trained_at: Optional[str] = None
        self.model_version: str = "v1.0"

    @staticmethod
    def normalize_dataset(df: pd.DataFrame) -> pd.DataFrame:
        required = {"session_id", "reference_point_id", "x", "y", "bssid", "rssi"}
        if df.empty or not required.issubset(df.columns):
            raise ValueError("Training requires scan sessions, reference points, coordinates and Wi-Fi observations.")
        data = df.copy()
        data["bssid"] = data["bssid"].astype(str).str.strip().str.lower()
        if not data["bssid"].str.fullmatch(r"(?:[0-9a-f]{2}:){5}[0-9a-f]{2}").all():
            raise ValueError("Training contains an invalid BSSID.")
        for column in ("x", "y", "rssi", "session_id", "reference_point_id"):
            data[column] = pd.to_numeric(data[column], errors="raise")
            if not np.isfinite(data[column]).all():
                raise ValueError(f"Training contains invalid {column} values.")
        if not data["rssi"].between(-120, 0).all() or (data[["x", "y"]] < 0).any().any():
            raise ValueError("Training coordinates or RSSI are out of range.")
        for column in ("session_id", "reference_point_id"):
            if (data[column] <= 0).any() or (data[column] % 1 != 0).any():
                raise ValueError(f"{column} must contain positive integer IDs.")
        if "point_code" not in data:
            data["point_code"] = data["reference_point_id"].map(lambda point: f"P{point}")
        data["point_code"] = data["point_code"].fillna(data["reference_point_id"].map(lambda point: f"P{point}"))
        coordinates = data[["reference_point_id", "x", "y", "point_code"]].drop_duplicates()
        if coordinates["reference_point_id"].duplicated().any():
            raise ValueError("A reference point has inconsistent labels or coordinates.")
        return data

    @staticmethod
    def scan_groups(data: pd.DataFrame, independent: bool):
        if "scan_id" in data and data["scan_id"].fillna("").astype(str).str.strip().ne("").all():
            keys = ["session_id", "scan_id"]
        elif independent:
            raise ValueError("Verified real readings require a scan ID for each independent scan.")
        elif "timestamp" in data and data["timestamp"].notna().all():
            keys = ["session_id", "timestamp"]
        else:
            keys = ["session_id"]
        groups = list(data.groupby(keys))
        if any(group["reference_point_id"].nunique() != 1 for _, group in groups):
            raise ValueError("A scan cannot contain observations from multiple reference points.")
        return groups

    def features(self, scans):
        rows, labels, coordinates = [], [], []
        for _, group in scans:
            strongest = group.groupby("bssid")["rssi"].max()
            rows.append([strongest.get(bssid, self.missing_rssi) for bssid in self.known_bssids])
            labels.append(int(group["reference_point_id"].iloc[0]))
            coordinates.append(group[["x", "y"]].iloc[0].to_numpy())
        return np.asarray(rows, dtype=np.float32), np.asarray(labels), np.asarray(coordinates, dtype=np.float32)

    def train(self, df: pd.DataFrame, test_size: float = 0.2, random_state: int = 42,
              independent: bool = False) -> Dict[str, Any]:
        data = self.normalize_dataset(df)
        scans = self.scan_groups(data, independent)
        labels = np.array([group["reference_point_id"].iloc[0] for _, group in scans])
        sessions = np.array([group["session_id"].iloc[0] for _, group in scans])
        indices = np.arange(len(scans))
        train_indices, test_indices = indices, np.array([], dtype=int)
        limitation = None
        if independent:
            # Search whole-session splits and require every reference point in both partitions.
            if len(set(sessions)) >= 2:
                splits = GroupShuffleSplit(n_splits=64, test_size=test_size, random_state=random_state)
                for candidate_train, candidate_test in splits.split(indices, labels, sessions):
                    if (len(candidate_train) >= self.k_neighbors
                            and set(labels[candidate_train]) == set(labels) == set(labels[candidate_test])):
                        train_indices, test_indices = candidate_train, candidate_test
                        break
            if not len(test_indices):
                limitation = "Independent evaluation unavailable. Collect separate sessions covering every reference point."
        else:
            train_indices, test_indices = train_test_split(
                indices, test_size=test_size, random_state=random_state, stratify=labels
            )
        if len(train_indices) < self.k_neighbors:
            raise ValueError(f"Only {len(train_indices)} training scans are available for k={self.k_neighbors}.")

        train_scans = [scans[i] for i in train_indices]
        training_rows = pd.concat([group for _, group in train_scans])
        self.known_bssids = sorted(training_rows["bssid"].unique())
        self.ref_point_coords = {
            int(row.reference_point_id): (float(row.x), float(row.y), str(row.point_code))
            for row in training_rows.drop_duplicates("reference_point_id").itertuples()
        }
        X_train, self.training_labels, _ = self.features(train_scans)
        self.classifier = KNeighborsClassifier(n_neighbors=self.k_neighbors, weights="distance", metric="euclidean")
        self.classifier.fit(X_train, self.training_labels)
        self.metrics = {
            "total_samples": len(scans), "train_samples": len(train_indices), "test_samples": len(test_indices),
            "reference_points": len(self.ref_point_coords), "collection_sessions": len(set(sessions)),
            "k_neighbors": self.k_neighbors, "feature_count": len(self.known_bssids),
            "evaluation": "independent_sessions" if independent and len(test_indices) else
                          "unavailable" if independent else "synthetic_scan_holdout",
            "evaluation_limitation": limitation,
        }
        if len(test_indices):
            X_test, y_test, coordinates = self.features([scans[i] for i in test_indices])
            distances, neighbors = self.classifier.kneighbors(X_test)
            estimates = [
                self.neighbor_weights(distance) @ np.array([self.ref_point_coords[int(label)][:2]
                    for label in self.training_labels[neighbor]])
                for distance, neighbor in zip(distances, neighbors)
            ]
            errors = np.linalg.norm(np.array(estimates) - coordinates, axis=1)
            self.metrics.update({
                "accuracy": round(float(np.mean(self.classifier.predict(X_test) == y_test)), 4),
                "mean_error_meters": round(float(np.mean(errors)), 3),
                "median_error_meters": round(float(np.median(errors)), 3),
                "p90_error_meters": round(float(np.percentile(errors, 90)), 3),
                "max_error_meters": round(float(np.max(errors)), 3),
            })
        self.last_trained_at = datetime.now(timezone.utc).isoformat()
        return self.metrics

    @staticmethod
    def neighbor_weights(distances):
        exact = distances == 0
        weights = exact.astype(float) if exact.any() else 1.0 / distances
        return weights / weights.sum()

    def predict(self, readings: List[Dict[str, Any]]) -> Dict[str, Any]:
        """
        Receives real-time scan readings: [{bssid: str, rssi: int, frequency: int}]
        Returns predicted reference point, estimated (x, y) coordinates, confidence score, and top neighbors.
        """
        if self.classifier is None:
            raise RuntimeError("Model has not been trained or loaded yet.")

        if not readings:
            raise ValueError("No Wi-Fi scan readings provided.")

        # Map readings by BSSID (case insensitive)
        rssi_map = {}
        for reading in readings:
            bssid = reading["bssid"].strip().lower()
            strength = reading["rssi"]
            rssi_map[bssid] = max(strength, rssi_map.get(bssid, -120))

        # Match with known BSSIDs
        matched_count = 0
        vector = []
        for b in self.known_bssids:
            if b.lower() in rssi_map:
                vector.append(rssi_map[b.lower()])
                matched_count += 1
            else:
                vector.append(self.missing_rssi)

        if matched_count == 0:
            raise ValueError("None of the scanned BSSIDs match known reference access points.")

        X_input = np.array([vector], dtype=np.float32)

        # Discrete classification prediction
        pred_ref_id = int(self.classifier.predict(X_input)[0])

        # Continuous coordinate prediction via k-nearest weighted centroid
        distances, indices = self.classifier.kneighbors(X_input)
        dists = distances[0]
        idxs = indices[0]

        norm_weights = self.neighbor_weights(dists)
        neighbor_classes = self.training_labels[idxs]
        neighbor_info = []
        est_x = 0.0
        est_y = 0.0

        for w, d, c_id in zip(norm_weights, dists, neighbor_classes):
            c_id = int(c_id)
            px, py, code = self.ref_point_coords[c_id]
            est_x += float(w * px)
            est_y += float(w * py)
            neighbor_info.append({
                "reference_point_id": c_id,
                "point_code": code,
                "distance": round(float(d), 3),
                "weight": round(float(w), 3)
            })

        # Confidence: scaled by nearest distance and ratio of matched APs
        min_dist = float(dists[0])
        # Lower Euclidean distance in signal space means higher confidence
        signal_confidence = math.exp(-min_dist / 30.0)
        ap_match_ratio = matched_count / len(self.known_bssids)
        confidence = round(float(0.7 * signal_confidence + 0.3 * ap_match_ratio), 3)
        confidence = min(1.0, max(0.0, confidence))

        ref_px, ref_py, ref_code = self.ref_point_coords[pred_ref_id]

        return {
            "predicted_reference_point_id": pred_ref_id,
            "point_code": ref_code,
            "estimated_x": round(est_x, 2),
            "estimated_y": round(est_y, 2),
            "reference_x": round(ref_px, 2),
            "reference_y": round(ref_py, 2),
            "confidence": confidence,
            "matched_aps_count": matched_count,
            "total_known_aps": len(self.known_bssids),
            "is_low_confidence": matched_count < 2 or confidence < 0.40,
            "nearest_neighbors": neighbor_info
        }

    def save(self, model_path: str, meta_path: str):
        """Saves model and metadata using joblib."""
        os.makedirs(os.path.dirname(os.path.abspath(model_path)), exist_ok=True)
        os.makedirs(os.path.dirname(os.path.abspath(meta_path)), exist_ok=True)

        joblib.dump(self.classifier, model_path)
        meta = {
            "known_bssids": self.known_bssids,
            "training_labels": self.training_labels,
            "ref_point_coords": self.ref_point_coords,
            "metrics": self.metrics,
            "k_neighbors": self.k_neighbors,
            "missing_rssi": self.missing_rssi,
            "last_trained_at": self.last_trained_at,
            "model_version": self.model_version
        }
        joblib.dump(meta, meta_path)

    def load(self, model_path: str, meta_path: str) -> bool:
        """Loads model and metadata from joblib files."""
        if not (os.path.exists(model_path) and os.path.exists(meta_path)):
            return False
        self.classifier = joblib.load(model_path)
        meta = joblib.load(meta_path)
        if "training_labels" not in meta:
            raise ValueError("Legacy model has no public neighbor labels. Retraining is required.")
        self.training_labels = meta["training_labels"]
        self.known_bssids = meta.get("known_bssids", [])
        self.ref_point_coords = meta.get("ref_point_coords", {})
        self.metrics = meta.get("metrics", {})
        self.k_neighbors = meta.get("k_neighbors", 3)
        self.missing_rssi = meta.get("missing_rssi", DEFAULT_MISSING_RSSI)
        self.last_trained_at = meta.get("last_trained_at")
        self.model_version = meta.get("model_version", "v1.0")
        return True
