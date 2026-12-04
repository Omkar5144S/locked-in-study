package app.omkar.lockedin;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Collections;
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
    private static final String KEY_PRESENCE_ROOM = "presence_room";
    private static final String KEY_PRESENCE_PEER = "presence_peer";
    private static final String KEY_PRESENCE_NAME = "presence_name";
    private static final String KEY_ALLOWED_CHANNELS = "allowed_channels_csv";
    private static final String KEY_BLOCK_SHORTS = "block_shorts";
    private static final String KEY_BLOCK_ADULT = "block_adult_sites";
    private static final String KEY_YT_STUDY_ONLY = "youtube_study_only";
    private static final String KEY_SILENT_SHORTS = "silent_shorts_auto_back";
    private static final String KEY_ANTI_UNINSTALL = "anti_uninstall_enabled";

    private static final String DEFAULT_ALLOWED_CHANNELS =
            "Physics Wallah,Mohit Tyagi,3Blue1Brown,Khan Academy,Unacademy,MIT OpenCourseWare,Gate Smashers,Neso Academy,Apna College,CodeWithHarry,Jenny's Lectures";

    private static final Set<String> PROTECTED_PACKAGES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "app.omkar.lockedin",
            "com.android.chrome",
            "com.android.systemui",
            "com.android.settings",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.google.android.gms",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.camera",
            "com.android.deskclock",
            "com.google.android.deskclock"
    )));

    private static final String DEFAULT_ALLOWLIST =
            "app.omkar.lockedin,com.android.chrome,com.android.systemui,com.google.android.youtube";

    private FocusConfigStore() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String getDefaultLauncherPackage(Context ctx) {
        try {
            PackageManager pm = ctx.getPackageManager();
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo ri = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri != null && ri.activityInfo != null && ri.activityInfo.packageName != null) {
                return ri.activityInfo.packageName.trim();
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static Set<String> getProtectedPackages(Context ctx) {
        Set<String> set = new HashSet<>(PROTECTED_PACKAGES);
        if (ctx != null) {
            set.add(ctx.getPackageName());
            String launcher = getDefaultLauncherPackage(ctx);
            if (!launcher.isEmpty()) set.add(launcher);
        }
        return set;
    }

    public static boolean isProtectedPackage(Context ctx, String pkg) {
        if (pkg == null) return false;
        return getProtectedPackages(ctx).contains(pkg.trim());
    }

    private static String toCsv(Set<String> set) {
        StringBuilder sb = new StringBuilder();
        for (String pkg : set) {
            String trimmed = pkg != null ? pkg.trim() : "";
            if (trimmed.isEmpty()) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(trimmed);
        }
        return sb.toString();
    }

    public static void startSession(Context ctx, int minutes, String allowlistCsv) {
        startSession(ctx, minutes, 0, allowlistCsv);
    }

    public static void startSession(Context ctx, int minutes, int seconds, String allowlistCsv) {
        int rawSeconds = seconds > 0 ? seconds : (Math.max(1, minutes) * 60);
        int totalSeconds = Math.max(60, Math.min(240 * 60, rawSeconds));
        long endMs = System.currentTimeMillis() + (totalSeconds * 1000L);

        // Union web allowlist into existing native allowlist + protected packages (never overwrite quick-allowed apps)
        Set<String> merged = new HashSet<>(getAllowlist(ctx));
        if (allowlistCsv != null && !allowlistCsv.trim().isEmpty()) {
            for (String item : Arrays.asList(allowlistCsv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) merged.add(trimmed);
            }
        }
        merged.addAll(getProtectedPackages(ctx));

        prefs(ctx).edit()
                .putBoolean(KEY_FOCUSING, true)
                .putLong(KEY_END_EPOCH, endMs)
                .putLong(KEY_SNOOZE_UNTIL, 0L)
                .putString(KEY_ALLOWLIST, toCsv(merged))
                .commit();
    }

    public static void stopSession(Context ctx) {
        prefs(ctx).edit()
                .putBoolean(KEY_FOCUSING, false)
                .putLong(KEY_END_EPOCH, 0L)
                .putLong(KEY_SNOOZE_UNTIL, 0L)
                .commit();
    }

    public static void setPresenceTarget(Context ctx, String roomId, String peerId, String displayName) {
        prefs(ctx).edit()
                .putString(KEY_PRESENCE_ROOM, roomId == null ? "" : roomId.trim())
                .putString(KEY_PRESENCE_PEER, peerId == null ? "" : peerId.trim())
                .putString(KEY_PRESENCE_NAME, displayName == null ? "" : displayName.trim())
                .apply();
    }

    public static void clearPresenceTarget(Context ctx) {
        prefs(ctx).edit()
                .remove(KEY_PRESENCE_ROOM)
                .remove(KEY_PRESENCE_PEER)
                .remove(KEY_PRESENCE_NAME)
                .apply();
    }

    public static String getPresenceRoom(Context ctx) {
        return prefs(ctx).getString(KEY_PRESENCE_ROOM, "");
    }

    public static String getPresencePeer(Context ctx) {
        return prefs(ctx).getString(KEY_PRESENCE_PEER, "");
    }

    public static String getPresenceName(Context ctx) {
        return prefs(ctx).getString(KEY_PRESENCE_NAME, "");
    }

    public static boolean hasPresenceTarget(Context ctx) {
        String room = getPresenceRoom(ctx);
        String peer = getPresencePeer(ctx);
        return room != null && peer != null && !room.isEmpty() && !peer.isEmpty();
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
        Set<String> set = new HashSet<>(getProtectedPackages(ctx));
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                String pkg = arr.optString(i, "").trim();
                if (!pkg.isEmpty()) set.add(pkg);
            }
        } catch (Exception ignored) {
            for (String item : Arrays.asList(json.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        prefs(ctx).edit().putString(KEY_ALLOWLIST, toCsv(set)).apply();
    }

    public static Set<String> getAllowlist(Context ctx) {
        String csv = prefs(ctx).getString(KEY_ALLOWLIST, DEFAULT_ALLOWLIST);
        Set<String> set = new HashSet<>(getProtectedPackages(ctx));
        if (csv != null) {
            for (String item : Arrays.asList(csv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        return set;
    }

    public static void setAllowlistFromCsv(Context ctx, String csv) {
        Set<String> set = new HashSet<>(getProtectedPackages(ctx));
        if (csv != null) {
            for (String item : Arrays.asList(csv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        prefs(ctx).edit().putString(KEY_ALLOWLIST, toCsv(set)).apply();
    }

    public static void addAllowlistPackage(Context ctx, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return;
        Set<String> set = getAllowlist(ctx);
        set.add(pkg.trim());
        set.addAll(getProtectedPackages(ctx));
        prefs(ctx).edit().putString(KEY_ALLOWLIST, toCsv(set)).apply();
    }

    public static void syncFocusState(
            Context ctx,
            boolean isFocusing,
            int remainingSeconds,
            String allowedAppsJson,
            String allowedChannelsJson,
            boolean blockShorts,
            boolean blockAdultSites
    ) {
        if (allowedAppsJson != null && !allowedAppsJson.trim().isEmpty()) {
            setAllowlistJson(ctx, allowedAppsJson);
        }
        if (allowedChannelsJson != null && !allowedChannelsJson.trim().isEmpty()) {
            setAllowedChannelsJson(ctx, allowedChannelsJson);
        }
        SharedPreferences.Editor ed = prefs(ctx).edit()
                .putBoolean(KEY_BLOCK_SHORTS, blockShorts)
                .putBoolean(KEY_BLOCK_ADULT, blockAdultSites);

        if (isFocusing) {
            int safeSecs = Math.max(60, Math.min(240 * 60, remainingSeconds > 0 ? remainingSeconds : 25 * 60));
            ed.putBoolean(KEY_FOCUSING, true)
                    .putLong(KEY_END_EPOCH, System.currentTimeMillis() + (safeSecs * 1000L))
                    .putLong(KEY_SNOOZE_UNTIL, 0L);
        } else {
            ed.putBoolean(KEY_FOCUSING, false)
                    .putLong(KEY_END_EPOCH, 0L)
                    .putLong(KEY_SNOOZE_UNTIL, 0L);
        }
        ed.commit();
    }

    public static int getRemainingMinutes(Context ctx) {
        long endMs = prefs(ctx).getLong(KEY_END_EPOCH, 0L);
        long remMs = endMs - System.currentTimeMillis();
        if (remMs <= 0L) return 0;
        return (int) Math.max(1L, Math.ceil(remMs / 60000.0));
    }

    public static boolean isBlockShorts(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BLOCK_SHORTS, true);
    }

    public static void setBlockShorts(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_BLOCK_SHORTS, enabled).commit();
    }

    public static boolean isBlockAdultSites(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BLOCK_ADULT, true);
    }

    public static boolean isYoutubeStudyOnly(Context ctx) {
        return prefs(ctx).getBoolean(KEY_YT_STUDY_ONLY, false);
    }

    public static void setYoutubeStudyOnly(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_YT_STUDY_ONLY, enabled).commit();
    }

    public static boolean isSilentShortsAutoBack(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SILENT_SHORTS, false);
    }

    public static void setSilentShortsAutoBack(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_SILENT_SHORTS, enabled).commit();
    }

    public static boolean isAntiUninstallEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_ANTI_UNINSTALL, false);
    }

    public static void setAntiUninstallEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_ANTI_UNINSTALL, enabled).apply();
    }

    public static void setAllowedChannelsJson(Context ctx, String json) {
        if (json == null) return;
        Set<String> set = new HashSet<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                String ch = arr.optString(i, "").trim();
                if (!ch.isEmpty()) set.add(ch);
            }
        } catch (Exception ignored) {
            for (String item : Arrays.asList(json.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        prefs(ctx).edit().putString(KEY_ALLOWED_CHANNELS, toCsv(set)).commit();
    }

    public static Set<String> getAllowedChannels(Context ctx) {
        String csv = prefs(ctx).getString(KEY_ALLOWED_CHANNELS, DEFAULT_ALLOWED_CHANNELS);
        Set<String> set = new HashSet<>();
        if (csv != null) {
            for (String item : Arrays.asList(csv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) set.add(trimmed);
            }
        }
        return set;
    }

    public static void addAllowedChannel(Context ctx, String channel) {
        if (channel == null || channel.trim().isEmpty()) return;
        Set<String> set = getAllowedChannels(ctx);
        set.add(channel.trim());
        prefs(ctx).edit().putString(KEY_ALLOWED_CHANNELS, toCsv(set)).commit();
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
