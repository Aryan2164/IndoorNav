package com.indoornav.model;

import java.io.Serializable;

public class Floor implements Serializable {
    private Long id;
    private Long buildingId;
    private int floorNumber;
    private String floorName;
    private double widthMeters;
    private double heightMeters;
    private String mapImageUrl;
    private double gridScalePixelsPerMeter;

    public Floor() {}

    public Floor(Long id, Long buildingId, int floorNumber, String floorName, double widthMeters, double heightMeters) {
        this.id = id;
        this.buildingId = buildingId;
        this.floorNumber = floorNumber;
        this.floorName = floorName;
        this.widthMeters = widthMeters;
        this.heightMeters = heightMeters;
    }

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

    @Override
    public String toString() {
        return floorName;
    }
}
