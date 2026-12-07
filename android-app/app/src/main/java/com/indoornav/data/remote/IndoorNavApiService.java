package com.indoornav.data.remote;

import com.indoornav.model.*;
import com.google.gson.JsonObject;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.*;

import java.util.List;
import java.util.Map;

public interface IndoorNavApiService {

    @GET("api/auth/me")
    Call<Map<String, Object>> authenticate(@Header("Authorization") String authorization);

    @GET("api/buildings")
    Call<List<Building>> getBuildings(@Query("isDemo") boolean demo);

    @GET("api/buildings/{id}")
    Call<Building> getBuildingById(@Path("id") Long id);

    @GET("api/buildings/{id}/floors")
    Call<List<Floor>> getFloorsByBuilding(@Path("id") Long buildingId, @Query("isDemo") boolean demo);

    @GET("api/rooms/floor/{id}")
    Call<List<Room>> getRoomsByFloor(@Path("id") Long floorId, @Query("isDemo") boolean demo);

    @GET("api/rooms/search")
    Call<List<Room>> searchRooms(@Query("query") String query);

    @GET("api/fingerprints/reference-points/{floorId}")
    Call<List<ReferencePoint>> getReferencePoints(@Path("floorId") Long floorId, @Query("isDemo") boolean demo);

    @GET("api/navigation/graph/{floorId}")
    Call<Map<String, Object>> getNavigationGraph(@Path("floorId") Long floorId);

    @GET("api/navigation/graph/{floorId}")
    Call<JsonObject> downloadFloorGraph(@Path("floorId") Long floorId);

    @Streaming
    @GET
    Call<ResponseBody> downloadFloorImage(@Url String sameOriginUrl);

    @POST("api/navigation/route")
    Call<Map<String, Object>> calculateRoute(@Body Map<String, Object> request);

    @POST("api/position/predict")
    Call<PositionPrediction> predictPosition(@Body Map<String, Object> request);

    @POST("api/position/feedback")
    Call<ResponseBody> submitFeedback(@Body Map<String, Object> request);

    @POST("api/fingerprints")
    Call<ResponseBody> uploadFingerprints(@Body Map<String, Object> request);

    @Streaming
    @GET("api/ml/export")
    Call<ResponseBody> downloadOfflineModel(@Query("buildingId") long buildingId,
                                            @Query("floorId") long floorId,
                                            @Query("demo") boolean demo);

    @GET("api/ml/status")
    Call<Map<String, Object>> getMlStatus(@Query("floorId") Long floorId);

    @GET("api/ml/metrics")
    Call<Map<String, Object>> getMlMetrics(@Query("floorId") Long floorId);

    @POST("api/ml/train")
    Call<Map<String, Object>> trainMlModel(@Body Map<String, Object> request);
}
