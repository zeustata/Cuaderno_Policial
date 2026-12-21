package com.zeustata.cuadernopolicial.data;

import android.os.Handler;
import android.os.Looper;

import com.zeustata.cuadernopolicial.BuildConfig;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Comprobador ligero de actualizaciones vía HTTPS contra GitHub (zeustata/Cuaderno_Policial).
 * Solo lectura de version.json; nunca envía datos del dispositivo ni apuntes.
 */
public class UpdateChecker {
    private static final String VERSION_JSON_URL =
            "https://raw.githubusercontent.com/zeustata/Cuaderno_Policial/main/version.json";

    public static class UpdateInfo {
        public final int versionCode;
        public final String versionName;
        public final String apkUrl;
        public final String notes;

        public UpdateInfo(int versionCode, String versionName, String apkUrl, String notes) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.apkUrl = apkUrl;
            this.notes = notes;
        }
    }

    public interface Callback {
        void onUpdateAvailable(UpdateInfo info);
        void onUpToDate();
        void onError();
    }

    public static void check(Callback callback) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(VERSION_JSON_URL + "?t=" + System.currentTimeMillis());
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setUseCaches(false);
                if (conn.getResponseCode() != 200) {
                    mainHandler.post(callback::onError);
                    return;
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                }
                JSONObject obj = new JSONObject(sb.toString());
                int remoteCode = obj.optInt("versionCode", 0);
                String remoteName = obj.optString("versionName", "");
                String apkUrl = obj.optString("apkUrl", "");
                String notes = obj.optString("notes", "");

                if (remoteCode > BuildConfig.VERSION_CODE && isTrustedUpdateUrl(apkUrl)) {
                    UpdateInfo info = new UpdateInfo(remoteCode, remoteName, apkUrl, notes);
                    mainHandler.post(() -> callback.onUpdateAvailable(info));
                } else {
                    mainHandler.post(callback::onUpToDate);
                }
            } catch (Exception e) {
                mainHandler.post(callback::onError);
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    public static boolean isTrustedUpdateUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isEmpty()) return false;
        try {
            URL u = new URL(rawUrl);
            if (!"https".equalsIgnoreCase(u.getProtocol())) return false;
            String host = u.getHost() != null ? u.getHost().toLowerCase() : "";
            String path = u.getPath() != null ? u.getPath() : "";
            if ("github.com".equals(host) && path.startsWith("/zeustata/Cuaderno_Policial/")) return true;
            if ("raw.githubusercontent.com".equals(host) && path.startsWith("/zeustata/Cuaderno_Policial/")) return true;
            return "objects.githubusercontent.com".equals(host) || "release-assets.githubusercontent.com".equals(host);
        } catch (Exception e) {
            return false;
        }
    }
}
