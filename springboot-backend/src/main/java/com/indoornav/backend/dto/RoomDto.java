package com.indoornav.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class RoomDto {
    private Long id;
    @NotNull(message = "Floor ID is required")
    private Long floorId;
    @NotBlank(message = "Room number is required")
    private String roomNumber;
    @NotBlank(message = "Room name is required")
    private String roomName;
    private String roomType;
    @Min(value = 0, message = "centerX must be >= 0")
    private double centerX;
    @Min(value = 0, message = "centerY must be >= 0")
    private double centerY;
    @Positive(message = "widthMeters must be > 0")
    private double widthMeters = 8.0;
    @Positive(message = "heightMeters must be > 0")
    private double heightMeters = 6.0;
    @Min(value = 0, message = "doorX must be >= 0")
    private double doorX;
    @Min(value = 0, message = "doorY must be >= 0")
    private double doorY;
    private String description;
    private boolean demo = false;

    public RoomDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }

    public String getRoomNumber() { return roomNumber; }
    public void setRoomNumber(String roomNumber) { this.roomNumber = roomNumber; }

    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }

    public String getRoomType() { return roomType; }
    public void setRoomType(String roomType) { this.roomType = roomType; }

    public double getCenterX() { return centerX; }
    public void setCenterX(double centerX) { this.centerX = centerX; }

    public double getCenterY() { return centerY; }
    public void setCenterY(double centerY) { this.centerY = centerY; }

    public double getWidthMeters() { return widthMeters; }
    public void setWidthMeters(double widthMeters) { this.widthMeters = widthMeters; }

    public double getHeightMeters() { return heightMeters; }
    public void setHeightMeters(double heightMeters) { this.heightMeters = heightMeters; }

    public double getDoorX() { return doorX; }
    public void setDoorX(double doorX) { this.doorX = doorX; }

    public double getDoorY() { return doorY; }
    public void setDoorY(double doorY) { this.doorY = doorY; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }
}
