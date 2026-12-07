package com.indoornav.data.remote;

import com.indoornav.IndoorNavApp;
import okhttp3.Credentials;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.concurrent.TimeUnit;

public class ApiClient {

    private static Retrofit retrofit = null;
    private static String currentBaseUrl = "";

    public static IndoorNavApiService getApiService() {
        return getApiService(IndoorNavApp.getInstance().getServerBaseUrl());
    }

    public static synchronized IndoorNavApiService getApiService(String baseUrl) {

        if (retrofit == null || !baseUrl.equals(currentBaseUrl)) {
            currentBaseUrl = baseUrl;

            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);
            logging.redactHeader("Authorization");

            OkHttpClient client = new OkHttpClient.Builder()
                    .followRedirects(false)
                    .connectTimeout(6, TimeUnit.SECONDS)
                    .readTimeout(65, TimeUnit.SECONDS)
                    .writeTimeout(10, TimeUnit.SECONDS)
                    .addInterceptor(chain -> {
                        if (!chain.request().url().encodedPath().endsWith("/api/ml/train")) {
                            chain = chain.withReadTimeout(10, TimeUnit.SECONDS);
                        }
                        Request original = chain.request();
                        if (!ServerAddress.isAllowed(original.url())) {
                            throw new java.io.IOException("HTTP is restricted to local IP addresses. Use HTTPS for other hosts.");
                        }
                        String user = IndoorNavApp.getInstance().getAuthUsername();
                        String pass = IndoorNavApp.getInstance().getAuthPassword();
                        if (original.header("Authorization") == null && baseUrl.equals(IndoorNavApp.getInstance().getServerBaseUrl()) && user != null && !user.isEmpty() && pass != null && !pass.isEmpty()) {
                            Request authed = original.newBuilder()
                                    .header("Authorization", Credentials.basic(user, pass))
                                    .build();
                            return chain.proceed(authed);
                        }
                        return chain.proceed(original);
                    })
                    .addInterceptor(logging)
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(baseUrl)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }

        return retrofit.create(IndoorNavApiService.class);
    }
}
