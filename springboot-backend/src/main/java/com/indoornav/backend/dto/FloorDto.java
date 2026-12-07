package com.indoornav.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class FloorDto {
    private Long id;
    @NotNull(message = "Building ID is required")
    private Long buildingId;
    private int floorNumber;
    @NotBlank(message = "Floor name is required")
    private String floorName;
    @Positive(message = "Width must be > 0")
    private double widthMeters = 60.0;
    @Positive(message = "Height must be > 0")
    private double heightMeters = 40.0;
    private String mapImageUrl;
    private double gridScalePixelsPerMeter = 20.0;
    private boolean demo = false;

    public FloorDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }

    public int getFloorNumber() { return floorNumber; }
    public void setFloorNumber(int floorNumber) { this.floorNumber = floorNumber; }

    public String getFloorName() { return floorName; }
    public void setFloorName(String floorName) { this.floorName = floorName; }

    public double getWidthMeters() { return widthMeters; }
    public void setWidthMeters(double widthMeters) { this.widthMeters = widthMeters; }

    public double getHeightMeters() { return heightMeters; }
    public void setHeightMeters(double heightMeters) { this.heightMeters = heightMeters; }

    public String getMapImageUrl() { return mapImageUrl; }
    public void setMapImageUrl(String mapImageUrl) { this.mapImageUrl = mapImageUrl; }

    public double getGridScalePixelsPerMeter() { return gridScalePixelsPerMeter; }
    public void setGridScalePixelsPerMeter(double gridScalePixelsPerMeter) { this.gridScalePixelsPerMeter = gridScalePixelsPerMeter; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }
}
