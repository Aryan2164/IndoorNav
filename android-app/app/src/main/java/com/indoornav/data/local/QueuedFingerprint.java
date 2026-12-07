package com.indoornav.data.local;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "queued_fingerprints")
public class QueuedFingerprint {
    @PrimaryKey(autoGenerate = true)
    public Long id;
    public Long buildingId;
    public Long floorId;
    public Long referencePointId;
    public String readingsJson;
    public long timestampMillis;
    public boolean isUploaded = false;
}
