package com.indoornav.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_floors")
public class CachedFloor {
    @PrimaryKey
    public Long id;
    public Long buildingId;
    public int floorNumber;
    public String floorName;
    public double widthMeters;
    public double heightMeters;
}
