from secrets import compare_digest
import os
from pathlib import Path
from threading import Lock
from typing import Literal
import pandas as pd
from typing import List, Optional, Dict
from fastapi import Depends, FastAPI, Header, HTTPException, Query, Response
from model_export import export_model
from pydantic import BaseModel, Field
from model import WifiFingerprintModel
from model_store import ModelStore

# File paths for model artifacts
BASE_DIR = os.path.dirname(os.path.abspath(__file__))
model_store = ModelStore(os.environ.get("INDOORNAV_MODEL_DIR", Path(BASE_DIR) / "models" / "scoped"))
training_lock = Lock()
DEFAULT_DATA_FILE = os.path.join(BASE_DIR, "data", "fingerprints_demo.csv")

app = FastAPI(
    title="IndoorNav ML Positioning Service",
    description="FastAPI service for Wi-Fi fingerprint-based indoor positioning using K-Nearest Neighbors.",
    version="1.0.0"
)

DatasetMode = Literal["real", "demo"]


class ModelScope(BaseModel):
    building_id: int = Field(gt=0)
    floor_id: int = Field(gt=0)
    mode: DatasetMode

    def key(self):
        return self.building_id, self.floor_id, self.mode


def query_scope(building_id: int = Query(gt=0), floor_id: int = Query(gt=0),
                mode: DatasetMode = Query()):
    return ModelScope(building_id=building_id, floor_id=floor_id, mode=mode)


def require_internal_token(x_internal_token: Optional[str] = Header(default=None, alias="X-Internal-Token")):
    expected_token = os.environ.get("INDOORNAV_ML_TOKEN", "")
    if not expected_token or not compare_digest((x_internal_token or "").encode(), expected_token.encode()):
        raise HTTPException(status_code=403, detail="A configured internal token is required.")


# Pydantic Request/Response Models
class WifiScanItem(BaseModel):
    bssid: str = Field(pattern=r"(?i)^(?:[0-9a-f]{2}:){5}[0-9a-f]{2}$")
    rssi: int = Field(..., ge=-120, le=0, description="RSSI signal level in dBm e.g. -65")
    frequency_mhz: Optional[int] = Field(None, description="Wi-Fi channel frequency in MHz e.g. 2412 or 5180")
    ssid: Optional[str] = Field(None, description="Network SSID e.g. 'IndoorNav-AP1'")

class PredictRequest(ModelScope):
    readings: List[WifiScanItem] = Field(..., min_length=1, description="List of detected AP scans")

class TrainRecord(BaseModel):
    session_id: int
    reference_point_id: int
    point_code: Optional[str] = "P1"
    x: float
    y: float
    bssid: str
    rssi: int
    frequency_mhz: Optional[int] = 2412
    timestamp: Optional[int] = None
    scan_id: Optional[str] = None

class TrainRequest(ModelScope):
    k_neighbors: Optional[int] = Field(3, ge=1, le=15)
    test_size: Optional[float] = Field(0.2, ge=0.05, le=0.5)
    use_default_dataset: Optional[bool] = False
    records: Optional[List[TrainRecord]] = None
    demo_reference_points: Optional[Dict[str, int]] = None

@app.get("/health")
def health_check():
    return {"status": "UP", "service": "indoornav-ml-service"}


@app.get("/model/status")
def get_model_status(scope: ModelScope = Depends(query_scope)):
    model = model_store.current(scope.key())
    if model is None:
        return {"model_loaded": False, **scope.model_dump()}
    return {
        "model_loaded": True,
        "algorithm": "KNN",
        "k_neighbors": model.classifier.n_neighbors,
        "total_known_bssids": len(model.known_bssids),
        "total_reference_points": len(model.ref_point_coords),
        "last_trained_at": model.last_trained_at,
        "version": model.model_version,
        **scope.model_dump(),
    }


@app.get("/model/export", dependencies=[Depends(require_internal_token)])
def export_active_model(response: Response, scope: ModelScope = Depends(query_scope)):
    model = model_store.current(scope.key())
    if model is None:
        raise HTTPException(status_code=404, detail="No active model for this building, floor and mode.")
    response.headers["Cache-Control"] = "no-store"
    return export_model(model, scope)


@app.get("/model/metrics")
def get_model_metrics(scope: ModelScope = Depends(query_scope)):
    model = model_store.current(scope.key())
    if model is None:
        raise HTTPException(status_code=404, detail="No model for this building, floor and mode.")
    return model.metrics


@app.post("/train", dependencies=[Depends(require_internal_token)])
def train_model(request: TrainRequest):
    if bool(request.records) == bool(request.use_default_dataset):
        raise HTTPException(status_code=400, detail="Choose exactly one training dataset.")
    if request.use_default_dataset and request.mode != "demo":
        raise HTTPException(status_code=422, detail="Synthetic fingerprints are only allowed in Demo Mode.")
    if not training_lock.acquire(blocking=False):
        raise HTTPException(status_code=409, detail="Model training is already running.")
    try:
        if request.use_default_dataset:
            data = pd.read_csv(DEFAULT_DATA_FILE)
            if not request.demo_reference_points:
                raise ValueError("Provide the demo floor's reference-point mapping.")
            data["reference_point_id"] = data["point_code"].map(request.demo_reference_points)
            if data["reference_point_id"].isna().any():
                raise ValueError("Demo floor does not have all reference points required by the sample dataset.")
        else:
            data = pd.DataFrame([record.model_dump() for record in request.records])
        model = WifiFingerprintModel(k_neighbors=request.k_neighbors or 3)
        metrics = model.train(data, test_size=request.test_size or 0.2, independent=request.mode == "real")
        model_store.publish(request.key(), model)
        return {"message": "Model training completed.", "version": model.model_version, "metrics": metrics}
    except (ValueError, FileNotFoundError) as error:
        raise HTTPException(status_code=422, detail=str(error)) from error
    finally:
        training_lock.release()


@app.put("/model/active/{version}", dependencies=[Depends(require_internal_token)])
def activate_model(version: str, scope: ModelScope = Depends(query_scope)):
    if len(version) != 32 or any(char not in "0123456789abcdef" for char in version):
        raise HTTPException(status_code=422, detail="Invalid model version.")
    if not training_lock.acquire(blocking=False):
        raise HTTPException(status_code=409, detail="Model training is already running.")
    try:
        model_store.activate(scope.key(), version)
        return {"version": version, **scope.model_dump()}
    except FileNotFoundError as error:
        raise HTTPException(status_code=404, detail="Model version does not exist in this scope.") from error
    finally:
        training_lock.release()


@app.post("/predict")
def predict_location(request: PredictRequest):
    model = model_store.current(request.key())
    if model is None:
        raise HTTPException(status_code=503, detail="No model for this building, floor and mode.")
    try:
        prediction = model.predict([reading.model_dump() for reading in request.readings])
    except ValueError as error:
        raise HTTPException(status_code=400, detail=str(error)) from error
    if request.mode == "real" and prediction["matched_aps_count"] < 2:
        raise HTTPException(status_code=422, detail="At least two known access points are required for Real Mode.")
    return {**prediction, **request.model_dump(exclude={"readings"}), "model_version": model.model_version}


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="127.0.0.1", port=8000)
