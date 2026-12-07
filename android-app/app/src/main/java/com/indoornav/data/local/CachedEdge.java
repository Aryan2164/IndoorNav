package com.indoornav.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_edges")
public class CachedEdge {
    @PrimaryKey
    public Long id;
    public Long sourceNodeId;
    public Long targetNodeId;
    public double distanceMeters;
    public boolean bidirectional;
    public boolean accessible;
}
