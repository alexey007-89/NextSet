package app.nextset.gym;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.JsonReader;
import android.util.JsonToken;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;

final class UpdateCheck {
    private static final int MAX_BYTES = 8192;
    private static final int TIMEOUT = 5000;

    interface Result {
        void available(String name, String releaseUrl);
    }

    static void launch(Context context, Result result) {
        String packageName = context.getPackageName();
        if (!UpdatePolicy.PACKAGE.equals(packageName)) return;
        SharedPreferences updates = context.getSharedPreferences("appUpdates", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (!UpdatePolicy.due(now, updates.getLong("lastAttempt", 0))) return;
        long installed;
        try {
            PackageInfo app = context.getPackageManager().getPackageInfo(packageName, 0);
            installed = Build.VERSION.SDK_INT >= 28 ? app.getLongVersionCode() : app.versionCode;
        } catch (PackageManager.NameNotFoundException ignored) {
            return;
        }
        // Throttle attempts rather than successes, including offline launches.
        updates.edit().putLong("lastAttempt", now).apply();
        new Thread(() -> {
            try {
                Map<String, Object> manifest = fetch();
                Object name = manifest.get("versionName");
                Object url = manifest.get("releaseUrl");
                if (!UpdatePolicy.isNewer(packageName, installed, manifest.get("packageName"),
                        manifest.get("channel"), manifest.get("versionCode"), name, url)) return;
                new Handler(Looper.getMainLooper()).post(() -> result.available((String) name, (String) url));
            } catch (IOException | IllegalStateException | SecurityException ignored) {
                // Offline, unavailable or invalid metadata never interferes with a workout.
            }
        }, "NextSet-UpdateCheck").start();
    }

    private static Map<String, Object> fetch() throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(UpdatePolicy.MANIFEST).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(TIMEOUT);
        connection.setReadTimeout(TIMEOUT);
        connection.setRequestProperty("Accept", "application/json");
        try {
            if (connection.getResponseCode() != 200) throw new IOException("Update manifest unavailable");
            if (connection.getContentLength() > MAX_BYTES) throw new IOException("Update manifest too large");
            long deadline = SystemClock.elapsedRealtime() + TIMEOUT;
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024];
                for (int count; (count = input.read(buffer)) != -1;) {
                    if (output.size() + count > MAX_BYTES || SystemClock.elapsedRealtime() > deadline) {
                        throw new IOException("Update manifest exceeded limits");
                    }
                    output.write(buffer, 0, count);
                }
                return readManifest(new String(output.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static Map<String, Object> readManifest(String body) throws IOException {
        Map<String, Object> values = new HashMap<>();
        try (JsonReader reader = new JsonReader(new StringReader(body))) {
            reader.setLenient(false);
            reader.beginObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                if (values.containsKey(key)) throw new IOException("Duplicate manifest field");
                switch (key) {
                    case "packageName": case "channel": case "versionName": case "releaseUrl":
                        if (reader.peek() != JsonToken.STRING) throw new IOException("Expected manifest text");
                        values.put(key, reader.nextString());
                        break;
                    case "versionCode":
                        if (reader.peek() != JsonToken.NUMBER) throw new IOException("Expected numeric version code");
                        String code = reader.nextString();
                        if (!code.matches("[1-9][0-9]{0,9}")) throw new IOException("Invalid version code");
                        values.put(key, Long.parseLong(code));
                        break;
                    default:
                        throw new IOException("Unexpected manifest field");
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT || values.size() != 5) {
                throw new IOException("Invalid manifest document");
            }
        }
        return values;
    }

    private UpdateCheck() {}
}
