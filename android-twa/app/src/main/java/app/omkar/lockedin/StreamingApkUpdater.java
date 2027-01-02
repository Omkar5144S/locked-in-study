package app.omkar.lockedin;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Shared GitHub Releases checker and streaming 0% -> 100% FileProvider APK installer.
 * Used by NativeMainActivity.
 */
public final class StreamingApkUpdater {
    public static final String R2_MANIFEST_URL =
            "https://github.com/Omkar5144S/locked-in-study/releases/latest/download/latest.json";
    public static final String RELEASES_LATEST_URL =
            "https://api.github.com/repos/Omkar5144S/locked-in-study/releases/latest";
    public static final String RELEASES_LIST_URL =
            "https://api.github.com/repos/Omkar5144S/locked-in-study/releases?per_page=5";
    public static final String RELEASES_WEB_LATEST_URL =
            "https://github.com/Omkar5144S/locked-in-study/releases/latest";
    public static final String RELEASES_DOWNLOAD_BASE =
            "https://github.com/Omkar5144S/locked-in-study/releases/latest/download/";
    private static final Pattern RELEASE_TAG_PATTERN =
            Pattern.compile("/releases/tag/(v?[0-9]+(?:\\.[0-9]+)+)", Pattern.CASE_INSENSITIVE);

    public static final class ReleaseInfo {
        public final String tagName;
        public final String version;
        public final String notes;
        public final String apkUrl;
        public final String installedVersion;
        public final String sha256;

        public ReleaseInfo(String tagName, String version, String notes, String apkUrl, String installedVersion) {
            this(tagName, version, notes, apkUrl, installedVersion, "");
        }

        public ReleaseInfo(String tagName, String version, String notes, String apkUrl, String installedVersion, String sha256) {
            this.tagName = tagName;
            this.version = version;
            this.notes = notes;
            this.apkUrl = apkUrl;
            this.installedVersion = installedVersion;
            this.sha256 = sha256 != null ? sha256 : "";
        }
    }

    public interface ReleaseCheckCallback {
        void onResult(ReleaseInfo info);
        void onError(String message);
    }

    public interface DownloadCallback {
        void onProgress(int percent, String status);
        void onError(String message);
        default void onPermissionRequired() {
            onError("Allow \"Install unknown apps\" for LOCKED-IN in Settings, then try again.");
        }
        default void onSignatureMismatch(String releasePageUrl) {
            onError("Downloaded APK doesn't match installed signature — grab it from GitHub manually: " + releasePageUrl);
        }
    }

    public enum OemType {
        STOCK,
        MIUI,
        VIVO,
        IQOO
    }

    public static OemType resolveOemType() {
        return resolveOemType(Build.MANUFACTURER, Build.BRAND);
    }

    public static OemType resolveOemType(String manufacturer, String brand) {
        String m = manufacturer != null ? manufacturer.toLowerCase(Locale.US) : "";
        String b = brand != null ? brand.toLowerCase(Locale.US) : "";
        if (m.contains("iqoo") || b.contains("iqoo")) return OemType.IQOO;
        if (m.contains("vivo") || b.contains("vivo")) return OemType.VIVO;
        if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")
                || b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")) {
            return OemType.MIUI;
        }
        return OemType.STOCK;
    }

    public static boolean canInstallPackages(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        try {
            return context.getPackageManager().canRequestPackageInstalls();
        } catch (Throwable e) {
            return false;
        }
    }

    /** Returns the most recently downloaded update APK on disk, or null if absent/empty. */
    public static File getLastDownloadedApk(Context context) {
        if (context == null) return null;
        try {
            File downloadsDir = context.getApplicationContext()
                    .getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (downloadsDir == null) return null;
            File apkFile = new File(downloadsDir, "lockedin-update.apk");
            return (apkFile.exists() && apkFile.isFile() && apkFile.length() > 0L) ? apkFile : null;
        } catch (Throwable e) {
            return null;
        }
    }

    public static Intent buildUnknownAppSourcesIntent(Context context) {
        Intent intent = new Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.getPackageName())
        );
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

    public static boolean isSignatureMismatchError(String message) {
        if (message == null || message.isEmpty()) return false;
        String lower = message.toLowerCase(Locale.US);
        return lower.contains("install_failed_update_incompatible")
                || lower.contains("signatures do not match")
                || lower.contains("signature mismatch")
                || lower.contains("install_parse_failed_inconsistent_certificates");
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final AtomicBoolean DOWNLOAD_IN_FLIGHT = new AtomicBoolean(false);
    private static volatile String lastManifestApkUrl = "";
    private static volatile String lastManifestSha256 = "";

    private StreamingApkUpdater() {}

    public static String getInstalledVersionName(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.8.0";
        } catch (Exception e) {
            return "1.8.0";
        }
    }

    public static boolean isNewerVersion(String remote, String local) {
        if (remote == null || remote.isEmpty()) return false;
        if (local == null || local.isEmpty()) return true;
        String[] rParts = remote.replaceFirst("^[vV]", "").split("\\.");
        String[] lParts = local.replaceFirst("^[vV]", "").split("\\.");
        int len = Math.max(rParts.length, lParts.length);
        for (int i = 0; i < len; i++) {
            int r = i < rParts.length ? parseIntSafe(rParts[i]) : 0;
            int l = i < lParts.length ? parseIntSafe(lParts[i]) : 0;
            if (r > l) return true;
            if (r < l) return false;
        }
        return false;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    public static void checkLatestRelease(final Context context, final ReleaseCheckCallback callback) {
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            String installedVersion = getInstalledVersionName(appCtx);
            if (isConfiguredManifestUrl(R2_MANIFEST_URL)) {
                try {
                    ReleaseInfo manifestInfo = fetchLatestManifest(R2_MANIFEST_URL, installedVersion);
                    if (manifestInfo != null && !manifestInfo.apkUrl.isEmpty()) {
                        lastManifestApkUrl = manifestInfo.apkUrl;
                        lastManifestSha256 = manifestInfo.sha256;
                        callback.onResult(manifestInfo);
                        return;
                    }
                } catch (Exception ignored) {
                    // Fall back to GitHub Releases only if manifest fetch fails.
                }
            }

            HttpURLConnection conn = null;
            try {
                URL url = new URL(RELEASES_LIST_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("User-Agent", "LOCKED-IN-Android");
                conn.setRequestProperty("Accept", "application/vnd.github+json");

                int code = conn.getResponseCode();
                if (code == 403 || code == 429) {
                    ReleaseInfo fallback = resolveLatestReleaseViaWebRedirect(getInstalledVersionName(appCtx));
                    callback.onResult(fallback);
                    return;
                }
                if (code != 200) {
                    throw new IOException("GitHub API returned HTTP " + code);
                }

                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }

                JSONArray releases = new JSONArray(body.toString());
                String tag = "";
                String version = "";
                String notes = "";
                String apkUrl = "";
                for (int r = 0; r < releases.length(); r++) {
                    JSONObject rel = releases.optJSONObject(r);
                    if (rel == null || rel.optBoolean("draft", false)) continue;
                    String candidateApk = "";
                    JSONArray assets = rel.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject asset = assets.optJSONObject(i);
                            if (asset == null) continue;
                            String name = asset.optString("name", "");
                            if (name.toLowerCase(Locale.US).endsWith(".apk")) {
                                candidateApk = asset.optString("browser_download_url", "");
                                break;
                            }
                        }
                    }
                    if (!candidateApk.isEmpty()) {
                        tag = rel.optString("tag_name", "").trim();
                        version = tag.replaceFirst("^[vV]", "");
                        notes = rel.optString("body", "").trim();
                        if (notes.length() > 500) notes = notes.substring(0, 500).trim() + "…";
                        apkUrl = candidateApk;
                        break;
                    }
                }

                callback.onResult(new ReleaseInfo(
                        tag,
                        version,
                        notes,
                        apkUrl,
                        getInstalledVersionName(appCtx)
                ));
            } catch (Exception e) {
                callback.onError("Could not check for updates: "
                        + (e.getMessage() != null ? e.getMessage() : "network error"));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    /**
     * Parses a GitHub web redirect Location or release page URL containing /releases/tag/v...
     * into a rate-limit-free ReleaseInfo pointing to releases/latest/download/locked-in-&lt;version&gt;.apk.
     */
    public static ReleaseInfo parseRedirectLocationToReleaseInfo(String locationOrBody, String installedVersion) {
        if (locationOrBody == null || locationOrBody.isEmpty()) return null;
        Matcher m = RELEASE_TAG_PATTERN.matcher(locationOrBody);
        if (!m.find()) return null;
        String rawTag = m.group(1);
        if (rawTag == null || rawTag.isEmpty()) return null;
        String tag = rawTag.startsWith("v") || rawTag.startsWith("V") ? rawTag : ("v" + rawTag);
        String version = tag.replaceFirst("^[vV]", "");
        String apkUrl = RELEASES_DOWNLOAD_BASE + "locked-in-" + version + ".apk";
        return new ReleaseInfo(
                tag,
                version,
                "Latest GitHub Release (rate-limit-free mirror)",
                apkUrl,
                installedVersion != null ? installedVersion : "1.6.9.0"
        );
    }

    /**
     * Zero-rate-limit fallback when api.github.com returns HTTP 403 or 429 on shared carrier IPs.
     * Resolves https://github.com/Omkar5144S/locked-in-study/releases/latest via HTTP redirect Location header
     * or HTML release tag link without consuming REST API quota.
     */
    public static ReleaseInfo resolveLatestReleaseViaWebRedirect(String installedVersion) throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(RELEASES_WEB_LATEST_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", "LOCKED-IN-Android");
            conn.setRequestProperty("Accept", "text/html,application/xhtml+xml");

            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String location = conn.getHeaderField("Location");
                ReleaseInfo parsed = parseRedirectLocationToReleaseInfo(location, installedVersion);
                if (parsed != null) return parsed;
            }
            if (code == 200) {
                ReleaseInfo fromFinalUrl = parseRedirectLocationToReleaseInfo(conn.getURL().toString(), installedVersion);
                if (fromFinalUrl != null) return fromFinalUrl;
                StringBuilder html = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null && html.length() < 65536) {
                        html.append(line);
                    }
                }
                ReleaseInfo fromHtml = parseRedirectLocationToReleaseInfo(html.toString(), installedVersion);
                if (fromHtml != null) return fromHtml;
            }
            throw new IOException("GitHub web release redirect returned HTTP " + code);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean isConfiguredManifestUrl(String url) {
        return url != null && url.startsWith("https://") && !url.contains("<r2-public-host>");
    }

    public static ReleaseInfo parseLatestManifestJson(String jsonBody, String installedVersion) throws Exception {
        if (jsonBody == null || jsonBody.trim().isEmpty()) return null;
        JSONObject obj = new JSONObject(jsonBody);
        String version = obj.optString("version", "").trim().replaceFirst("^[vV]", "");
        String url = obj.optString("url", "").trim();
        String sha256 = obj.optString("sha256", "").trim().toLowerCase(Locale.US);
        String notes = obj.optString("notes", "").trim();
        if (notes.length() > 500) notes = notes.substring(0, 500).trim() + "…";
        if (version.isEmpty() || url.isEmpty()) return null;
        return new ReleaseInfo("v" + version, version, notes, url, installedVersion, sha256);
    }

    private static ReleaseInfo fetchLatestManifest(String manifestUrl, String installedVersion) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(manifestUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setRequestProperty("User-Agent", "LOCKED-IN-Android");
            conn.setRequestProperty("Accept", "application/json");
            if (conn.getResponseCode() != 200) {
                throw new IOException("Manifest HTTP " + conn.getResponseCode());
            }
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }
            return parseLatestManifestJson(body.toString(), installedVersion);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static void downloadAndInstall(
            final Context context,
            final String apkUrl,
            final DownloadCallback callback
    ) {
        String expectedSha = (apkUrl != null && apkUrl.trim().equals(lastManifestApkUrl)) ? lastManifestSha256 : "";
        downloadAndInstall(context, apkUrl, expectedSha, callback);
    }

    public static void downloadAndInstall(
            final Context context,
            final String apkUrl,
            final String expectedSha256,
            final DownloadCallback callback
    ) {
        final String cleanUrl = apkUrl != null ? apkUrl.trim() : "";
        if (cleanUrl.isEmpty()) {
            callback.onError("Missing update download URL.");
            return;
        }
        if (!DOWNLOAD_IN_FLIGHT.compareAndSet(false, true)) return;

        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            File partFile = null;
            try {
                String currentUrl = cleanUrl;
                int redirects = 0;
                while (true) {
                    URL url = new URL(currentUrl);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setInstanceFollowRedirects(false);
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(30000);
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("User-Agent", "LOCKED-IN-Android/" + getInstalledVersionName(appCtx));
                    conn.setRequestProperty("Accept", "application/octet-stream");

                    int code = conn.getResponseCode();
                    if (code == 301 || code == 302 || code == 307 || code == 308) {
                        String location = conn.getHeaderField("Location");
                        conn.disconnect();
                        conn = null;
                        if (location == null || location.trim().isEmpty()) {
                            throw new IOException("Redirect missing Location header");
                        }
                        if (++redirects > 5) {
                            throw new IOException("Too many redirects");
                        }
                        currentUrl = new URL(url, location).toString();
                        continue;
                    }
                    if (code < 200 || code >= 300) {
                        throw new IOException("Download failed with HTTP " + code);
                    }
                    break;
                }

                long totalBytes = conn.getContentLengthLong();
                File downloadsDir = appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (downloadsDir == null) {
                    throw new IOException("Downloads directory is unavailable");
                }
                if (!downloadsDir.exists() && !downloadsDir.mkdirs()) {
                    throw new IOException("Could not create Downloads directory");
                }

                File apkFile = new File(downloadsDir, "lockedin-update.apk");
                partFile = new File(downloadsDir, "lockedin-update.apk.part");
                if (partFile.exists()) partFile.delete();

                long downloaded = 0L;
                long lastUiMs = 0L;
                int lastPct = -2;
                byte[] buffer = new byte[8192];
                try (InputStream in = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream out = new FileOutputStream(partFile)) {
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                        downloaded += read;
                        int pct = (totalBytes > 0)
                                ? (int) ((downloaded * 100L) / totalBytes)
                                : -1;
                        long now = System.currentTimeMillis();
                        if ((pct >= 0 && (pct >= lastPct + 2 || pct >= 100))
                                || now - lastUiMs >= 250L) {
                            lastPct = pct;
                            lastUiMs = now;
                            callback.onProgress(pct, "downloading");
                        }
                    }
                    out.flush();
                }

                if (apkFile.exists() && !apkFile.delete()) {
                    throw new IOException("Could not replace previous update file");
                }
                if (!partFile.renameTo(apkFile)) {
                    throw new IOException("Could not finalize downloaded APK");
                }
                partFile = null;

                if (expectedSha256 != null && !expectedSha256.trim().isEmpty()) {
                    if (!verifyFileSha256(apkFile, expectedSha256.trim())) {
                        //noinspection ResultOfMethodCallIgnored
                        apkFile.delete();
                        throw new IOException("APK checksum verification failed");
                    }
                }

                callback.onProgress(100, "completed");
                launchApkInstaller(appCtx, apkFile, callback);
            } catch (Exception e) {
                callback.onError(e.getMessage() != null ? e.getMessage() : "Update download failed");
            } finally {
                if (partFile != null && partFile.exists()) partFile.delete();
                if (conn != null) conn.disconnect();
                DOWNLOAD_IN_FLIGHT.set(false);
            }
        });
    }

    public static boolean launchApkInstaller(Context context, File apkFile, DownloadCallback callback) {
        if (context == null || apkFile == null || !apkFile.exists()) {
            if (callback != null) callback.onError("Downloaded update APK not found.");
            return false;
        }
        if (!canInstallPackages(context)) {
            if (callback != null) callback.onPermissionRequired();
            return false;
        }
        try {
            Uri apkUri = FileProvider.getUriForFile(
                    context,
                    context.getPackageName() + ".fileprovider",
                    apkFile
            );
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(apkUri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(install);
            return true;
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            if (callback != null) {
                if (isSignatureMismatchError(msg)) {
                    callback.onSignatureMismatch(RELEASES_WEB_LATEST_URL);
                } else {
                    callback.onError("Could not launch the APK installer: " + msg);
                }
            }
            return false;
        }
    }

    private static boolean verifyFileSha256(File file, String expectedHex) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buf = new byte[8192];
        try (FileInputStream fis = new FileInputStream(file)) {
            int n;
            while ((n = fis.read(buf)) != -1) {
                digest.update(buf, 0, n);
            }
        }
        byte[] hash = digest.digest();
        StringBuilder hex = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            hex.append(String.format(Locale.US, "%02x", b & 0xff));
        }
        return hex.toString().equalsIgnoreCase(expectedHex);
    }
}
