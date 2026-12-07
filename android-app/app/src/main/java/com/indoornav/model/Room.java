package com.indoornav.model;

import java.io.Serializable;

public class Room implements Serializable {
    private Long id;
    private Long floorId;
    private String roomNumber;
    private String roomName;
    private String roomType;
    private double centerX;
    private double centerY;
    private double widthMeters;
    private double heightMeters;
    private double doorX;
    private double doorY;
    private String description;

    public Room() {}

    public Room(Long id, Long floorId, String roomNumber, String roomName, String roomType,
                double centerX, double centerY, double widthMeters, double heightMeters,
                double doorX, double doorY, String description) {
        this.id = id;
        this.floorId = floorId;
        this.roomNumber = roomNumber;
        this.roomName = roomName;
        this.roomType = roomType;
        this.centerX = centerX;
        this.centerY = centerY;
        this.widthMeters = widthMeters;
        this.heightMeters = heightMeters;
        this.doorX = doorX;
        this.doorY = doorY;
        this.description = description;
    }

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
}
