"""Persist complete KNN versions and activate them atomically per site and mode."""
import os
from functools import lru_cache
from pathlib import Path
from tempfile import NamedTemporaryFile
from uuid import uuid4

import joblib


class ModelStore:
    def __init__(self, root):
        self.root = Path(root)

    def directory(self, building_id, floor_id, mode):
        return self.root / mode / str(building_id) / str(floor_id)

    def current(self, scope):
        directory = self.directory(*scope)
        try:
            version = (directory / "active").read_text(encoding="ascii").strip()
        except FileNotFoundError:
            return None
        if len(version) != 32 or any(char not in "0123456789abcdef" for char in version):
            raise ValueError("Invalid active model version.")
        model = self.load_version(directory, version)
        if model.scope != scope or model.model_version != version:
            raise ValueError("Active model artifact has an inconsistent scope.")
        return model

    @staticmethod
    @lru_cache(maxsize=16)
    def load_version(directory, version):
        return joblib.load(directory / f"{version}.joblib")

    @staticmethod
    def atomic_write(path, write):
        with NamedTemporaryFile(dir=path.parent, delete=False) as temporary:
            temporary_path = Path(temporary.name)
            try:
                write(temporary)
                temporary.flush()
                os.fsync(temporary.fileno())
            except BaseException:
                temporary.close()
                temporary_path.unlink(missing_ok=True)
                raise
        try:
            os.replace(temporary_path, path)
        finally:
            temporary_path.unlink(missing_ok=True)

    def activate(self, scope, version):
        directory = self.directory(*scope)
        model = self.load_version(directory, version)
        if model.scope != scope or model.model_version != version:
            raise ValueError("Model artifact does not belong to the requested scope.")
        self.atomic_write(directory / "active", lambda stream: stream.write(version.encode("ascii")))
        return model

    def publish(self, scope, model):
        directory = self.directory(*scope)
        directory.mkdir(parents=True, exist_ok=True)
        version = uuid4().hex
        model.model_version = version
        model.scope = scope
        self.atomic_write(directory / f"{version}.joblib", lambda stream: joblib.dump(model, stream))
        return self.activate(scope, version)
