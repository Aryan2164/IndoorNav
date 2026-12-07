package com.indoornav.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "survey_sessions", indices = @Index(value = {"serverUrl", "buildingId", "floorId", "referencePointId"}))
public class SurveySession {
    @NonNull @PrimaryKey public String id = "";
    @NonNull public String serverUrl = "";
    public long buildingId;
    public long floorId;
    public long referencePointId;
    public long createdAt;
    public int targetScans;
    public boolean queued;
    public boolean uploaded;
}
