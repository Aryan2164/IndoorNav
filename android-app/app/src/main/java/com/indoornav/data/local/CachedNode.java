package com.indoornav.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "cached_nodes")
public class CachedNode {
    @PrimaryKey
    public Long id;
    public Long floorId;
    public String nodeCode;
    public String nodeType;
    public double x;
    public double y;
    public String label;
    public Long associatedRoomId;
}
