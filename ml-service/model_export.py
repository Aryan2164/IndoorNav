"""Read-only JSON contract for exporting an already fitted IndoorNav model."""
import numpy as np
import sklearn
from sklearn.metrics._pairwise_distances_reduction import ArgKmin
from sklearn.utils._openmp_helpers import _openmp_effective_n_threads


def export_model(model, scope):
    classifier = model.classifier
    # scikit-learn has no public fitted-vector accessor for brute-force KNN.
    vectors = classifier._fit_X
    algorithm = classifier._fit_method
    search = {
        "algorithm": algorithm,
        "leaf_size": classifier.leaf_size,
        "sklearn_version": sklearn.__version__,
        "numpy_version": np.__version__,
        "equal_distance_policy": "native_search_order_no_secondary_row_sort",
    }
    if algorithm == "brute":
        query = np.zeros((1, vectors.shape[1]), dtype=np.float32)
        accelerated = ArgKmin.is_usable_for(query, vectors, classifier.effective_metric_)
        search["implementation"] = "sklearn_argkmin" if accelerated else "numpy_argpartition"
        if accelerated:
            search["strategy"] = "auto"
            search["chunk_size"] = sklearn.get_config()["pairwise_dist_chunk_size"]
            search["openmp_threads"] = _openmp_effective_n_threads()
    else:
        tree = classifier._tree
        data, rows, nodes, bounds = tree.get_arrays()
        search["tree"] = {
            "data_dtype": data.dtype.name,
            "dual_tree": False,
            "breadth_first": False,
            "sort_results": True,
            "row_indices": rows.tolist(),
            "node_fields": list(nodes.dtype.names),
            "nodes": nodes.tolist(),
            "bounds": bounds.tolist(),
        }

    return {
        "schema_version": 1,
        "model_version": model.model_version,
        "building_id": scope.building_id,
        "floor_id": scope.floor_id,
        "mode": scope.mode,
        "k_neighbors": classifier.n_neighbors,
        "bssids": model.known_bssids,
        "training_vectors": vectors.tolist(),
        "training_labels": model.training_labels.tolist(),
        "reference_points": [
            {"id": point, "x": x, "y": y, "point_code": code}
            for point, (x, y, code) in sorted(model.ref_point_coords.items())
        ],
        "preprocessing": {
            "missing_rssi": model.missing_rssi,
            "rssi_range": [-120, 0],
            "bssid_format": "six_colon_separated_hex_octets",
            "bssid_normalization": "strip_lowercase",
            "duplicate_bssid": "strongest_rssi",
            "unknown_bssid": "ignore",
            "feature_dtype": vectors.dtype.name,
            "query_dtype": "float32",
            "minimum_matched_aps": 2 if scope.mode == "real" else 1,
        },
        "distance": {"metric": classifier.effective_metric_, "parameters": classifier.effective_metric_params_},
        "search": search,
        "weighting": {
            "method": "inverse_distance",
            "zero_distance": "only_exact_matches_equal_weight",
            "class_vote": "sum_unnormalized_weights",
            "class_tie_break": "lowest_numeric_label",
            "coordinates": "normalized_weighted_centroid",
            "rounding": "python_round",
            "coordinate_decimals": 2,
            "neighbor_decimals": 3,
        },
        "confidence": {
            "formula": "signal_weight * exp(-nearest_distance / distance_scale) + overlap_weight * matched_aps / vocabulary_size",
            "signal_weight": 0.7,
            "distance_scale": 30.0,
            "overlap_weight": 0.3,
            "decimals": 3,
            "clamp": [0.0, 1.0],
            "low_below": 0.40,
            "low_if_matched_aps_below": 2,
        },
    }
