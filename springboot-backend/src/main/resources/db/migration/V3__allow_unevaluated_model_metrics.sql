ALTER TABLE ml_model_versions
    MODIFY accuracy DOUBLE NULL,
    MODIFY mean_error_meters DOUBLE NULL,
    MODIFY median_error_meters DOUBLE NULL,
    MODIFY p90_error_meters DOUBLE NULL;
