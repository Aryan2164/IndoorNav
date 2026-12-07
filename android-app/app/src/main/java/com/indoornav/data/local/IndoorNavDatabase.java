package com.indoornav.data.local;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.annotation.NonNull;

@Database(
    entities = {
        CachedBuilding.class,
        CachedFloor.class,
        CachedRoom.class,
        CachedNode.class,
        CachedEdge.class,
        QueuedFingerprint.class,
        SurveySession.class,
        SurveyScan.class
    },
    version = 2,
    exportSchema = false
)
public abstract class IndoorNavDatabase extends RoomDatabase {

    private static volatile IndoorNavDatabase INSTANCE;

    public abstract IndoorNavDao indoorNavDao();

    private static final Migration SURVEYS = new Migration(1, 2) {
        @Override public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE survey_sessions (id TEXT NOT NULL PRIMARY KEY, serverUrl TEXT NOT NULL, "
                    + "buildingId INTEGER NOT NULL, floorId INTEGER NOT NULL, referencePointId INTEGER NOT NULL, "
                    + "createdAt INTEGER NOT NULL, targetScans INTEGER NOT NULL, queued INTEGER NOT NULL, uploaded INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX index_survey_sessions_serverUrl_buildingId_floorId_referencePointId "
                    + "ON survey_sessions(serverUrl, buildingId, floorId, referencePointId)");
            db.execSQL("CREATE TABLE survey_scans (id TEXT NOT NULL PRIMARY KEY, sessionId TEXT NOT NULL, "
                    + "readingsJson TEXT NOT NULL, timestampMillis INTEGER NOT NULL, "
                    + "FOREIGN KEY(sessionId) REFERENCES survey_sessions(id) ON UPDATE NO ACTION ON DELETE NO ACTION)");
            db.execSQL("CREATE INDEX index_survey_scans_sessionId ON survey_scans(sessionId)");
        }
    };

    public static IndoorNavDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (IndoorNavDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            IndoorNavDatabase.class,
                            "indoornav_local.db"
                    ).addMigrations(SURVEYS).build();
                }
            }
        }
        return INSTANCE;
    }
}
