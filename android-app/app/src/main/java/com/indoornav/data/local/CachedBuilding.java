package com.indoornav.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_buildings")
public class CachedBuilding {
    @PrimaryKey
    public Long id;
    public String name;
    public String description;
    public String address;
    public int totalFloors;
}
