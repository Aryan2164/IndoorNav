package com.indoornav.backend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ml_model_versions")
public class MlModelVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_tag", nullable = false, unique = true, length = 50)
    private String versionTag;

    @Column(nullable = false, length = 50)
    private String algorithm = "KNN";

    @Column(name = "k_neighbors", nullable = false)
    private int kNeighbors = 3;

    private Double accuracy;

    @Column(name = "mean_error_meters")
    private Double meanErrorMeters;

    @Column(name = "median_error_meters")
    private Double medianErrorMeters;

    @Column(name = "p90_error_meters")
    private Double p90ErrorMeters;

    @Column(name = "total_training_samples", nullable = false)
    private int totalTrainingSamples;

    @Column(name = "model_file_path", nullable = false)
    private String modelFilePath;

    @Column(name = "feature_meta_path", nullable = false)
    private String featureMetaPath;

    @Column(name = "is_active", nullable = false)
    private boolean active = false;

    @Column(name = "floor_id")
    private Long floorId;

    @Column(name = "dataset_mode", nullable = false, length = 20)
    private String datasetMode = "REAL";

    @Column(name = "is_demo", nullable = false)
    private boolean demo = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public MlModelVersion() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getVersionTag() { return versionTag; }
    public void setVersionTag(String versionTag) { this.versionTag = versionTag; }

    public String getAlgorithm() { return algorithm; }
    public void setAlgorithm(String algorithm) { this.algorithm = algorithm; }

    public int getKNeighbors() { return kNeighbors; }
    public void setKNeighbors(int kNeighbors) { this.kNeighbors = kNeighbors; }

    public Double getAccuracy() { return accuracy; }
    public void setAccuracy(Double accuracy) { this.accuracy = accuracy; }

    public Double getMeanErrorMeters() { return meanErrorMeters; }
    public void setMeanErrorMeters(Double meanErrorMeters) { this.meanErrorMeters = meanErrorMeters; }

    public Double getMedianErrorMeters() { return medianErrorMeters; }
    public void setMedianErrorMeters(Double medianErrorMeters) { this.medianErrorMeters = medianErrorMeters; }

    public Double getP90ErrorMeters() { return p90ErrorMeters; }
    public void setP90ErrorMeters(Double p90ErrorMeters) { this.p90ErrorMeters = p90ErrorMeters; }

    public int getTotalTrainingSamples() { return totalTrainingSamples; }
    public void setTotalTrainingSamples(int totalTrainingSamples) { this.totalTrainingSamples = totalTrainingSamples; }

    public String getModelFilePath() { return modelFilePath; }
    public void setModelFilePath(String modelFilePath) { this.modelFilePath = modelFilePath; }

    public String getFeatureMetaPath() { return featureMetaPath; }
    public void setFeatureMetaPath(String featureMetaPath) { this.featureMetaPath = featureMetaPath; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public String getDatasetMode() { return datasetMode; }
    public void setDatasetMode(String datasetMode) { this.datasetMode = datasetMode; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
