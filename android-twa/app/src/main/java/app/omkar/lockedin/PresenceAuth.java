package app.omkar.lockedin;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Minimal Firebase Auth helper for the native presence heartbeat.
 *
 * It signs in as a separate anonymous Firebase user owned by the APK, refreshes
 * its own short-lived token, and never logs or stores credentials in source.
 * The public Firebase Web API key is supplied by the web app at runtime.
 */
public final class PresenceAuth {
    private static final String TAG = "PresenceAuth";
    private static final String PREFS = "lockedin_presence_prefs";
    private static final String ENCRYPTED_TOKEN_PREFS = "lockedin_presence_encrypted_prefs";
    private static final String KEY_API = "api_key";
    private static final String KEY_UID = "uid";
    private static final String KEY_ID_TOKEN = "id_token";
    private static final String KEY_REFRESH_TOKEN = "refresh_token";
    private static final String KEY_EXPIRES_AT = "expires_at_ms";
    private static final String KEY_GUEST_UID = "guest_uid";
    private static volatile SharedPreferences cachedTokenPrefs = null;
    interface PrefsFactory {
        SharedPreferences create(Context ctx) throws Exception;
    }
    static volatile PrefsFactory plaintextPrefsFactory =
            ctx -> ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    static volatile PrefsFactory encryptedTokenPrefsFactory = appCtx -> {
        MasterKey masterKey = new MasterKey.Builder(appCtx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build();
        return EncryptedSharedPreferences.create(
                appCtx,
                ENCRYPTED_TOKEN_PREFS,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        );
    };

    static void resetForTest() {
        cachedTokenPrefs = null;
    }
    private static volatile String lastError = "";
    private static volatile int lastHttpCode = 0;
    private static volatile long authBackoffUntilMs = 0L;
    private static volatile long authBackoffMs = 0L;

    public static final class AuthSession {
        public final String idToken;
        public final String refreshToken;
        public final String localId;
        public final long expiresAtMs;

        AuthSession(String idToken, String refreshToken, String localId, long expiresAtMs) {
            this.idToken = idToken;
            this.refreshToken = refreshToken;
            this.localId = localId;
            this.expiresAtMs = expiresAtMs;
        }
    }

    public static AuthSession parseSession(JSONObject result, long nowMs) {
        String idToken = result.optString("id_token", result.optString("idToken", ""));
        String refreshToken = result.optString("refresh_token", result.optString("refreshToken", ""));
        String uid = result.optString("user_id", result.optString("localId", ""));
        String expiresIn = result.optString("expires_in", result.optString("expiresIn", "3600"));
        return parseSessionValues(idToken, refreshToken, uid, expiresIn, nowMs);
    }

    public static AuthSession parseSessionValues(String idToken, String refreshToken, String uid,
                                                  String expiresIn, long nowMs) {
        if (idToken.isEmpty() || uid.isEmpty()) return null;
        long duration;
        try { duration = Math.max(300L, Long.parseLong(expiresIn) * 1000L); }
        catch (Exception ignored) { duration = 3600_000L; }
        return new AuthSession(idToken, refreshToken, uid, nowMs + duration);
    }

    public static String authorizationHeader(String token) {
        return token == null || token.trim().isEmpty() ? null : "Bearer " + token;
    }

    private PresenceAuth() {}

    private static SharedPreferences prefs(Context ctx) {
        Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        try {
            return plaintextPrefsFactory.create(appCtx);
        } catch (Exception e) {
            return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        }
    }

    private static void logWarn(String msg, Throwable t) {
        try {
            Log.w(TAG, msg, t);
        } catch (RuntimeException ignored) {
            // Unit tests without Robolectric do not mock android.util.Log.
        }
    }

    private static SharedPreferences tokenPrefs(Context ctx) {
        SharedPreferences current = cachedTokenPrefs;
        if (current != null) {
            migrateLegacyTokens(ctx, current);
            return current;
        }
        synchronized (PresenceAuth.class) {
            if (cachedTokenPrefs != null) {
                migrateLegacyTokens(ctx, cachedTokenPrefs);
                return cachedTokenPrefs;
            }
            Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
            try {
                SharedPreferences enc = encryptedTokenPrefsFactory.create(appCtx);
                migrateLegacyTokens(appCtx, enc);
                cachedTokenPrefs = enc;
                return enc;
            } catch (Exception e) {
                logWarn("Encrypted token storage unavailable; tokens will not be written in plaintext", e);
                return null;
            }
        }
    }

    private static void migrateLegacyTokens(Context ctx, SharedPreferences encrypted) {
        SharedPreferences legacy = prefs(ctx);
        boolean hasId = legacy.contains(KEY_ID_TOKEN);
        boolean hasRefresh = legacy.contains(KEY_REFRESH_TOKEN);
        if (!hasId && !hasRefresh) return;
        try {
            SharedPreferences.Editor encEd = encrypted.edit();
            if (hasId) {
                String legacyId = legacy.getString(KEY_ID_TOKEN, "");
                if (legacyId != null && !legacyId.isEmpty() && encrypted.getString(KEY_ID_TOKEN, "").isEmpty()) {
                    encEd.putString(KEY_ID_TOKEN, legacyId);
                }
            }
            if (hasRefresh) {
                String legacyRefresh = legacy.getString(KEY_REFRESH_TOKEN, "");
                if (legacyRefresh != null && !legacyRefresh.isEmpty() && encrypted.getString(KEY_REFRESH_TOKEN, "").isEmpty()) {
                    encEd.putString(KEY_REFRESH_TOKEN, legacyRefresh);
                }
            }
            if (encEd.commit()) {
                legacy.edit().remove(KEY_ID_TOKEN).remove(KEY_REFRESH_TOKEN).commit();
            }
        } catch (Exception e) {
            logWarn("Legacy presence token migration failed", e);
        }
    }

    static String getStoredIdTokenForTest(Context ctx) {
        SharedPreferences tp = tokenPrefs(ctx);
        return tp == null ? "" : tp.getString(KEY_ID_TOKEN, "");
    }

    static String getStoredRefreshTokenForTest(Context ctx) {
        SharedPreferences tp = tokenPrefs(ctx);
        return tp == null ? "" : tp.getString(KEY_REFRESH_TOKEN, "");
    }

    public static void configure(Context ctx, String apiKey) {
        if (apiKey == null || apiKey.trim().isEmpty()) return;
        prefs(ctx).edit().putString(KEY_API, apiKey.trim()).apply();
    }

    public static synchronized void invalidateToken(Context ctx) {
        SharedPreferences tp = tokenPrefs(ctx);
        if (tp != null) {
            tp.edit()
                    .remove(KEY_ID_TOKEN)
                    .remove(KEY_REFRESH_TOKEN)
                    .apply();
        }
        prefs(ctx).edit()
                .remove(KEY_ID_TOKEN)
                .remove(KEY_REFRESH_TOKEN)
                .remove(KEY_UID)
                .remove(KEY_EXPIRES_AT)
                .apply();
    }

    public static synchronized void storeSession(Context ctx, JSONObject result) {
        AuthSession session = parseSession(result, System.currentTimeMillis());
        if (session == null) return;
        SharedPreferences tp = tokenPrefs(ctx);
        if (tp != null) {
            tp.edit()
                    .putString(KEY_ID_TOKEN, session.idToken)
                    .putString(KEY_REFRESH_TOKEN, session.refreshToken)
                    .apply();
        }
        prefs(ctx).edit()
                .putString(KEY_UID, session.localId)
                .putLong(KEY_EXPIRES_AT, session.expiresAtMs)
                .apply();
    }

    public static synchronized String getIdToken(Context ctx) {
        SharedPreferences p = prefs(ctx);
        SharedPreferences tp = tokenPrefs(ctx);
        String apiKey = p.getString(KEY_API, "");
        if (apiKey == null || apiKey.isEmpty()) return null;

        long now = System.currentTimeMillis();
        String token = tp == null ? "" : tp.getString(KEY_ID_TOKEN, "");
        long expiresAt = p.getLong(KEY_EXPIRES_AT, 0L);
        if (token != null && !token.isEmpty() && expiresAt > now + 60_000L) {
            return token;
        }
        if (now < authBackoffUntilMs) {
            // A previous attempt was rate limited (TOO_MANY_ATTEMPTS_TRY_LATER) or timed out.
            // Short-circuit instead of hammering Identity Toolkit on every poll.
            lastError = "Auth cooling down (" + ((authBackoffUntilMs - now + 999L) / 1000L) + "s left)";
            return null;
        }

        String refresh = tp == null ? "" : tp.getString(KEY_REFRESH_TOKEN, "");
        JSONObject result = null;
        if (refresh != null && !refresh.isEmpty()) {
            result = postForm(
                    "https://securetoken.googleapis.com/v1/token?key=" + apiKey,
                    "grant_type=refresh_token&refresh_token=" + refresh
            );
            if (result == null) {
                // Only abandon the refresh token when the server explicitly rejects it as invalid
                // (TOKEN_EXPIRED / INVALID_REFRESH_TOKEN / USER_DISABLED / invalid_grant). A network
                // failure or timeout must NOT orphan the user's identity: keep the token and return
                // null so the caller can retry later instead of minting a brand-new anonymous uid.
                if (lastHttpCode != 0 && isTokenInvalidError(getLastError())) {
                    if (tp != null) tp.edit().remove(KEY_REFRESH_TOKEN).apply();
                    refresh = "";
                } else {
                    scheduleBackoff();
                    return null;
                }
            }
        }
        if (result == null) {
            result = postJson(
                    "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=" + apiKey,
                    "{\"returnSecureToken\":true}"
            );
        }
        if (result == null) {
            // Anonymous sign-up is rate limited per IP (HTTP 400 TOO_MANY_ATTEMPTS_TRY_LATER).
            // Back off so one failure cannot become a retry storm that keeps the app limited.
            scheduleBackoff();
            return null;
        }

        AuthSession session = parseSession(result, now);
        if (session == null) return null;

        if (tp != null) {
            tp.edit()
                    .putString(KEY_ID_TOKEN, session.idToken)
                    .putString(KEY_REFRESH_TOKEN, session.refreshToken.isEmpty() ? refresh : session.refreshToken)
                    .apply();
        }
        p.edit()
                .putString(KEY_UID, session.localId)
                .putLong(KEY_EXPIRES_AT, session.expiresAtMs)
                .apply();
        authBackoffUntilMs = 0L;
        authBackoffMs = 0L;
        return session.idToken;
    }

    public static String getUid(Context ctx) {
        String uid = prefs(ctx).getString(KEY_UID, "");
        return uid == null ? "" : uid;
    }

    /** Reads the Firebase uid from an ID token payload (`user_id`, then `sub` / `localId`). */
    public static String uidFromIdToken(String idToken) {
        if (idToken == null || idToken.isEmpty()) return "";
        String[] parts = idToken.split("\\.");
        if (parts.length < 2) return "";
        String payload;
        try {
            payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
        return firstJsonString(payload, "user_id", "sub", "localId");
    }

    /** First non-empty top-level-ish string value for the given keys; avoids org.json so it is unit-testable. */
    private static String firstJsonString(String json, String... keys) {
        for (String key : keys) {
            String needle = "\"" + key + "\"";
            int at = json.indexOf(needle);
            while (at >= 0) {
                int colon = json.indexOf(':', at + needle.length());
                if (colon < 0) break;
                int open = json.indexOf('"', colon + 1);
                if (open < 0) break;
                StringBuilder value = new StringBuilder();
                for (int i = open + 1; i < json.length(); i++) {
                    char c = json.charAt(i);
                    if (c == '\\' && i + 1 < json.length()) {
                        value.append(json.charAt(++i));
                    } else if (c == '"') {
                        break;
                    } else {
                        value.append(c);
                    }
                }
                String trimmed = value.toString().trim();
                if (!trimmed.isEmpty()) return trimmed;
                at = json.indexOf(needle, at + needle.length());
            }
        }
        return "";
    }

    /** Minimal view of the auth prefs, so the token/uid pairing is unit-testable. */
    public interface SessionStore {
        /** Stored ID token, or null when auth failed. */
        String token();
        /** Stored uid, possibly blank after a concurrent invalidateToken(). */
        String uid();
        void saveUid(String uid);
    }

    /** Testable core: never returns a token paired with a blank uid when the token carries one. */
    public static String[] readSession(SessionStore store) {
        String token = store.token();
        String uid = store.uid();
        if ((uid == null || uid.isEmpty()) && token != null && !token.isEmpty()) {
            String recovered = uidFromIdToken(token);
            if (!recovered.isEmpty()) {
                store.saveUid(recovered);
                uid = recovered;
            }
        }
        return new String[]{token, uid == null ? "" : uid};
    }

    /**
     * Token and uid from one synchronized read.
     *
     * A concurrent {@link #invalidateToken(Context)} (401 retry in a Firestore request, or
     * sign-out) can clear prefs between a separate getIdToken() and getUid() call, leaving a
     * valid token with a blank uid — that crashed the room sync (v1.7.0.1 report). The uid is
     * also recovered from the token payload and written back when prefs left it behind.
     *
     * @return {@code [token, uid]}; token is null when auth failed, uid is empty when it
     *         cannot be determined from either prefs or the token.
     */
    public static synchronized String[] getTokenAndUid(final Context ctx) {
        final String token = getIdToken(ctx);
        return readSession(new SessionStore() {
            @Override public String token() { return token; }
            @Override public String uid() { return getUid(ctx); }
            @Override public void saveUid(String uid) { prefs(ctx).edit().putString(KEY_UID, uid).apply(); }
        });
    }

    /**
     * Cooldown after a failed sign-in attempt. Rate limits are per IP and last minutes; a 400
     * TOO_MANY_ATTEMPTS_TRY_LATER from repeated retries kept the app locked out (v1.7.0.3 report).
     */
    public static long backoffBaseMs(String error, int httpCode) {
        String err = error == null ? "" : error.toUpperCase(java.util.Locale.US);
        if (err.contains("TOO_MANY_ATTEMPTS")) return 300_000L;
        if (httpCode == 0) return 10_000L;
        return 30_000L;
    }

    private static void scheduleBackoff() {
        authBackoffMs = backoffBaseMs(getLastError(), lastHttpCode);
        authBackoffUntilMs = System.currentTimeMillis() + authBackoffMs;
    }

    /** Milliseconds left in the current auth cooldown; 0 when a fresh attempt may run. */
    public static long backoffRemainingMs() {
        long left = authBackoffUntilMs - System.currentTimeMillis();
        return left > 0L ? left : 0L;
    }

    public static String getApiKey(Context ctx) {
        String key = prefs(ctx).getString(KEY_API, "");
        return key == null ? "" : key;
    }

    public static String getLastError() {
        return lastError == null ? "" : lastError;
    }

    public static synchronized String getOrCreateGuestUid(Context ctx) {
        SharedPreferences p = prefs(ctx);
        String existing = p.getString(KEY_GUEST_UID, "");
        if (existing != null && !existing.isEmpty()) return existing;
        String generated = "guest_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        p.edit().putString(KEY_GUEST_UID, generated).apply();
        return generated;
    }

    private static long parseExpiresIn(JSONObject obj) {
        try {
            String raw = obj.optString("expiresIn", obj.optString("expires_in", "3600"));
            return Math.max(300L, Long.parseLong(raw) * 1000L);
        } catch (Exception e) {
            return 3600_000L;
        }
    }

    /** True only when the server explicitly rejected the refresh token as invalid. */
    private static boolean isTokenInvalidError(String err) {
        if (err == null) return false;
        String e = err.toLowerCase();
        return e.contains("invalid_grant")
            || e.contains("invalid_refresh_token")
            || e.contains("token_expired")
            || e.contains("user_disabled")
            || e.contains("token_expired")
            || e.contains("USER_DISABLED");
    }

    private static JSONObject postJson(String urlString, String body) {
        return post(urlString, body, "application/json");
    }

    private static JSONObject postForm(String urlString, String body) {
        return post(urlString, body, "application/x-www-form-urlencoded");
    }

    private static JSONObject post(String urlString, String body, String contentType) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", contentType);
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(bytes.length);
            OutputStream os = conn.getOutputStream();
            os.write(bytes);
            os.close();
            int code = conn.getResponseCode();
            lastHttpCode = code;
            if (code < 200 || code >= 300) {
                String errBody = readStream(conn.getErrorStream());
                String detail = errBody;
                try {
                    JSONObject errJson = new JSONObject(errBody);
                    JSONObject errObj = errJson.optJSONObject("error");
                    if (errObj != null) {
                        detail = errObj.optString("message", errBody);
                    }
                } catch (Exception ignored) {}
                lastError = "Auth HTTP " + code + (detail.isEmpty() ? "" : ": " + detail);
                return null;
            }
            lastError = "";
            lastHttpCode = 0;
            return new JSONObject(readStream(conn.getInputStream()));
        } catch (Exception e) {
            lastHttpCode = 0;
            lastError = "Auth " + e.getClass().getSimpleName() + (e.getMessage() != null ? ": " + e.getMessage() : "");
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readStream(java.io.InputStream is) {
        if (is == null) return "";
        try {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            is.close();
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }
}
