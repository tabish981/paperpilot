package com.paperpilot.network;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class PaperPilotApi {
    private static final String PREFS_NAME = "paperpilot_prefs";
    private static final String KEY_SERVER_URL = "server_url";
    private static final String DEFAULT_SERVER_URL = "http://127.0.0.1:5000";
    private static final MediaType JSON_MEDIA = MediaType.get("application/json; charset=utf-8");

    private static PaperPilotApi instance;
    private final OkHttpClient client;
    private final Handler mainHandler;
    private final SharedPreferences prefs;

    public interface ApiCallback {
        void onSuccess(JSONObject response);
        void onError(String message);
    }

    private PaperPilotApi(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    public static synchronized PaperPilotApi getInstance(Context context) {
        if (instance == null) {
            instance = new PaperPilotApi(context);
        }
        return instance;
    }

    public String getServerUrl() {
        return prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL);
    }

    public void setServerUrl(String url) {
        String normalized = url == null ? DEFAULT_SERVER_URL : url.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (normalized.isEmpty()) {
            normalized = DEFAULT_SERVER_URL;
        }
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply();
    }

    private String apiUrl(String path) {
        return getServerUrl() + "/api" + (path.startsWith("/") ? path : "/" + path);
    }

    public void get(String path, ApiCallback callback) {
        Request request = new Request.Builder()
                .url(apiUrl(path))
                .get()
                .build();
        execute(request, callback);
    }

    public void post(String path, JSONObject body, ApiCallback callback) {
        RequestBody reqBody = RequestBody.create(body != null ? body.toString() : "{}", JSON_MEDIA);
        Request request = new Request.Builder()
                .url(apiUrl(path))
                .post(reqBody)
                .build();
        execute(request, callback);
    }

    public void put(String path, JSONObject body, ApiCallback callback) {
        RequestBody reqBody = RequestBody.create(body != null ? body.toString() : "{}", JSON_MEDIA);
        Request request = new Request.Builder()
                .url(apiUrl(path))
                .put(reqBody)
                .build();
        execute(request, callback);
    }

    public void delete(String path, ApiCallback callback) {
        Request request = new Request.Builder()
                .url(apiUrl(path))
                .delete()
                .build();
        execute(request, callback);
    }

    public void uploadDocument(String filename, String mimeType, byte[] bytes, ApiCallback callback) {
        MediaType mediaType = MediaType.parse(mimeType != null ? mimeType : "application/pdf");
        RequestBody fileBody = RequestBody.create(bytes, mediaType);
        RequestBody multipart = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", filename, fileBody)
                .build();

        Request request = new Request.Builder()
                .url(apiUrl("/documents/upload"))
                .post(multipart)
                .build();
        execute(request, callback);
    }

    private void execute(Request request, ApiCallback callback) {
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Network error";
                mainHandler.post(() -> callback.onError(msg));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                String raw = response.body() != null ? response.body().string() : "{}";
                if (!response.isSuccessful()) {
                    mainHandler.post(() -> callback.onError("HTTP " + response.code() + ": " + raw));
                    return;
                }
                try {
                    JSONObject json = raw.trim().isEmpty() ? new JSONObject() : new JSONObject(raw);
                    mainHandler.post(() -> callback.onSuccess(json));
                } catch (Exception e) {
                    mainHandler.post(() -> callback.onError("Invalid JSON response"));
                }
            }
        });
    }
}

