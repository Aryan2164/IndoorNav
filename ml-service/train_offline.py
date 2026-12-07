"""Evaluate an explicit CSV offline. This command never activates a served model."""
import argparse
import json
from pathlib import Path

import joblib
import pandas as pd

from model import WifiFingerprintModel


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("dataset", type=Path)
    parser.add_argument("--mode", choices=("real", "demo"), required=True)
    parser.add_argument("--k", type=int, default=3)
    parser.add_argument("--test-size", type=float, default=0.2)
    parser.add_argument("--artifact", type=Path, help="Write to a new file for offline inspection.")
    args = parser.parse_args()
    data = pd.read_csv(args.dataset).rename(columns={"scan_uuid": "scan_id"})
    if args.mode == "real":
        required = {"is_verified", "is_demo", "floor_id", "building_id", "independent_scan"}
        if not required.issubset(data.columns):
            parser.error("Real evaluation requires a scoped and verified Spring Boot CSV export.")
        if not data["is_verified"].eq(True).all() or not data["is_demo"].eq(False).all():
            parser.error("Real evaluation requires verified real readings only.")
        data = data[data["independent_scan"].eq(True)]
        if data["floor_id"].nunique() != 1 or data["building_id"].nunique() != 1:
            parser.error("Export exactly one real building and floor.")
    model = WifiFingerprintModel(k_neighbors=args.k)
    metrics = model.train(data, args.test_size, independent=args.mode == "real")
    print(json.dumps({"mode": args.mode, **metrics}, indent=2))
    if args.artifact is not None:
        with args.artifact.open("xb") as output:
            joblib.dump(model, output)


if __name__ == "__main__":
    main()
