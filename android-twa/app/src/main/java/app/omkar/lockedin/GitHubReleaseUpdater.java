package app.omkar.lockedin;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.webkit.WebView;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Free, zero-cost startup updater using the public unauthenticated GitHub Releases API.
 * Never interrupts an active focus timer and always lets the user defer or skip a version.
 */
public final class GitHubReleaseUpdater {
    private static final String RELEASES_LATEST_URL =
            "https://api.github.com/repos/Omkar5144S/locked-in-study/releases/latest";
    private static final String PREFS = "lockedin_updater_prefs";
    private static final String KEY_LAST_CHECK_MS = "last_update_check_ms";
    private static final String KEY_SKIPPED_TAG = "skipped_version_tag";
    private static final long THROTTLE_MS = 4L * 60L * 60L * 1000L; // 4 hours minimum cold-start throttle
    private static volatile String pendingVersion = "";
    private static volatile String pendingApkUrl = "";
    private static volatile String pendingTag = "";
    private static volatile String pendingNotes = "";

    private GitHubReleaseUpdater() {}

    public static void checkForUpdates(final Activity activity, final boolean manual) {
        checkForUpdates(activity, manual, null);
    }

    public static void checkForUpdates(final Activity activity, final boolean manual, final WebView webView) {
        if (activity == null || activity.isFinishing()) return;
        if (!manual && FocusConfigStore.isFocusing(activity)) {
            return; // Never interrupt an active focus timer
        }

        final SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (!manual && (now - prefs.getLong(KEY_LAST_CHECK_MS, 0L)) < THROTTLE_MS) {
            return;
        }
        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply();

        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(RELEASES_LATEST_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "LOCKED-IN-Android-Updater");

                if (conn.getResponseCode() != 200) {
                    if (manual) showToastOnUi(activity, "Could not check for updates right now.");
                    return;
                }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }

                JSONObject json = new JSONObject(sb.toString());
                String rawTag = json.optString("tag_name", "").trim();
                String remoteVersion = rawTag.replaceFirst("^[vV]", "");
                String notes = json.optString("body", "").trim();
                if (notes.length() > 280) {
                    notes = notes.substring(0, 280).trim() + "…";
                }

                String apkUrl = "";
                JSONArray assets = json.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset == null) continue;
                        String name = asset.optString("name", "");
                        if (name.toLowerCase().endsWith(".apk")) {
                            apkUrl = asset.optString("browser_download_url", "");
                            break;
                        }
                    }
                }

                if (remoteVersion.isEmpty() || apkUrl.isEmpty()) {
                    if (manual) showToastOnUi(activity, "You're on the latest version.");
                    return;
                }

                String installedVersion = getInstalledVersionName(activity);
                if (!isNewerVersion(remoteVersion, installedVersion)) {
                    if (manual) showToastOnUi(activity, "You're already on the latest version (v" + installedVersion + ").");
                    return;
                }

                String skippedTag = prefs.getString(KEY_SKIPPED_TAG, "");
                if (!manual && rawTag.equals(skippedTag)) {
                    return;
                }

                final String finalTag = rawTag;
                final String finalVersion = remoteVersion;
                final String finalNotes = notes.isEmpty()
                        ? "Performance, reliability, and focus shield improvements."
                        : notes;
                final String finalApkUrl = apkUrl;

                pendingTag = finalTag;
                pendingVersion = finalVersion;
                pendingNotes = finalNotes;
                pendingApkUrl = finalApkUrl;

                activity.runOnUiThread(() -> {
                    if (activity.isFinishing()) return;
                    if (!manual && FocusConfigStore.isFocusing(activity)) return;
                    if (!manual && webView != null) {
                        try {
                            JSONObject detail = new JSONObject();
                            detail.put("tag", finalTag);
                            detail.put("version", finalVersion);
                            detail.put("notes", finalNotes);
                            detail.put("apkUrl", finalApkUrl);
                            dispatchJsEvent(webView, "lockedin:update-available", detail);
                        } catch (Exception ignored) {
                            showUpdateDialog(activity, prefs, finalTag, finalVersion, finalNotes, finalApkUrl, webView);
                        }
                    } else {
                        showUpdateDialog(activity, prefs, finalTag, finalVersion, finalNotes, finalApkUrl, webView);
                    }
                });
            } catch (Exception ignored) {
                if (manual) showToastOnUi(activity, "Unable to reach GitHub Releases right now.");
            } finally {
                if (conn != null) conn.disconnect();
                deleteCachedApkFiles(activity.getCacheDir());
                deleteCachedApkFiles(activity.getFilesDir());
                File downloads = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (downloads != null) deleteCachedApkFiles(downloads);
            }
        }).start();
    }

    public static void startPendingDownload(final Activity activity, final WebView webView) {
        if (activity == null || activity.isFinishing()) return;
        String ver = pendingVersion;
        String url = pendingApkUrl;
        if (ver == null || ver.isEmpty() || url == null || url.isEmpty()) {
            checkForUpdates(activity, true, webView);
            return;
        }
        startApkDownloadAndInstall(activity, ver, url, webView);
    }

    private static void showUpdateDialog(
            final Activity activity,
            final SharedPreferences prefs,
            final String rawTag,
            final String version,
            final String notes,
            final String apkUrl,
            final WebView webView
    ) {
        new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Update Available (v" + version + ")")
                .setMessage(notes + "\n\nYour study timer & data stay safe.")
                .setPositiveButton("Update Now", (d, w) -> startApkDownloadAndInstall(activity, version, apkUrl, webView))
                .setNegativeButton("Later", (d, w) -> d.dismiss())
                .setNeutralButton("Skip " + rawTag, (d, w) -> {
                    prefs.edit().putString(KEY_SKIPPED_TAG, rawTag).apply();
                    d.dismiss();
                })
                .show();
    }

    private static void startApkDownloadAndInstall(
            final Activity activity,
            final String version,
            final String apkUrl,
            final WebView webView
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                boolean canInstall = false;
                try {
                    canInstall = activity.getPackageManager().canRequestPackageInstalls();
                } catch (Throwable ignored) {
                    canInstall = false;
                }
                if (!canInstall) {
                    Toast.makeText(activity, "Allow LOCKED-IN to install app updates, then tap Update Now again.", Toast.LENGTH_LONG).show();
                    Intent perm = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + activity.getPackageName()));
                    activity.startActivity(perm);
                    return;
                }
            }

            final String fileName = "locked-in-v" + version + ".apk";
            File dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir != null) {
                File oldFile = new File(dir, fileName);
                if (oldFile.exists()) oldFile.delete();
            }

            final DownloadManager dm = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) return;

            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(apkUrl))
                    .setTitle("LOCKED-IN Study v" + version)
                    .setDescription("Downloading update...")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setMimeType("application/vnd.android.package-archive")
                    .setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, fileName);

            final long downloadId = dm.enqueue(req);
            Toast.makeText(activity, "Downloading v" + version + "...", Toast.LENGTH_SHORT).show();
            dispatchProgress(webView, version, 0, "downloading");

            final Context appCtx = activity.getApplicationContext();
            final AtomicBoolean installLaunched = new AtomicBoolean(false);
            final Handler pollHandler = new Handler(Looper.getMainLooper());

            final Runnable launchInstaller = () -> {
                if (!installLaunched.compareAndSet(false, true)) return;
                dispatchProgress(webView, version, 100, "completed");
                try {
                    File apkFile = new File(appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), fileName);
                    if (apkFile.exists()) {
                        Uri apkUri = FileProvider.getUriForFile(
                                appCtx,
                                appCtx.getPackageName() + ".fileprovider",
                                apkFile
                        );
                        Intent install = new Intent(Intent.ACTION_VIEW);
                        install.setDataAndType(apkUri, "application/vnd.android.package-archive");
                        install.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        appCtx.startActivity(install);
                    }
                } catch (Exception ignored) {}
            };

            final Runnable pollRunnable = new Runnable() {
                @Override
                public void run() {
                    if (installLaunched.get()) return;
                    DownloadManager.Query q = new DownloadManager.Query().setFilterById(downloadId);
                    try (Cursor c = dm.query(q)) {
                        if (c != null && c.moveToFirst()) {
                            int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                            long downloaded = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                            long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                            int percent = total > 0 ? (int) Math.min(99, Math.max(0, (downloaded * 100L) / total)) : 0;

                            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                launchInstaller.run();
                                return;
                            } else if (status == DownloadManager.STATUS_FAILED) {
                                dispatchProgress(webView, version, 0, "failed");
                                return;
                            } else {
                                dispatchProgress(webView, version, percent, "downloading");
                            }
                        }
                    } catch (Exception ignored) {}
                    pollHandler.postDelayed(this, 400L);
                }
            };
            pollHandler.postDelayed(pollRunnable, 400L);

            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L);
                    if (id != downloadId) return;
                    try { appCtx.unregisterReceiver(this); } catch (Exception ignored) {}

                    DownloadManager.Query q = new DownloadManager.Query().setFilterById(downloadId);
                    try (Cursor c = dm.query(q)) {
                        if (c != null && c.moveToFirst()) {
                            int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                launchInstaller.run();
                            } else if (status == DownloadManager.STATUS_FAILED) {
                                dispatchProgress(webView, version, 0, "failed");
                            }
                        }
                    } catch (Exception ignored) {}
                }
            };

            IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiverPreTiramisu(appCtx, receiver, filter);
            }
        } catch (Exception e) {
            dispatchProgress(webView, version, 0, "failed");
            Toast.makeText(activity, "Could not start update download.", Toast.LENGTH_SHORT).show();
        }
    }

    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    private static void registerReceiverPreTiramisu(Context appCtx, BroadcastReceiver receiver, IntentFilter filter) {
        appCtx.registerReceiver(receiver, filter);
    }

    private static void dispatchProgress(WebView webView, String version, int percent, String status) {
        if (webView == null) return;
        try {
            JSONObject detail = new JSONObject();
            detail.put("version", version != null ? version : "");
            detail.put("percent", percent);
            detail.put("status", status);
            dispatchJsEvent(webView, "lockedin:update-progress", detail);
        } catch (Exception ignored) {}
    }

    private static void dispatchJsEvent(final WebView webView, final String eventName, final JSONObject detail) {
        if (webView == null || eventName == null) return;
        final String js = "window.dispatchEvent(new CustomEvent(" + JSONObject.quote(eventName)
                + ",{detail:" + (detail != null ? detail.toString() : "{}") + "}));";
        webView.post(() -> webView.evaluateJavascript(js, null));
    }

    private static String getInstalledVersionName(Context ctx) {
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "0.0.0";
        } catch (Exception e) {
            return "0.0.0";
        }
    }

    static boolean isNewerVersion(String remote, String installed) {
        Semver r = parseSemver(remote);
        Semver i = parseSemver(installed);
        int count = Math.max(r.components.length, i.components.length);
        for (int k = 0; k < count; k++) {
            long rv = k < r.components.length ? r.components[k] : 0;
            long iv = k < i.components.length ? i.components[k] : 0;
            if (rv > iv) return true;
            if (rv < iv) return false;
        }
        if (r.prerelease.isEmpty() != i.prerelease.isEmpty()) return r.prerelease.isEmpty();
        if (r.prerelease.isEmpty()) return false;
        String[] rp = r.prerelease.split("\\.");
        String[] ip = i.prerelease.split("\\.");
        for (int k = 0; k < Math.max(rp.length, ip.length); k++) {
            if (k >= rp.length) return false;
            if (k >= ip.length) return true;
            boolean rn = rp[k].matches("\\d+");
            boolean in = ip[k].matches("\\d+");
            if (rn && in) {
                try {
                    int cmp = new java.math.BigInteger(rp[k]).compareTo(new java.math.BigInteger(ip[k]));
                    if (cmp != 0) return cmp > 0;
                } catch (NumberFormatException ignored) {}
            } else if (rn != in) {
                return !rn;
            } else {
                int cmp = rp[k].compareTo(ip[k]);
                if (cmp != 0) return cmp > 0;
            }
        }
        return false;
    }

    private static final class Semver {
        final long[] components;
        final String prerelease;
        Semver(long[] components, String prerelease) {
            this.components = components;
            this.prerelease = prerelease;
        }
    }

    private static Semver parseSemver(String version) {
        if (version == null) return new Semver(new long[]{0, 0, 0}, "");
        String clean = version.trim().replaceFirst("^[vV]", "");
        int build = clean.indexOf('+');
        if (build >= 0) clean = clean.substring(0, build);
        int suffix = clean.indexOf('-');
        String prerelease = suffix >= 0 ? clean.substring(suffix + 1) : "";
        if (suffix >= 0) clean = clean.substring(0, suffix);
        String[] parts = clean.split("\\.", -1);
        long[] out = new long[Math.max(3, parts.length)];
        for (int k = 0; k < parts.length; k++) {
            try {
                if (!parts[k].matches("\\d+")) break;
                out[k] = Long.parseLong(parts[k]);
            } catch (NumberFormatException ignored) { break; }
        }
        return new Semver(out, prerelease);
    }

    private static void showToastOnUi(Activity activity, String msg) {
        activity.runOnUiThread(() -> {
            if (!activity.isFinishing()) {
                Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static void deleteCachedApkFiles(File directory) {
        if (directory == null || !directory.exists()) return;
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) deleteCachedApkFiles(file);
            else if (file.getName().toLowerCase().endsWith(".apk")) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }
}
