package com.indoornav.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_rooms")
public class CachedRoom {
    @PrimaryKey
    public Long id;
    public Long floorId;
    public String roomNumber;
    public String roomName;
    public String roomType;
    public double centerX;
    public double centerY;
    public double widthMeters;
    public double heightMeters;
    public double doorX;
    public double doorY;
}
