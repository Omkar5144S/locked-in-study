package app.omkar.lockedin;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Writes a tiny "connected / studying on YouTube" heartbeat to Firestore so
 * roommates can see live motivation even while LOCKED-IN is in the background.
 * Only app names are shared — never screen content, URLs, or keystrokes.
 */
public final class PresenceReporter {
    private static final String PROJECT_ID = "my-study-project-c37cd";
    private static final String COLLECTION = "native_presence";
    private static final String PREFS = "lockedin_presence_prefs";
    private static final String KEY_LAST_REPORT = "last_report_ms";
    private static final long MIN_INTERVAL_MS = 12_000L;
    static final long HEARTBEAT_INTERVAL_MS = 5 * 60_000L;

    private static volatile String lastWrittenRoom = "";
    private static volatile String lastWrittenPkg = "";
    private static volatile String lastWrittenStatus = "";
    private static volatile long lastWrittenAtMs = 0L;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "lockedin-presence");
        t.setDaemon(true);
        return t;
    });

    private PresenceReporter() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean shouldReportPresence(
            String prevRoom,
            String prevPkg,
            String prevStatus,
            long prevWriteMs,
            String room,
            String pkg,
            String status,
            long nowMs
    ) {
        if (prevWriteMs <= 0L) return true;
        boolean changed = !safeEq(prevRoom, room) || !safeEq(prevPkg, pkg) || !safeEq(prevStatus, status);
        if (changed) return true;
        return (nowMs - prevWriteMs) >= HEARTBEAT_INTERVAL_MS;
    }

    private static boolean safeEq(String a, String b) {
        return (a == null ? "" : a).equals(b == null ? "" : b);
    }

    private static String computeStatus(Context ctx, String pkg) {
        Set<String> allowlist = FocusConfigStore.getAllowlist(ctx);
        boolean ownApp = pkg.isEmpty()
                || pkg.equals(ctx.getPackageName())
                || "com.android.chrome".equals(pkg)
                || "com.android.systemui".equals(pkg);
        if (ownApp) return "IN_ROOM";
        if (allowlist.contains(pkg)) return "STUDYING";
        return "AWAY";
    }

    public static void reportThrottled(Context ctx, String foregroundPkg, String appLabel) {
        long now = System.currentTimeMillis();
        final String room = FocusConfigStore.getPresenceRoom(ctx);
        final String peer = FocusConfigStore.getPresencePeer(ctx);
        final String name = FocusConfigStore.getPresenceName(ctx);
        final String pkg = foregroundPkg == null ? "" : foregroundPkg.trim();
        final String label = appLabel == null || appLabel.isEmpty() ? pkg : appLabel.trim();
        final String status = computeStatus(ctx, pkg);

        if (!shouldReportPresence(
                lastWrittenRoom, lastWrittenPkg, lastWrittenStatus, lastWrittenAtMs,
                room, pkg, status, now
        )) {
            return;
        }

        SharedPreferences p = prefs(ctx);
        if (now - p.getLong(KEY_LAST_REPORT, 0L) < MIN_INTERVAL_MS
                && safeEq(lastWrittenRoom, room)
                && safeEq(lastWrittenPkg, pkg)
                && safeEq(lastWrittenStatus, status)) {
            return;
        }
        lastWrittenRoom = room == null ? "" : room;
        lastWrittenPkg = pkg;
        lastWrittenStatus = status;
        lastWrittenAtMs = now;
        p.edit().putLong(KEY_LAST_REPORT, now).apply();

        final Context app = ctx.getApplicationContext();
        EXECUTOR.execute(() -> publish(app, room, peer, name, pkg, label, status));
    }

    private static void publish(Context ctx, String room, String peer, String name, String pkg, String label, String status) {
        if (room == null || peer == null || room.isEmpty() || peer.isEmpty()) return;
        String token = PresenceAuth.getIdToken(ctx);
        String uid = PresenceAuth.getUid(ctx);
        if (token == null || token.isEmpty() || uid == null || uid.isEmpty()) return;

        long now = System.currentTimeMillis();
        try {
            JSONObject fields = new JSONObject();
            fields.put("roomId", str(room));
            fields.put("peerId", str(peer));
            fields.put("displayName", str(name));
            fields.put("appLabel", str(label));
            fields.put("status", str(status));
            fields.put("updatedAt", num(now));
            fields.put("expiresAt", num(now + 90_000L));
            fields.put("v", num(1));

            JSONObject body = new JSONObject();
            body.put("fields", fields);

            String urlString = "https://firestore.googleapis.com/v1/projects/" + PROJECT_ID
                    + "/databases/(default)/documents/" + COLLECTION + "/" + uid
                    + "?key=" + PresenceAuth.getApiKey(ctx);
            patch(urlString, body.toString(), token);
        } catch (Exception ignored) {
            // Presence is best-effort. The study session itself must keep working offline.
        }
    }

    private static JSONObject str(String value) {
        try {
            JSONObject o = new JSONObject();
            o.put("stringValue", value == null ? "" : value);
            return o;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static JSONObject num(long value) {
        try {
            JSONObject o = new JSONObject();
            o.put("integerValue", String.valueOf(value));
            return o;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static void patch(String urlString, String body, String token) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("PATCH");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(bytes.length);
            OutputStream os = conn.getOutputStream();
            os.write(bytes);
            os.close();
            int code = conn.getResponseCode();
            if (code >= 400) {
                try {
                    java.io.InputStream es = conn.getErrorStream();
                    if (es != null) es.close();
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void clear(Context ctx) {
        lastWrittenRoom = "";
        lastWrittenPkg = "";
        lastWrittenStatus = "";
        lastWrittenAtMs = 0L;
        prefs(ctx).edit().putLong(KEY_LAST_REPORT, 0L).apply();
    }
}
