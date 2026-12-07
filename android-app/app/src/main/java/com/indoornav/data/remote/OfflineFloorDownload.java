package com.indoornav.data.remote;

import android.graphics.BitmapFactory;

import com.indoornav.data.local.OfflineFloorStore;
import com.indoornav.data.local.OfflineModelStore;
import com.indoornav.model.Floor;
import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;

import okhttp3.HttpUrl;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Response;

public final class OfflineFloorDownload {
    private OfflineFloorDownload() {}

    public static void download(File directory, String server, Floor selection, boolean demo,
                                IndoorNavApiService api) throws IOException {
        long building = selection.getBuildingId();
        long floor = selection.getId();
        JsonObject model = new OfflineModelStore(directory, server).load(building, floor, demo);
        if (model == null) throw new IOException("Download the offline model for this floor first.");

        OfflineFloorStore.Data data = new OfflineFloorStore.Data();
        data.demo = demo;
        data.modelVersion = model.get("model_version").getAsString();
        data.building = required(api.getBuildings(demo), "buildings").stream()
                .filter(item -> Long.valueOf(building).equals(item.getId())).findFirst()
                .orElseThrow(() -> new IOException("Building unavailable for this mode."));
        data.floor = required(api.getFloorsByBuilding(building, demo), "floors").stream()
                .filter(item -> Long.valueOf(floor).equals(item.getId())).findFirst()
                .orElseThrow(() -> new IOException("Floor unavailable for this building and mode."));
        data.rooms = required(api.getRoomsByFloor(floor, demo), "rooms");
        data.referencePoints = required(api.getReferencePoints(floor, demo), "reference points");
        data.graph = OfflineFloorStore.readGraph(required(api.downloadFloorGraph(floor), "navigation graph"));
        String image = data.floor.getMapImageUrl();
        if (image != null && !image.trim().isEmpty()) {
            data.mapImageBase64 = downloadImage(api, server, image);
            data.floor.setMapImageUrl(null);
        }
        data.downloadedAt = System.currentTimeMillis();
        new OfflineFloorStore(directory, server).save(building, floor, demo, data);
    }

    private static String downloadImage(IndoorNavApiService api, String server, String image) throws IOException {
        HttpUrl origin = HttpUrl.get(server);
        HttpUrl url = origin.resolve(image);
        if (url == null || !origin.scheme().equals(url.scheme()) || !origin.host().equals(url.host())
                || origin.port() != url.port() || !url.username().isEmpty() || !url.password().isEmpty()) {
            throw new IOException("The floor image must be hosted on the configured backend.");
        }
        try (ResponseBody body = required(api.downloadFloorImage(url.toString()), "floor image");
             InputStream in = body.byteStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) {
                if (out.size() + count > 8 * 1024 * 1024) throw new IOException("Floor image is too large.");
                out.write(buffer, 0, count);
            }
            byte[] bytes = out.toByteArray();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || (long) bounds.outWidth * bounds.outHeight > 8_000_000) {
                throw new IOException("Unsupported floor image or dimensions.");
            }
            android.graphics.Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bitmap == null) throw new IOException("Invalid floor image.");
            bitmap.recycle();
            return Base64.getEncoder().encodeToString(bytes);
        }
    }

    private static <T> T required(Call<T> call, String resource) throws IOException {
        Response<T> response = call.execute();
        if (response.isSuccessful() && response.body() != null) return response.body();
        if (response.errorBody() != null) response.errorBody().close();
        if (response.code() == 401 || response.code() == 403) {
            throw new IOException("Sign in with an authorized account and try again.");
        }
        throw new IOException("Could not download " + resource + " (HTTP " + response.code() + ").");
    }
}
