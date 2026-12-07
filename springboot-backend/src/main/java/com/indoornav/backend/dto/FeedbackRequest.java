package com.indoornav.backend.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public class FeedbackRequest {
    @NotNull(message = "Floor ID is required")
    private Long floorId;
    private Boolean demo;
    private double predictedX;
    private double predictedY;
    private double actualX;
    private double actualY;
    private String userComment;
    private List<WifiScanReadingDto> scanData;

    public FeedbackRequest() {}

    public Boolean getDemo() { return demo; }
    public void setDemo(Boolean demo) { this.demo = demo; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public double getPredictedX() { return predictedX; }
    public void setPredictedX(double predictedX) { this.predictedX = predictedX; }

    public double getPredictedY() { return predictedY; }
    public void setPredictedY(double predictedY) { this.predictedY = predictedY; }

    public double getActualX() { return actualX; }
    public void setActualX(double actualX) { this.actualX = actualX; }

    public double getActualY() { return actualY; }
    public void setActualY(double actualY) { this.actualY = actualY; }

    public String getUserComment() { return userComment; }
    public void setUserComment(String userComment) { this.userComment = userComment; }

    public List<WifiScanReadingDto> getScanData() { return scanData; }
    public void setScanData(List<WifiScanReadingDto> scanData) { this.scanData = scanData; }
}
