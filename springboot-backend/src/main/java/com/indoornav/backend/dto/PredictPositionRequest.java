package com.indoornav.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public class PredictPositionRequest {
    @NotNull
    @Positive
    private Long floorId;
    private Boolean demo;
    @NotEmpty(message = "Wi-Fi readings cannot be empty")
    private List<@NotNull @Valid WifiScanReadingDto> readings;

    public PredictPositionRequest() {}

    public Boolean getDemo() { return demo; }
    public void setDemo(Boolean demo) { this.demo = demo; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public List<WifiScanReadingDto> getReadings() { return readings; }
    public void setReadings(List<WifiScanReadingDto> readings) { this.readings = readings; }
}
