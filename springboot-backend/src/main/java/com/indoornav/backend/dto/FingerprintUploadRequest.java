package com.indoornav.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public class FingerprintUploadRequest {
    @NotNull(message = "Building ID is required")
    private Long buildingId;
    @NotNull(message = "Floor ID is required")
    private Long floorId;
    @NotNull(message = "Reference point ID is required")
    private Long referencePointId;
    @NotBlank
    @Size(max = 64)
    private String clientUploadId;
    private String collectorName;
    private String deviceModel;
    private String notes;
    private boolean demo = false;
    @Size(max = 50000)
    @NotEmpty(message = "Readings list cannot be empty")
    private List<@NotNull @Valid WifiScanReadingDto> readings;

    public FingerprintUploadRequest() {}

    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public Long getReferencePointId() { return referencePointId; }
    public void setReferencePointId(Long referencePointId) { this.referencePointId = referencePointId; }

    public String getCollectorName() { return collectorName; }
    public void setCollectorName(String collectorName) { this.collectorName = collectorName; }

    public String getDeviceModel() { return deviceModel; }
    public void setDeviceModel(String deviceModel) { this.deviceModel = deviceModel; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getClientUploadId() { return clientUploadId; }
    public void setClientUploadId(String clientUploadId) { this.clientUploadId = clientUploadId; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    public List<WifiScanReadingDto> getReadings() { return readings; }
    public void setReadings(List<WifiScanReadingDto> readings) { this.readings = readings; }
}
