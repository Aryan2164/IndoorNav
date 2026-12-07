package com.indoornav.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "survey_scans", indices = @Index("sessionId"),
        foreignKeys = @ForeignKey(entity = SurveySession.class, parentColumns = "id", childColumns = "sessionId"))
public class SurveyScan {
    @NonNull @PrimaryKey public String id = "";
    @NonNull public String sessionId = "";
    @NonNull public String readingsJson = "";
    public long timestampMillis;
}
