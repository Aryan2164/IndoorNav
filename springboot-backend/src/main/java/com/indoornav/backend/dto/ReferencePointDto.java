package com.indoornav.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class ReferencePointDto {
    private Long id;
    @NotNull(message = "Floor ID is required")
    private Long floorId;
    @NotBlank(message = "Point code is required")
    private String pointCode;
    @Min(value = 0, message = "X coordinate must be >= 0")
    private double xCoordinate;
    @Min(value = 0, message = "Y coordinate must be >= 0")
    private double yCoordinate;
    private String description;
    private boolean active = true;
    private boolean demo = false;

    public ReferencePointDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public String getPointCode() { return pointCode; }
    public void setPointCode(String pointCode) { this.pointCode = pointCode; }

    @JsonProperty("xCoordinate")
    public double getXCoordinate() { return xCoordinate; }
    @JsonProperty("xCoordinate")
    @JsonAlias("xcoordinate")
    public void setXCoordinate(double xCoordinate) { this.xCoordinate = xCoordinate; }

    @JsonProperty("yCoordinate")
    public double getYCoordinate() { return yCoordinate; }
    @JsonProperty("yCoordinate")
    @JsonAlias("ycoordinate")
    public void setYCoordinate(double yCoordinate) { this.yCoordinate = yCoordinate; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }
}
