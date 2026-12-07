package com.indoornav.data.local;

import android.content.Context;
import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ClearSurveyBatchTest {
    @Test public void clearsOnlyLocalDraftAndPersistsAcrossReopen() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String name = "clear-survey-test-" + UUID.randomUUID();
        IndoorNavDatabase db = Room.databaseBuilder(context, IndoorNavDatabase.class, name).build();
        try {
            IndoorNavDao dao = db.indoorNavDao();
            seed(dao, "draft", "server", 3, 4, 1, false, false);
            seed(dao, "second-draft", "server", 3, 4, 1, false, false);
            seed(dao, "other-point", "server", 3, 4, 2, false, false);
            seed(dao, "other-floor", "server", 3, 5, 1, false, false);
            seed(dao, "other-building", "server", 5, 4, 1, false, false);
            seed(dao, "other-server", "other", 3, 4, 1, false, false);
            seed(dao, "queued", "server", 3, 4, 3, true, false);
            seed(dao, "uploaded", "server", 3, 4, 1, true, true);
            assertTrue(dao.clearUnsentSurvey("server", 3, 4, 1));
            assertFalse(dao.clearUnsentSurvey("server", 3, 4, 3));
            db.close();
            db = Room.databaseBuilder(context, IndoorNavDatabase.class, name).build();
            dao = db.indoorNavDao();
            assertNull(dao.findPendingSurvey("server", 3, 4, 1));
            assertTrue(dao.getSurveyScans("draft").isEmpty());
            assertTrue(dao.getSurveyScans("second-draft").isEmpty());
            for (String id : new String[]{"other-point", "other-floor", "other-building",
                "other-server", "queued", "uploaded"}) {
            assertEquals(id, 1, dao.getSurveyScans(id).size());
            }
            assertEquals("queued", dao.getQueuedSurveys("server").get(0).id);
        } finally {
            db.close();
            context.deleteDatabase(name);
        }
    }

    private void seed(IndoorNavDao dao, String id, String server, long building, long floor, long point,
                      boolean queued, boolean uploaded) {
        SurveySession session = new SurveySession();
        session.id = id;
        session.serverUrl = server;
        session.buildingId = building;
        session.floorId = floor;
        session.referencePointId = point;
        session.targetScans = 8;
        session.queued = queued;
        session.uploaded = uploaded;
        dao.insertSurvey(session);
        SurveyScan scan = new SurveyScan();
        scan.id = id;
        scan.sessionId = id;
        dao.insertSurveyScan(scan);
    }
}
