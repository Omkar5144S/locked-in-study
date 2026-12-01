package app.omkar.lockedin;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Persists focus session state, snooze timestamps, and allowed study packages.
 */
public final class FocusConfigStore {
    private static final String PREFS = "lockedin_focus_prefs";
    private static final String KEY_FOCUSING = "is_focusing";
    private static final String KEY_END_EPOCH = "session_end_epoch_ms";
    private static final String KEY_SNOOZE_UNTIL = "snooze_until_epoch_ms";
    private static final String KEY_ALLOWLIST = "allowlist_csv";

    private static final String DEFAULT_ALLOWLIST =
            "app.omkar.lockedin,com.android.chrome,com.android.systemui,com.google.android.youtube";

    private FocusConfigStore() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static void startSession(Context ctx, int minutes, String allowlistCsv) {
        int mins = Math.max(1, Math.min(240, minutes));
        long endMs = System.currentTimeMillis() + (mins * 60L * 1000L);
        SharedPreferences.Editor ed = prefs(ctx).edit()
                .putBoolean(KEY_FOCUSING, true)
                .putLong(KEY_END_EPOCH, endMs)
                .putLong(KEY_SNOOZE_UNTIL, 0L);
        if (allowlistCsv != null && !allowlistCsv.trim().isEmpty()) {
            ed.putString(KEY_ALLOWLIST, allowlistCsv.trim());
        }
        ed.apply();
    }

    public static void stopSession(Context ctx) {
        prefs(ctx).edit()
                .putBoolean(KEY_FOCUSING, false)
                .putLong(KEY_END_EPOCH, 0L)
                .putLong(KEY_SNOOZE_UNTIL, 0L)
                .apply();
    }

    public static void snooze(Context ctx, long durationMs) {
        long until = System.currentTimeMillis() + Math.max(10_000L, durationMs);
        prefs(ctx).edit().putLong(KEY_SNOOZE_UNTIL, until).apply();
    }

    public static boolean isFocusing(Context ctx) {
        SharedPreferences p = prefs(ctx);
        if (!p.getBoolean(KEY_FOCUSING, false)) return false;
        long endMs = p.getLong(KEY_END_EPOCH, 0L);
        if (endMs > 0 && System.currentTimeMillis() > endMs) {
            stopSession(ctx);
            return false;
        }
        return true;
    }

    public static boolean isSnoozed(Context ctx) {
        return System.currentTimeMillis() < prefs(ctx).getLong(KEY_SNOOZE_UNTIL, 0L);
    }

    public static void setAllowlistJson(Context ctx, String json) {
        if (json == null) return;
        try {
            JSONArray arr = new JSONArray(json);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                String pkg = arr.optString(i, "").trim();
                if (!pkg.isEmpty()) {
                    if (sb.length() > 0) sb.append(',');
                    sb.append(pkg);
                }
            }
            if (sb.length() > 0) {
                prefs(ctx).edit().putString(KEY_ALLOWLIST, sb.toString()).apply();
            }
        } catch (Exception ignored) {
            // Fallback to comma-separated string
            if (!json.trim().isEmpty()) {
                prefs(ctx).edit().putString(KEY_ALLOWLIST, json.trim()).apply();
            }
        }
    }

    public static Set<String> getAllowlist(Context ctx) {
        String csv = prefs(ctx).getString(KEY_ALLOWLIST, DEFAULT_ALLOWLIST);
        Set<String> set = new HashSet<>();
        set.add(ctx.getPackageName());
        if (csv != null) {
            for (String item : Arrays.asList(csv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        return set;
    }

    public static void setAllowlistFromCsv(Context ctx, String csv) {
        Set<String> set = new HashSet<>();
        set.add(ctx.getPackageName());
        if (csv != null) {
            for (String item : Arrays.asList(csv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String pkg : set) {
            if (sb.length() > 0) sb.append(',');
            sb.append(pkg);
        }
        prefs(ctx).edit().putString(KEY_ALLOWLIST, sb.toString()).apply();
    }

    public static void addAllowlistPackage(Context ctx, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return;
        Set<String> set = getAllowlist(ctx);
        set.add(pkg.trim());
        StringBuilder sb = new StringBuilder();
        for (String item : set) {
            if (sb.length() > 0) sb.append(',');
            sb.append(item);
        }
        prefs(ctx).edit().putString(KEY_ALLOWLIST, sb.toString()).apply();
    }

    public static String getStateJson(Context ctx) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("isFocusing", isFocusing(ctx));
            obj.put("sessionEndEpochMs", prefs(ctx).getLong(KEY_END_EPOCH, 0L));
            obj.put("isSnoozed", isSnoozed(ctx));
            obj.put("allowlist", new JSONArray(getAllowlist(ctx)));
            return obj.toString();
        } catch (Exception e) {
            return "{\"isFocusing\":false}";
        }
    }
}
