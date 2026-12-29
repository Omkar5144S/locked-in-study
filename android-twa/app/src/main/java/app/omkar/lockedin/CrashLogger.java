package app.omkar.lockedin;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Pattern;

import androidx.core.content.FileProvider;

/**
 * Minimal, zero-cost, offline-first crash logger.
 * Writes uncaught exceptions to filesDir/crash/ and retains the last 20 logs.
 * Never uploads anything automatically.
 */
public final class CrashLogger {
    private static final String CRASH_DIR = "crash";
    private static final int MAX_CRASH_FILES = 20;
    private static final Pattern BEARER_PATTERN = Pattern.compile("Bearer\\s+[A-Za-z0-9._-]+");
    private static final Pattern GOOGLE_API_KEY_PATTERN = Pattern.compile("AIza[A-Za-z0-9_-]{20,}");
    private static final Pattern JWT_PATTERN = Pattern.compile("eyJ[A-Za-z0-9._-]{50,}");
    private static final Pattern QUERY_SECRET_PATTERN = Pattern.compile("([?&](?:api_key|access_token|key|token)=)[^&\\s#\"']+", Pattern.CASE_INSENSITIVE);

    private CrashLogger() {}

    /** Strips bearer tokens, Google API keys, JWTs, and secret query params before persisting crash logs. */
    public static String sanitize(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String out = BEARER_PATTERN.matcher(raw).replaceAll("Bearer [REDACTED]");
        out = GOOGLE_API_KEY_PATTERN.matcher(out).replaceAll("[REDACTED]");
        out = JWT_PATTERN.matcher(out).replaceAll("[REDACTED]");
        out = QUERY_SECRET_PATTERN.matcher(out).replaceAll("$1[REDACTED]");
        return out;
    }

    public static void install(Context context) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                writeCrashLog(appCtx, thread, throwable);
            } catch (Throwable ignored) {
                // Never throw from inside an uncaught exception handler.
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable);
            } else {
                Process.killProcess(Process.myPid());
                System.exit(10);
            }
        });
    }

    public static File getCrashDir(Context context) {
        return new File(context.getFilesDir(), CRASH_DIR);
    }

    public static File getLatestCrashFile(Context context) {
        if (context == null) return null;
        File dir = getCrashDir(context);
        if (!dir.exists() || !dir.isDirectory()) return null;
        File[] files = dir.listFiles((d, name) -> name.endsWith(".txt"));
        if (files == null || files.length == 0) return null;
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return files[0];
    }

    public static String getLastCrashDateWithinDays(Context context, int days) {
        File latest = getLatestCrashFile(context);
        if (latest == null) return null;
        long ageMs = System.currentTimeMillis() - latest.lastModified();
        long maxAgeMs = days * 24L * 60L * 60L * 1000L;
        if (ageMs < 0 || ageMs > maxAgeMs) return null;
        return new SimpleDateFormat("MMM d, yyyy HH:mm", Locale.US).format(new Date(latest.lastModified()));
    }

    /** Shares the newest local crash log. Never uploads. Returns false when none exists or the chooser fails. */
    public static boolean shareLatestCrash(Context context) {
        if (context == null) return false;
        File latest = getLatestCrashFile(context);
        if (latest == null) return false;
        try {
            Uri uri = FileProvider.getUriForFile(
                context,
                context.getPackageName() + ".fileprovider",
                latest
            );
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.profile_crash_subject));
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(
                Intent.createChooser(share, context.getString(R.string.profile_share_crash_log))
            );
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void writeCrashLog(Context context, Thread thread, Throwable throwable) {
        File dir = getCrashDir(context);
        if (!dir.exists() && !dir.mkdirs()) return;

        long now = System.currentTimeMillis();
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(new Date(now));
        File outFile = new File(dir, "crash-" + stamp + ".txt");

        String versionName = "unknown";
        long versionCode = -1L;
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (pi.versionName != null) versionName = pi.versionName;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                versionCode = pi.getLongVersionCode();
            } else {
                versionCode = pi.versionCode;
            }
        } catch (Throwable ignored) {}

        String freeRam = "unknown";
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                long availMb = mi.availMem / (1024L * 1024L);
                long totalMb = mi.totalMem / (1024L * 1024L);
                freeRam = availMb + " MB free / " + totalMb + " MB total (lowMemory=" + mi.lowMemory + ")";
            }
        } catch (Throwable ignored) {}

        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        if (throwable != null) {
            throwable.printStackTrace(pw);
        }
        pw.flush();

        StringBuilder report = new StringBuilder();
        report.append("LOCKED-IN Study Crash Report\n");
        report.append("Time: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date(now))).append('\n');
        report.append("App Version: ").append(versionName).append(" (").append(versionCode).append(")\n");
        report.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append(" (Android ").append(Build.VERSION.RELEASE).append(", SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        report.append("Memory: ").append(freeRam).append('\n');
        report.append("Thread: ").append(thread != null ? thread.getName() : "unknown").append("\n\n");
        report.append(sw);

        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(sanitize(report.toString()).getBytes(StandardCharsets.UTF_8));
            fos.getFD().sync();
        } catch (Throwable ignored) {}

        pruneOldLogs(dir);
    }

    private static void pruneOldLogs(File dir) {
        File[] files = dir.listFiles((d, name) -> name.endsWith(".txt"));
        if (files == null || files.length <= MAX_CRASH_FILES) return;
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = MAX_CRASH_FILES; i < files.length; i++) {
            //noinspection ResultOfMethodCallIgnored
            files[i].delete();
        }
    }
}
