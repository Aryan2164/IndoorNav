package com.indoornav.model;

import java.io.Serializable;

public class ReferencePoint implements Serializable {
    private Long id;
    private Long floorId;
    private String pointCode;
    private double xCoordinate;
    private double yCoordinate;
    private String description;
    private boolean active;

    public ReferencePoint() {}

    public ReferencePoint(Long id, Long floorId, String pointCode, double xCoordinate, double yCoordinate, String description) {
        this.id = id;
        this.floorId = floorId;
        this.pointCode = pointCode;
        this.xCoordinate = xCoordinate;
        this.yCoordinate = yCoordinate;
        this.description = description;
        this.active = true;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public String getPointCode() { return pointCode; }
    public void setPointCode(String pointCode) { this.pointCode = pointCode; }
    public double getXCoordinate() { return xCoordinate; }
    public void setXCoordinate(double xCoordinate) { this.xCoordinate = xCoordinate; }
    public double getYCoordinate() { return yCoordinate; }
    public void setYCoordinate(double yCoordinate) { this.yCoordinate = yCoordinate; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return description == null || description.trim().isEmpty()
                ? pointCode : pointCode + " (" + description + ")";
    }
}
