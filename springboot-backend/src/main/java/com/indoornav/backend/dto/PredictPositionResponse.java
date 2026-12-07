package com.indoornav.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

import java.util.List;
import java.util.Map;

public class PredictPositionResponse {
    @JsonAlias("floor_id")
    private Long floorId;
    @JsonAlias("predicted_reference_point_id")
    private Long predictedReferencePointId;
    @JsonAlias("point_code")
    private String pointCode;
    @JsonAlias("estimated_x")
    private double estimatedX;
    @JsonAlias("estimated_y")
    private double estimatedY;
    @JsonAlias("reference_x")
    private double referenceX;
    @JsonAlias("reference_y")
    private double referenceY;
    private double confidence;
    @JsonAlias("matched_aps_count")
    private int matchedApsCount;
    @JsonAlias("total_known_aps")
    private int totalKnownAps;
    private boolean isLowConfidence;
    @JsonAlias("model_version")
    private String modelVersion;
    @JsonAlias("nearest_neighbors")
    private List<Map<String, Object>> nearestNeighbors;

    public PredictPositionResponse() {}

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public Long getPredictedReferencePointId() { return predictedReferencePointId; }
    public void setPredictedReferencePointId(Long predictedReferencePointId) { this.predictedReferencePointId = predictedReferencePointId; }

    public String getPointCode() { return pointCode; }
    public void setPointCode(String pointCode) { this.pointCode = pointCode; }

    public double getEstimatedX() { return estimatedX; }
    public void setEstimatedX(double estimatedX) { this.estimatedX = estimatedX; }

    public double getEstimatedY() { return estimatedY; }
    public void setEstimatedY(double estimatedY) { this.estimatedY = estimatedY; }

    public double getReferenceX() { return referenceX; }
    public void setReferenceX(double referenceX) { this.referenceX = referenceX; }

    public double getReferenceY() { return referenceY; }
    public void setReferenceY(double referenceY) { this.referenceY = referenceY; }

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }

    public int getMatchedApsCount() { return matchedApsCount; }
    public void setMatchedApsCount(int matchedApsCount) { this.matchedApsCount = matchedApsCount; }

    public int getTotalKnownAps() { return totalKnownAps; }
    public void setTotalKnownAps(int totalKnownAps) { this.totalKnownAps = totalKnownAps; }

    public boolean isLowConfidence() { return isLowConfidence; }
    @JsonAlias("is_low_confidence")
    public void setLowConfidence(boolean lowConfidence) { isLowConfidence = lowConfidence; }

    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public List<Map<String, Object>> getNearestNeighbors() { return nearestNeighbors; }
    public void setNearestNeighbors(List<Map<String, Object>> nearestNeighbors) { this.nearestNeighbors = nearestNeighbors; }
}
