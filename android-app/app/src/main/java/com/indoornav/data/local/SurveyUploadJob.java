package com.indoornav.data.local;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.app.job.JobWorkItem;
import android.content.Intent;
import android.content.ComponentName;
import android.content.Context;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.indoornav.IndoorNavApp;
import com.indoornav.data.remote.ApiClient;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SurveyUploadJob extends JobService {
    private static final int JOB_ID = 301;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile JobParameters activeJob;
    private volatile Call<ResponseBody> inFlight;

    public static void schedule(Context context) {
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        scheduler.enqueue(new JobInfo.Builder(JOB_ID, new ComponentName(context, SurveyUploadJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setBackoffCriteria(30_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                .build(), new JobWorkItem(new Intent()));
    }

    @Override public boolean onStartJob(JobParameters params) {
        activeJob = params;
        worker.execute(() -> {
            try {
                while (activeJob == params) {
                    JobWorkItem work = params.dequeueWork();
                    if (work == null) break;
                    boolean retry = uploadPending(params);
                    if (activeJob != params) return;
                    if (retry) {
                        jobFinished(params, true);
                        return;
                    }
                    params.completeWork(work);
                }
            } catch (IllegalStateException stoppedJob) {
                if (activeJob == params) jobFinished(params, true);
            }
        });
        return true;
    }

    private boolean uploadPending(JobParameters params) {
        IndoorNavApp app = IndoorNavApp.getInstance();
        IndoorNavDao dao = IndoorNavDatabase.getInstance(this).indoorNavDao();
        String server = app.getServerBaseUrl();
        if (!app.canUploadSurveys()) return false;
        boolean retry = false;
        for (SurveySession session : dao.getQueuedSurveys(server)) {
            if (activeJob != params || !app.canUploadSurveys() || !server.equals(app.getServerBaseUrl())) break;
            JsonArray readings = new JsonArray();
            for (SurveyScan scan : dao.getSurveyScans(session.id)) {
                readings.addAll(JsonParser.parseString(scan.readingsJson).getAsJsonArray());
            }
            if (readings.isEmpty()) continue;
            var api = ApiClient.getApiService(server);
            Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("buildingId", session.buildingId);
            payload.put("floorId", session.floorId);
            payload.put("referencePointId", session.referencePointId);
            payload.put("clientUploadId", session.id);
            payload.put("deviceModel", android.os.Build.MODEL);
            payload.put("demo", false);
            payload.put("readings", readings);
            inFlight = api.uploadFingerprints(payload);
            if (activeJob != params) inFlight.cancel();
            try {
                Response<ResponseBody> response = inFlight.execute();
                if (response.isSuccessful()) {
                    try (ResponseBody body = response.body()) {
                        if (body != null && confirmsUpload(session.id, body.string())) {
                            dao.confirmSurvey(session.id);
                        } else {
                            retry = true;
                        }
                    } catch (RuntimeException invalidConfirmation) {
                        retry = true;
                    }
                } else {
                    if (response.errorBody() != null) response.errorBody().close();
                    retry |= response.code() == 429 || response.code() >= 500;
                }
            } catch (IOException error) {
                retry = true;
            } finally {
                inFlight = null;
            }
        }
        return retry;
    }

    static boolean confirmsUpload(String expected, String body) {
        try {
            var id = JsonParser.parseString(body).getAsJsonObject().get("clientUploadId");
            return id != null && id.isJsonPrimitive() && id.getAsJsonPrimitive().isString()
                    && expected.equals(id.getAsString());
        } catch (RuntimeException invalidJson) {
            return false;
        }
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (activeJob != params) return true;
        activeJob = null;
        if (inFlight != null) inFlight.cancel();
        return true;
    }

    @Override public void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}
