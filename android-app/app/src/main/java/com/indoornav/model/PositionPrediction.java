package com.indoornav.model;

import com.google.gson.annotations.SerializedName;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

public class PositionPrediction implements Serializable {
    private Long floorId;
    private Long predictedReferencePointId;
    private String pointCode;
    private double estimatedX;
    private double estimatedY;
    private double referenceX;
    private double referenceY;
    private double confidence;
    private int matchedApsCount;
    private int totalKnownAps;
    @SerializedName(value = "lowConfidence", alternate = {"isLowConfidence"})
    private boolean isLowConfidence;
    private List<Map<String, Object>> nearestNeighbors;

    public PositionPrediction() {}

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
    public void setLowConfidence(boolean lowConfidence) { isLowConfidence = lowConfidence; }
    public List<Map<String, Object>> getNearestNeighbors() { return nearestNeighbors; }
    public void setNearestNeighbors(List<Map<String, Object>> nearestNeighbors) { this.nearestNeighbors = nearestNeighbors; }
}
