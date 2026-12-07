package app.omkar.lockedin;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.app.usage.UsageStatsManager;
import android.app.usage.UsageEvents;
import android.os.Build;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;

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
    private static final String KEY_BLOCKED_PACKAGES = "blocked_packages_csv";
    private static final String KEY_APP_LIMITS_JSON = "app_daily_limits_json";
    private static final String KEY_STRICT_FOCUS_MODE = "strict_focus_mode";
    private static final String KEY_STRICT_DEADLINE_ELAPSED_MS = "strict_deadline_elapsed_ms";
    private static final String KEY_ALLOW_YOUTUBE_STUDY = "allow_youtube_study";
    private static final String KEY_ALLOW_PW_STUDY = "allow_physics_wallah_study";

    private static final String DEFAULT_ALLOWED_CHANNELS =
            "Physics Wallah,PW,Alakh Pandey,JEE Wallah,NEET Wallah,Competition Wallah,NCERT Wallah,Mohit Tyagi,3Blue1Brown,Khan Academy,Unacademy,MIT OpenCourseWare,Gate Smashers,Neso Academy,Apna College,CodeWithHarry,Jenny's Lectures";

    private static final Set<String> YOUTUBE_STUDY_PACKAGES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "com.google.android.youtube",
            "com.google.android.apps.youtube.revanced",
            "app.revanced.android.youtube"
    )));

    private static final Set<String> PW_STUDY_PACKAGES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "xyz.penpencil.physicswala",
            "com.penpencil.physicswala",
            "com.physicswallah.app"
    )));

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
            "app.omkar.lockedin,com.android.chrome,com.android.systemui,com.google.android.youtube,xyz.penpencil.physicswala";

    private static final long DAILY_LIMIT_CACHE_TTL_MS = 10_000L;
    private static long dailyUsageCacheDayStartMs = -1L;
    private static long dailyUsageCacheCheckedAtMs = 0L;
    private static Map<String, Long> dailyUsageCache = Collections.emptyMap();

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
        String clean = pkg.trim();
        Set<String> set = getAllowlist(ctx);
        set.add(clean);
        set.addAll(getProtectedPackages(ctx));
        Set<String> blocked = getBlockedPackages(ctx);
        blocked.remove(clean);
        prefs(ctx).edit()
                .putString(KEY_ALLOWLIST, toCsv(set))
                .putString(KEY_BLOCKED_PACKAGES, toCsv(blocked))
                .apply();
    }

    public static Set<String> getBlockedPackages(Context ctx) {
        String csv = prefs(ctx).getString(KEY_BLOCKED_PACKAGES, "");
        Set<String> set = new HashSet<>();
        if (csv != null) {
            for (String item : Arrays.asList(csv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty() && !isProtectedPackage(ctx, trimmed)) {
                    set.add(trimmed);
                }
            }
        }
        return set;
    }

    public static boolean isPackageBlocked(Context ctx, String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return false;
        return getBlockedPackages(ctx).contains(pkg.trim());
    }

    public static void setPackageBlocked(Context ctx, String pkg, boolean blocked) {
        if (ctx == null || pkg == null || pkg.trim().isEmpty()) return;
        String clean = pkg.trim();
        if (blocked && isProtectedPackage(ctx, clean)) return;

        Set<String> blockedSet = getBlockedPackages(ctx);
        Set<String> allowSet = getAllowlist(ctx);
        if (blocked) {
            blockedSet.add(clean);
            allowSet.remove(clean);
        } else {
            blockedSet.remove(clean);
        }
        prefs(ctx).edit()
                .putString(KEY_BLOCKED_PACKAGES, toCsv(blockedSet))
                .putString(KEY_ALLOWLIST, toCsv(allowSet))
                .commit();
        FocusMonitorService.refreshAllowlistInMemory(ctx);
    }

    public static Map<String, Integer> getAppDailyLimits(Context ctx) {
        Map<String, Integer> map = new HashMap<>();
        String raw = prefs(ctx).getString(KEY_APP_LIMITS_JSON, "");
        if (raw == null || raw.trim().isEmpty()) return map;
        try {
            JSONObject obj = new JSONObject(raw);
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                int mins = obj.optInt(key, 0);
                if (mins > 0) map.put(key, mins);
            }
        } catch (Exception ignored) {}
        return map;
    }

    public static void setAppDailyLimit(Context ctx, String pkg, int limitMinutes) {
        if (ctx == null || pkg == null || pkg.trim().isEmpty()) return;
        String clean = pkg.trim();
        Map<String, Integer> limits = getAppDailyLimits(ctx);
        if (limitMinutes > 0) {
            limits.put(clean, limitMinutes);
        } else {
            limits.remove(clean);
        }
        JSONObject obj = new JSONObject();
        for (Map.Entry<String, Integer> entry : limits.entrySet()) {
            try {
                obj.put(entry.getKey(), entry.getValue());
            } catch (Exception ignored) {}
        }
        prefs(ctx).edit().putString(KEY_APP_LIMITS_JSON, obj.toString()).apply();
    }

    public static boolean isStrictFocusMode(Context ctx) {
        if (ctx == null) return false;
        boolean nativeStrict = ctx.getSharedPreferences("lockedin_native_prefs", Context.MODE_PRIVATE)
                .getBoolean("strict_focus_mode", false);
        return prefs(ctx).getBoolean(KEY_STRICT_FOCUS_MODE, nativeStrict);
    }

    public static void setStrictFocusMode(Context ctx, boolean enabled) {
        if (ctx == null) return;
        prefs(ctx).edit().putBoolean(KEY_STRICT_FOCUS_MODE, enabled).commit();
        ctx.getSharedPreferences("lockedin_native_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("strict_focus_mode", enabled)
                .apply();
    }

    public static void setStrictDeadlineElapsedMs(Context ctx, long deadlineElapsedMs) {
        if (ctx == null) return;
        prefs(ctx).edit().putLong(KEY_STRICT_DEADLINE_ELAPSED_MS, Math.max(0L, deadlineElapsedMs)).commit();
    }

    public static long getStrictDeadlineElapsedMs(Context ctx) {
        if (ctx == null) return 0L;
        return prefs(ctx).getLong(KEY_STRICT_DEADLINE_ELAPSED_MS, 0L);
    }

    public static void clearStrictDeadline(Context ctx) {
        if (ctx == null) return;
        prefs(ctx).edit().putLong(KEY_STRICT_DEADLINE_ELAPSED_MS, 0L).commit();
    }

    public static boolean isStrictSessionLocked(Context ctx) {
        if (ctx == null || !isStrictFocusMode(ctx) || !isFocusing(ctx)) return false;
        long deadline = getStrictDeadlineElapsedMs(ctx);
        return deadline > 0L && SystemClock.elapsedRealtime() < deadline;
    }

    public static boolean isYouTubePackage(String pkg) {
        return pkg != null && YOUTUBE_STUDY_PACKAGES.contains(pkg.trim());
    }

    public static boolean isPhysicsWallahPackage(String pkg) {
        return pkg != null && PW_STUDY_PACKAGES.contains(pkg.trim());
    }

    public static boolean isAllowYouTubeStudy(Context ctx) {
        return ctx == null || prefs(ctx).getBoolean(KEY_ALLOW_YOUTUBE_STUDY, true);
    }

    public static void setAllowYouTubeStudy(Context ctx, boolean enabled) {
        if (ctx == null) return;
        prefs(ctx).edit().putBoolean(KEY_ALLOW_YOUTUBE_STUDY, enabled).commit();
        if (enabled) {
            Set<String> allow = getAllowlist(ctx);
            Set<String> blocked = getBlockedPackages(ctx);
            allow.addAll(YOUTUBE_STUDY_PACKAGES);
            blocked.removeAll(YOUTUBE_STUDY_PACKAGES);
            prefs(ctx).edit()
                    .putString(KEY_ALLOWLIST, toCsv(allow))
                    .putString(KEY_BLOCKED_PACKAGES, toCsv(blocked))
                    .commit();
        }
        FocusMonitorService.refreshAllowlistInMemory(ctx);
    }

    public static boolean isAllowPhysicsWallah(Context ctx) {
        return ctx == null || prefs(ctx).getBoolean(KEY_ALLOW_PW_STUDY, true);
    }

    public static void setAllowPhysicsWallah(Context ctx, boolean enabled) {
        if (ctx == null) return;
        prefs(ctx).edit().putBoolean(KEY_ALLOW_PW_STUDY, enabled).commit();
        if (enabled) {
            Set<String> allow = getAllowlist(ctx);
            Set<String> blocked = getBlockedPackages(ctx);
            allow.addAll(PW_STUDY_PACKAGES);
            blocked.removeAll(PW_STUDY_PACKAGES);
            prefs(ctx).edit()
                    .putString(KEY_ALLOWLIST, toCsv(allow))
                    .putString(KEY_BLOCKED_PACKAGES, toCsv(blocked))
                    .commit();
        }
        FocusMonitorService.refreshAllowlistInMemory(ctx);
    }

    public static boolean isPackageAllowedInFocus(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.trim().isEmpty()) return true;
        String clean = pkg.trim();
        if (isProtectedPackage(ctx, clean)) return true;
        if (isDailyLimitExceeded(ctx, clean)) return false;
        if (isAllowYouTubeStudy(ctx) && isYouTubePackage(clean)) return true;
        if (isAllowPhysicsWallah(ctx) && isPhysicsWallahPackage(clean)) return true;
        if (getBlockedPackages(ctx).contains(clean)) return false;
        if (getAllowlist(ctx).contains(clean)) return true;
        return !isFocusing(ctx) || !isStrictFocusMode(ctx);
    }

    public static boolean shouldBlockPackageImmediately(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.trim().isEmpty()) return false;
        String clean = pkg.trim();
        if (isProtectedPackage(ctx, clean)) return false;
        if (isDailyLimitExceeded(ctx, clean)) return true;
        if (isSnoozed(ctx)) return false;
        if (isAllowYouTubeStudy(ctx) && isYouTubePackage(clean)) return false;
        if (isAllowPhysicsWallah(ctx) && isPhysicsWallahPackage(clean)) return false;
        if (getBlockedPackages(ctx).contains(clean)) return true;
        return isFocusing(ctx) && isStrictFocusMode(ctx) && !getAllowlist(ctx).contains(clean);
    }

    /** Enforces a configured per-app daily limit using on-device UsageStats data. */
    public static boolean isDailyLimitExceeded(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.trim().isEmpty()) return false;
        String clean = pkg.trim();
        if (isProtectedPackage(ctx, clean)) return false;
        Integer limitMinutes = getAppDailyLimits(ctx).get(clean);
        if (limitMinutes == null || limitMinutes <= 0 || !FocusMonitorService.hasUsageStatsPermission(ctx)) return false;

        long now = System.currentTimeMillis();
        java.util.Calendar dayStart = java.util.Calendar.getInstance();
        dayStart.set(java.util.Calendar.HOUR_OF_DAY, 0);
        dayStart.set(java.util.Calendar.MINUTE, 0);
        dayStart.set(java.util.Calendar.SECOND, 0);
        dayStart.set(java.util.Calendar.MILLISECOND, 0);
        long startMs = dayStart.getTimeInMillis();
        long usageMs = todayUsageMs(ctx, clean, startMs, now);
        return usageMs >= limitMinutes * 60_000L;
    }

    private static long todayUsageMs(Context ctx, String pkg, long dayStartMs, long nowMs) {
        synchronized (FocusConfigStore.class) {
            if (dailyUsageCacheDayStartMs != dayStartMs || nowMs - dailyUsageCacheCheckedAtMs >= DAILY_LIMIT_CACHE_TTL_MS) {
                HashMap<String, Long> totals = new HashMap<>();
                UsageStatsManager manager = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
                if (manager != null) {
                    try {
                        long queryStartMs = UsageStatsCalculator.lookbackStartMs(dayStartMs);
                        UsageEvents events = manager.queryEvents(queryStartMs, nowMs);
                        if (events != null) {
                            List<UsageStatsCalculator.UsageEventRecord> records = new ArrayList<>();
                            UsageEvents.Event event = new UsageEvents.Event();
                            while (events.hasNextEvent()) {
                                events.getNextEvent(event);
                                int type = event.getEventType();
                                boolean resumed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                                        ? type == UsageEvents.Event.ACTIVITY_RESUMED
                                        : type == UsageEvents.Event.MOVE_TO_FOREGROUND;
                                boolean paused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                                        ? type == UsageEvents.Event.ACTIVITY_PAUSED
                                        : type == UsageEvents.Event.MOVE_TO_BACKGROUND;
                                if (resumed) {
                                    records.add(new UsageStatsCalculator.UsageEventRecord(event.getPackageName(), UsageStatsCalculator.EVENT_RESUMED, event.getTimeStamp()));
                                } else if (paused) {
                                    records.add(new UsageStatsCalculator.UsageEventRecord(event.getPackageName(), UsageStatsCalculator.EVENT_PAUSED, event.getTimeStamp()));
                                }
                            }
                            totals.putAll(UsageStatsCalculator.computeDailyTotals(records, dayStartMs, nowMs, dayStartMs, 1));
                        }
                    } catch (Exception ignored) {}
                }
                dailyUsageCache = totals;
                dailyUsageCacheDayStartMs = dayStartMs;
                dailyUsageCacheCheckedAtMs = nowMs;
            }
            return dailyUsageCache.getOrDefault(pkg, 0L);
        }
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
