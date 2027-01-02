package app.omkar.lockedin;

import android.app.AppOpsManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.provider.Settings;
import java.util.Set;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import app.omkar.lockedin.nativeui.data.StudyHistoryStore;

/**
 * ForegroundService skeleton that monitors the active foreground app via UsageStatsManager
 * during a focus session and nudges the user gently via FocusOverlayActivity.
 */
public class FocusMonitorService extends Service {
    public static final String ACTION_START = "app.omkar.lockedin.FOCUS_START";
    public static final String ACTION_STOP = "app.omkar.lockedin.FOCUS_STOP";

    private static final String CHANNEL_ID = "lockedin_focus_channel";
    private static final String NUDGE_CHANNEL_ID = "lockedin_nudge_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final int NUDGE_NOTIFICATION_ID = 1004;
    private static final long POLL_INTERVAL_MS = 2000L;
    private static final long NUDGE_COOLDOWN_MS = 15000L;
    private static final long NOTIFICATION_REFRESH_MS = 60_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock presenceWakeLock;
    private long lastNudgeEpochMs = 0L;
    private String lastKnownForegroundPkg = null;
    private boolean polling = false;
    private long lastNotificationRefreshMs = 0L;
    private static volatile Set<String> activeAllowlistCache = null;

    public static void onPowerBreakCompleted(Context context, String subject) {
        try {
            ToneGenerator chime = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 48);
            chime.startTone(ToneGenerator.TONE_PROP_ACK, 450);
            new Handler(Looper.getMainLooper()).postDelayed(chime::release, 650L);
        } catch (Exception ignored) {}

        Intent checkIn = new Intent(context, FocusOverlayActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(FocusOverlayActivity.EXTRA_BREAK_RETURN, true)
                .putExtra(FocusOverlayActivity.EXTRA_SUBJECT, subject == null ? "" : subject)
                .putExtra(FocusOverlayActivity.EXTRA_DISTRACTING_LABEL, "your break");
        try { context.startActivity(checkIn); } catch (Exception ignored) {}
    }

    public static void refreshAllowlistInMemory(Context ctx) {
        activeAllowlistCache = FocusConfigStore.getAllowlist(ctx);
    }

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            if (!polling) return;
            if (!FocusConfigStore.isFocusing(FocusMonitorService.this)) {
                stopMonitoringAndSelf();
                return;
            }
            checkForegroundApp();
            reportPresence();
            refreshProgressNotificationIfNeeded();
            handler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_STOP.equals(action)) {
            FocusConfigStore.stopSession(this);
            stopMonitoringAndSelf();
            return START_NOT_STICKY;
        }

        // I-13: Only acquire wake lock when actively tracking room presence.
        if (FocusConfigStore.hasPresenceTarget(this)) {
            acquirePresenceWakeLock();
        } else {
            releasePresenceWakeLock();
        }
        ensureNotificationChannel();
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }

        if (!polling) {
            refreshAllowlistInMemory(this);
            polling = true;
            handler.post(pollTask);
        }
        reportPresence();
        return START_STICKY;
    }

    private void stopMonitoringAndSelf() {
        polling = false;
        activeAllowlistCache = null;
        handler.removeCallbacks(pollTask);
        FocusConfigStore.clearPresenceTarget(this);
        PresenceReporter.clear(this);
        releasePresenceWakeLock();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        stopSelf();
    }

    private void reportPresence() {
        if (!FocusConfigStore.hasPresenceTarget(this)) return;
        acquirePresenceWakeLock();
        String pkg = queryRecentForegroundPackage();
        if (pkg == null || pkg.isEmpty()) return;
        PresenceReporter.reportThrottled(this, pkg, resolveAppLabel(pkg));
    }

    private void acquirePresenceWakeLock() {
        try {
            if (presenceWakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    presenceWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "lockedin:presence");
                    presenceWakeLock.setReferenceCounted(false);
                }
            }
            if (presenceWakeLock != null && !presenceWakeLock.isHeld()) {
                presenceWakeLock.acquire(10 * 60 * 1000L);
            }
        } catch (Exception ignored) {}
    }

    private void releasePresenceWakeLock() {
        try {
            if (presenceWakeLock != null && presenceWakeLock.isHeld()) presenceWakeLock.release();
        } catch (Exception ignored) {}
        presenceWakeLock = null;
    }

    private void checkForegroundApp() {
        if (!hasUsageStatsPermission(this)) {
            return;
        }
        String pkg = queryRecentForegroundPackage();
        if (pkg == null || pkg.isEmpty()) return;

        boolean dailyLimitReached = FocusConfigStore.isDailyLimitExceeded(this, pkg);
        if (FocusConfigStore.isSnoozed(this) && !dailyLimitReached) return;
        if (!dailyLimitReached && FocusConfigStore.isPackageAllowedInFocus(this, pkg)) return;

        long now = System.currentTimeMillis();
        if (now - lastNudgeEpochMs < NUDGE_COOLDOWN_MS) return;
        lastNudgeEpochMs = now;

        String appLabel = resolveAppLabel(pkg);
        sendGentleDistractionNudgeNotification(appLabel, dailyLimitReached);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) {
            Intent overlay = new Intent(this, FocusOverlayActivity.class);
            overlay.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            overlay.putExtra(FocusOverlayActivity.EXTRA_DISTRACTING_PKG, pkg);
            overlay.putExtra(FocusOverlayActivity.EXTRA_DISTRACTING_LABEL, appLabel);
            if (dailyLimitReached) {
                overlay.putExtra(FocusOverlayActivity.EXTRA_SHIELD_TITLE, appLabel + " daily limit reached");
                overlay.putExtra(FocusOverlayActivity.EXTRA_SHIELD_BODY, "You reached the daily app limit set in the Usage tab.");
            }
            try { startActivity(overlay); } catch (Exception ignored) {}
        }
    }

    private void sendGentleDistractionNudgeNotification(String appLabel, boolean dailyLimitReached) {
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm == null) return;
            ensureNotificationChannel();
            Intent openApp = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("lockedin://focus?action=resume"), this, app.omkar.lockedin.nativeui.NativeMainActivity.class);
            openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pi = PendingIntent.getActivity(this, 42, openApp, flags);
            String title = dailyLimitReached ? appLabel + " daily limit reached" : "Gentle focus check-in";
            String body = "You've been in " + appLabel + " for a while. Want to get back to focus?";
            Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(this, NUDGE_CHANNEL_ID)
                    : new Notification.Builder(this);
            Notification nudge = builder
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setSmallIcon(R.drawable.ic_notification_icon)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .build();
            nm.notify(NUDGE_NOTIFICATION_ID, nudge);
        } catch (Exception ignored) {}
    }

    private String resolveAppLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            return label != null ? label.toString() : pkg;
        } catch (Exception e) {
            return pkg;
        }
    }

    private String queryRecentForegroundPackage() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return lastKnownForegroundPkg;
        long end = System.currentTimeMillis();
        long start = end - 60_000L;
        UsageEvents events = usm.queryEvents(start, end);
        if (events == null) return lastKnownForegroundPkg;

        UsageEvents.Event ev = new UsageEvents.Event();
        String latestPkg = null;
        while (events.hasNextEvent()) {
            events.getNextEvent(ev);
            if (ev.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND
                    || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && ev.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED)) {
                latestPkg = ev.getPackageName();
            }
        }
        if (latestPkg != null && !latestPkg.isEmpty()) {
            lastKnownForegroundPkg = latestPkg;
        }
        return lastKnownForegroundPkg;
    }

    public static boolean hasUsageStatsPermission(Context ctx) {
        AppOpsManager appOps = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) return false;
        int mode;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
        } else {
            mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private void ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "LOCKED-IN Focus Session",
                    NotificationManager.IMPORTANCE_LOW
            );
            ch.setDescription("Keeps your gentle focus reminder active while studying.");
            NotificationChannel nudgeCh = new NotificationChannel(
                    NUDGE_CHANNEL_ID,
                    "Focus Distraction Nudges",
                    NotificationManager.IMPORTANCE_HIGH
            );
            nudgeCh.setDescription("Gentle reminders when you open a distracting app during focus.");
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(ch);
                nm.createNotificationChannel(nudgeCh);
            }
        }
    }

    private Notification buildNotification() {
        Intent openApp = new Intent(this, app.omkar.lockedin.nativeui.NativeMainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, openApp, flags);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        int todayMinutes = StudyHistoryStore.INSTANCE.getDailyMinutesMap(this).getOrDefault(todayKey, 0);
        int allTimeMinutes = StudyHistoryStore.INSTANCE.getTotalFocusMinutes(this);
        String progress = "Today: " + formatDuration(todayMinutes) + " studied · Screen: " + formatDuration(getTodayScreenMinutes());
        return builder
                .setContentTitle("LOCKED-IN Focus Active")
                .setContentText(progress)
                .setStyle(new Notification.BigTextStyle().bigText(progress + ". Gentle distraction guard is active."))
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    private void refreshProgressNotificationIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastNotificationRefreshMs < NOTIFICATION_REFRESH_MS) return;
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isInteractive()) return;
        lastNotificationRefreshMs = now;
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification());
    }

    private int getTodayScreenMinutes() {
        if (!hasUsageStatsPermission(this)) return 0;
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) return 0;
        java.util.Calendar midnight = java.util.Calendar.getInstance();
        midnight.set(java.util.Calendar.HOUR_OF_DAY, 0);
        midnight.set(java.util.Calendar.MINUTE, 0);
        midnight.set(java.util.Calendar.SECOND, 0);
        midnight.set(java.util.Calendar.MILLISECOND, 0);
        long start = midnight.getTimeInMillis();
        long now = System.currentTimeMillis();
        UsageEvents events = usm.queryEvents(start, now);
        if (events == null) return 0;
        java.util.ArrayList<UsageStatsCalculator.UsageEventRecord> records = new java.util.ArrayList<>();
        UsageEvents.Event event = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            int type = event.getEventType();
            boolean resumed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    ? type == UsageEvents.Event.ACTIVITY_RESUMED : type == UsageEvents.Event.MOVE_TO_FOREGROUND;
            boolean paused = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    ? type == UsageEvents.Event.ACTIVITY_PAUSED : type == UsageEvents.Event.MOVE_TO_BACKGROUND;
            if (resumed) records.add(new UsageStatsCalculator.UsageEventRecord(event.getPackageName(), UsageStatsCalculator.EVENT_RESUMED, event.getTimeStamp()));
            else if (paused) records.add(new UsageStatsCalculator.UsageEventRecord(event.getPackageName(), UsageStatsCalculator.EVENT_PAUSED, event.getTimeStamp()));
        }
        java.util.Map<String, Long> totals = UsageStatsCalculator.computeDailyTotals(records, start, now, start, 1);
        long total = 0L;
        for (java.util.Map.Entry<String, Long> item : totals.entrySet()) {
            String pkg = item.getKey().toLowerCase(Locale.US);
            if (pkg.equals(getPackageName()) || pkg.contains("launcher") || pkg.contains("systemui") || pkg.contains("inputmethod")) continue;
            total += item.getValue();
        }
        return (int) (Math.min(Math.max(0L, now - start), total) / 60_000L);
    }

    private static String formatDuration(int minutes) {
        int safeMinutes = Math.max(0, minutes);
        int hours = safeMinutes / 60;
        int remainder = safeMinutes % 60;
        return hours > 0 ? hours + "h " + remainder + "m" : remainder + "m";
    }

    @Override
    public void onDestroy() {
        polling = false;
        handler.removeCallbacks(pollTask);
        releasePresenceWakeLock();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
