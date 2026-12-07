"""Run MySQL/FastAPI/Spring integration in disposable directories and loopback ports."""
import argparse
import base64
from contextlib import contextmanager
import json
import os
from pathlib import Path
import socket
import subprocess
import sys
import tempfile
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen
from uuid import uuid4
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
ADMIN = "smoke-admin-password"
TOKEN = "isolated-smoke-token"


def local_port():
    with socket.socket() as server:
        server.bind(("127.0.0.1", 0))
        return server.getsockname()[1]


@contextmanager
def process(command, *, cwd, env=None, shutdown=None):
    with tempfile.TemporaryFile() as output:
        child = subprocess.Popen(command, cwd=cwd, env=env, stdout=output, stderr=subprocess.STDOUT)
        try:
            yield child
        except BaseException:
            output.seek(0)
            print(output.read().decode(errors="replace")[-10000:])
            raise
        finally:
            if child.poll() is None and shutdown is not None:
                shutdown()
                try:
                    child.wait(timeout=10)
                except subprocess.TimeoutExpired:
                    pass
            if child.poll() is None:
                child.terminate()
                child.wait(timeout=20)


def wait_ready(probe, child):
    for _ in range(60):
        if child.poll() is not None:
            raise RuntimeError("Service stopped during startup.")
        try:
            if probe():
                return
        except (OSError, URLError):
            pass
        time.sleep(1)
    raise RuntimeError("Service did not become ready.")


def api(port, path, body=None, method=None, password=ADMIN, expected=200):
    headers = {}
    if password is not None:
        headers["Authorization"] = "Basic " + base64.b64encode(f"admin:{password}".encode()).decode()
    if body is not None:
        headers["Content-Type"] = "application/json"
    request = Request(f"http://127.0.0.1:{port}{path}",
                      data=json.dumps(body).encode() if body is not None else None,
                      headers=headers, method=method)
    try:
        with urlopen(request, timeout=10) as response:
            assert response.status == expected, (path, response.status, expected)
            raw = response.read()
            if not raw:
                return None
            return json.loads(raw) if "json" in response.headers.get("Content-Type", "") else raw.decode()
    except HTTPError as error:
        content = error.read().decode()
        assert error.code == expected, (path, expected, error.code, content)
        return content


def create(port, path, data):
    return api(port, path, data, expected=201)["id"]


def spring_command():
    reports = ROOT / "springboot-backend" / "target" / "surefire-reports"
    report = reports / "TEST-com.indoornav.backend.SecurityAuthorizationTest.xml"
    settings = {entry.get("name"): entry.get("value")
                for entry in ElementTree.parse(report).findall("properties/property")}
    java = Path(settings["java.home"]) / "bin" / ("java.exe" if os.name == "nt" else "java")
    return [str(java), "-cp", settings["java.class.path"], "com.indoornav.backend.IndoorNavApplication"]


def workflow(port):
    assert api(port, "/api/buildings?isDemo=false") == []
    assert api(port, "/api/buildings?isDemo=true") == []
    api(port, "/api/auth/me", password="wrong", expected=401)
    api(port, "/api/buildings", {"name": "Unauthorized"}, password=None, expected=401)
    building = create(port, "/api/buildings", {"name": "Isolated integration fixture", "totalFloors": 2})
    floor = create(port, "/api/floors", {
        "buildingId": building, "floorNumber": 1, "floorName": "Calibration floor",
        "widthMeters": 30, "heightMeters": 20
    })
    other_floor = create(port, "/api/floors", {
        "buildingId": building, "floorNumber": 2, "floorName": "Untrained floor",
        "widthMeters": 30, "heightMeters": 20
    })
    api(port, f"/api/buildings/{building}", method="DELETE", expected=409)
    room = create(port, "/api/rooms", {
        "floorId": floor, "roomNumber": "101", "roomName": "Lab", "roomType": "LAB",
        "centerX": 12, "centerY": 9, "widthMeters": 6, "heightMeters": 5, "doorX": 12, "doorY": 5
    })
    point_ids = [create(port, "/api/reference-points", {
        "floorId": floor, "pointCode": f"P{index}", "xCoordinate": x, "yCoordinate": 5
    }) for index, x in [(1, 2), (2, 12)]]
    api(port, "/api/reference-points", {
        "floorId": floor, "pointCode": "outside", "xCoordinate": 99, "yCoordinate": 5
    }, expected=422)
    start = create(port, "/api/admin/navigation/nodes", {
        "floorId": floor, "nodeCode": "start", "x": 2, "y": 5
    })
    entrance = create(port, "/api/admin/navigation/nodes", {
        "floorId": floor, "nodeCode": "door", "nodeType": "ROOM_DOOR",
        "x": 12, "y": 5, "associatedRoomId": room
    })
    api(port, "/api/admin/navigation/nodes", {
        "floorId": floor, "nodeCode": "duplicate", "x": 12, "y": 5, "associatedRoomId": room
    }, expected=409)
    create(port, "/api/admin/navigation/edges", {
        "sourceNodeId": start, "targetNodeId": entrance, "distanceMeters": 10, "bidirectional": True
    })
    assert api(port, f"/api/navigation/graph/{floor}")["componentCount"] == 1
    route = api(port, "/api/navigation/route", {
        "floorId": floor, "startNodeId": start, "destinationRoomId": room
    })
    assert route["pathFound"] and route["totalDistanceMeters"] == 10
    address = ["AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02"]
    now = int(time.time() * 1000)
    for index, point in enumerate(point_ids):
        for _ in range(2):
            scan = uuid4().hex
            payload = {
                "buildingId": building, "floorId": floor, "referencePointId": point,
                "clientUploadId": uuid4().hex,
                "readings": [
                    {"bssid": ap, "rssi": -35 - 35 * index - offset, "timestampMillis": now,
                     "scanUuid": scan, "observedAtMillis": now - 100}
                    for offset, ap in enumerate(address)
                ],
            }
            first = api(port, "/api/fingerprints", payload, expected=201)
            assert first["sampleCount"] == 1 and first["status"] == "COMPLETED"
            assert api(port, "/api/fingerprints", payload, expected=201)["id"] == first["id"]
            api(port, "/api/fingerprints", {**payload, "clientUploadId": uuid4().hex}, expected=409)
            api(port, f"/api/fingerprints/sessions/{first['id']}/verify", method="POST")
    stats = api(port, f"/api/fingerprints/stats?floorId={floor}&isDemo=false")
    assert stats["verifiedReadings"] == 8 and stats["uniqueScans"] == 4, stats
    export = api(port, f"/api/fingerprints/export?buildingId={building}&floorId={floor}&isDemo=false&verifiedOnly=true")
    assert len(export.splitlines()) == 9 and "independent_scan" in export.splitlines()[0], export
    api(port, "/api/ml/train", {"floorId": floor, "useDefaultDataset": True}, expected=422)
    model = api(port, "/api/ml/train", {"floorId": floor, "kNeighbors": 2, "testSize": 0.5})
    assert model["metrics"]["evaluation"] == "independent_sessions", model
    assert model["metrics"]["total_samples"] == 4
    assert api(port, f"/api/ml/status?floorId={floor}")["version"] == model["version"]
    second = api(port, "/api/ml/train", {"floorId": floor, "kNeighbors": 2, "testSize": 0.5})
    history = api(port, f"/api/ml/versions?floorId={floor}")
    assert len(history) == 2 and history[0]["version"] == second["version"] and history[0]["active"], history
    api(port, f"/api/ml/active/{model['version']}?floorId={floor}", method="PUT")
    assert api(port, f"/api/ml/status?floorId={floor}")["version"] == model["version"]
    assert not api(port, f"/api/ml/status?floorId={other_floor}")["model_loaded"]
    readings = [{"bssid": ap, "rssi": -35 - i, "frequencyMhz": 2412} for i, ap in enumerate(address)]
    predicted = api(port, "/api/position/predict", {"floorId": floor, "demo": False, "readings": readings})
    assert predicted["floorId"] == floor and predicted["predictedReferencePointId"] == point_ids[0], predicted
    assert predicted["estimatedX"] == 2 and not predicted["lowConfidence"] and predicted["modelVersion"] == model["version"], predicted
    feedback = api(port, "/api/position/feedback", {
        "floorId": floor, "demo": False, "predictedX": 2, "predictedY": 5, "actualX": 2.5, "actualY": 5,
    })
    assert api(port, f"/api/position/feedback/pending?floorId={floor}")[0]["id"] == feedback["id"]
    assert api(port, f"/api/position/feedback/{feedback['id']}/approve", method="POST")["status"] == "APPROVED"
    api(port, "/api/position/predict", {"floorId": floor, "demo": False, "readings": readings[:1]}, expected=422)
    api(port, "/api/position/predict", {"floorId": other_floor, "demo": False, "readings": readings}, expected=503)
    api(port, "/api/position/predict", {"floorId": floor, "demo": True, "readings": readings}, expected=422)
    return building, floor, model["version"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mysql-bin", required=True, type=Path)
    args = parser.parse_args()
    suffix = ".exe" if os.name == "nt" else ""
    bin_dir = args.mysql_bin.resolve()
    mysqld, mysql = bin_dir / ("mysqld" + suffix), bin_dir / ("mysql" + suffix)
    db_port, web_port, ml_port = local_port(), local_port(), local_port()
    if len({db_port, web_port, ml_port}) != 3:
        raise RuntimeError("Loopback port allocation collided. Retry the smoke test.")
    with tempfile.TemporaryDirectory(prefix="indoornav-mysql-smoke-", ignore_cleanup_errors=True) as directory:
        work = Path(directory)
        data = work / "mysql"
        init = [str(mysqld), "--no-defaults", f"--basedir={bin_dir.parent}", f"--datadir={data}"]
        subprocess.run(init + ["--initialize-insecure", "--console"], cwd=work, check=True,
                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=120)
        def sql(query):
            return subprocess.run([str(mysql), "--no-defaults", "--protocol=tcp", "-h127.0.0.1",
                                   f"-P{db_port}", "-uroot", "-N", "-B", "-e", query],
                                  cwd=work, capture_output=True, text=True, timeout=10)
        env = dict(os.environ,
                   INDOORNAV_ADMIN_USERNAME="admin", INDOORNAV_ADMIN_PASSWORD=ADMIN,
                   INDOORNAV_ML_TOKEN=TOKEN, INDOORNAV_MODEL_DIR=str(work / "models"),
                   INDOORNAV_BIND_ADDRESS="127.0.0.1",
                   SPRING_DATASOURCE_USERNAME="root", SPRING_DATASOURCE_PASSWORD="",
                   SPRING_PROFILES_ACTIVE="mysql", INDOORNAV_ML_URL=f"http://127.0.0.1:{ml_port}")
        command = spring_command() + [f"--server.port={web_port}"]

        def spring(schema, **overrides):
            db = f"jdbc:mysql://127.0.0.1:{db_port}/{schema}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
            return process(command, cwd=work, env={**env, "SPRING_DATASOURCE_URL": db, **overrides})

        with process(init + ["--console", "--bind-address=127.0.0.1", f"--port={db_port}", "--mysqlx=OFF"],
                     cwd=work, shutdown=lambda: sql("SHUTDOWN")) as db_process:
            wait_ready(lambda: sql("SELECT 1").returncode == 0, db_process)
            for schema in ("indoornav_smoke_fresh", "indoornav_smoke_upgrade"):
                assert sql(f"CREATE DATABASE {schema}").returncode == 0
            with process([sys.executable, "-m", "uvicorn", "main:app", "--host", "127.0.0.1",
                          "--port", str(ml_port)], cwd=ROOT / "ml-service", env=env) as ml:
                wait_ready(lambda: api(ml_port, "/health", password=None)["status"] == "UP", ml)
                with spring("indoornav_smoke_fresh") as backend:
                    wait_ready(lambda: isinstance(api(web_port, "/api/buildings", password=None), list), backend)
                    building, floor, version = workflow(web_port)
                    print("PASS fresh Flyway schema, Hibernate validation, CRUD, scan upload/deduplication, "
                          "verification, scoped training/prediction, weighted route", flush=True)
                with spring("indoornav_smoke_fresh") as backend:
                    wait_ready(lambda: isinstance(api(web_port, "/api/buildings", password=None), list), backend)
                    assert api(web_port, f"/api/buildings/{building}")["id"] == building
                    assert api(web_port, f"/api/ml/status?floorId={floor}")["version"] == version
                    print("PASS database and active model survive backend restart", flush=True)
                with spring("indoornav_smoke_upgrade", SPRING_FLYWAY_TARGET="2",
                            SPRING_JPA_HIBERNATE_DDL_AUTO="none") as backend:
                    wait_ready(lambda: isinstance(api(web_port, "/api/buildings", password=None), list), backend)
                    previous = create(web_port, "/api/buildings", {"name": "Pre-upgrade record", "totalFloors": 1})
                    history = sql("SELECT version FROM indoornav_smoke_upgrade.flyway_schema_history WHERE success=1")
                    assert history.returncode == 0 and history.stdout.splitlines() == ["1", "2"], history.stdout
                with spring("indoornav_smoke_upgrade") as backend:
                    wait_ready(lambda: isinstance(api(web_port, "/api/buildings", password=None), list), backend)
                    assert api(web_port, f"/api/buildings/{previous}")["name"] == "Pre-upgrade record"
                    history = sql("SELECT version FROM indoornav_smoke_upgrade.flyway_schema_history WHERE success=1")
                    assert history.returncode == 0 and history.stdout.splitlines() == ["1", "2", "3", "4"], history.stdout
                    print("PASS V2 upgrade applied V3/V4 and retained existing data", flush=True)


if __name__ == "__main__":
    main()
