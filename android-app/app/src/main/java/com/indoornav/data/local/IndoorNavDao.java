package com.indoornav.data.local;

import androidx.room.*;
import java.util.List;

@Dao
public interface IndoorNavDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertBuildings(List<CachedBuilding> buildings);

    @Query("SELECT * FROM cached_buildings")
    List<CachedBuilding> getAllBuildings();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertRooms(List<CachedRoom> rooms);

    @Query("SELECT * FROM cached_rooms WHERE floorId = :floorId")
    List<CachedRoom> getRoomsByFloor(Long floorId);

    @Query("SELECT * FROM cached_rooms WHERE roomName LIKE '%' || :query || '%' OR roomNumber LIKE '%' || :query || '%'")
    List<CachedRoom> searchRooms(String query);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertNodes(List<CachedNode> nodes);

    @Query("SELECT * FROM cached_nodes WHERE floorId = :floorId")
    List<CachedNode> getNodesByFloor(Long floorId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertEdges(List<CachedEdge> edges);

    @Query("SELECT * FROM cached_edges")
    List<CachedEdge> getAllEdges();

    @Insert
    void queueFingerprint(QueuedFingerprint fp);

    @Query("SELECT * FROM queued_fingerprints WHERE isUploaded = 0")
    List<QueuedFingerprint> getPendingFingerprints();

    @Query("UPDATE queued_fingerprints SET isUploaded = 1 WHERE id = :id")
    void markUploaded(Long id);

    @Query("SELECT * FROM survey_sessions WHERE serverUrl = :serverUrl AND buildingId = :buildingId "
            + "AND floorId = :floorId AND referencePointId = :pointId AND uploaded = 0 ORDER BY createdAt LIMIT 1")
    SurveySession findPendingSurvey(String serverUrl, long buildingId, long floorId, long pointId);

    @Query("SELECT * FROM survey_sessions WHERE serverUrl = :serverUrl AND queued = 1 AND uploaded = 0 ORDER BY createdAt")
    List<SurveySession> getQueuedSurveys(String serverUrl);

    @Insert
    void insertSurvey(SurveySession session);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertSurveyScan(SurveyScan scan);

    @Query("SELECT * FROM survey_scans WHERE sessionId = :sessionId ORDER BY timestampMillis, id")
    List<SurveyScan> getSurveyScans(String sessionId);

    @Query("UPDATE survey_sessions SET queued = 1 WHERE id = :sessionId AND uploaded = 0")
    void enqueueSurvey(String sessionId);

    @Query("UPDATE survey_sessions SET uploaded = 1 WHERE id = :sessionId")
    void confirmSurvey(String sessionId);

    String UNSENT_SCOPE = "serverUrl = :server AND buildingId = :building AND floorId = :floor "
            + "AND referencePointId = :point AND uploaded = 0";

    @Query("SELECT EXISTS(SELECT 1 FROM survey_sessions WHERE " + UNSENT_SCOPE + " AND queued = 1)")
    boolean hasQueuedSurvey(String server, long building, long floor, long point);

    @Query("DELETE FROM survey_scans WHERE sessionId IN (SELECT id FROM survey_sessions WHERE "
            + UNSENT_SCOPE + " AND queued = 0)")
    void deleteDraftScans(String server, long building, long floor, long point);

    @Query("DELETE FROM survey_sessions WHERE " + UNSENT_SCOPE + " AND queued = 0")
    void deleteDraftSessions(String server, long building, long floor, long point);

    /** The collector stores Real Mode sessions only. Returns false while an upload is pending. */
    @Transaction
    default boolean clearUnsentSurvey(String server, long building, long floor, long point) {
        if (hasQueuedSurvey(server, building, floor, point)) return false;
        deleteDraftScans(server, building, floor, point);
        deleteDraftSessions(server, building, floor, point);
        return true;
    }
}