package app.omkar.lockedin;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.app.usage.UsageStatsManager;
import android.app.usage.UsageEvents;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowCompat;
import androidx.webkit.WebViewAssetLoader;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Standalone native Android WebView shell for LOCKED-IN Study.
 * Serves bundled local assets from APK via WebViewAssetLoader on https://localhost/locked-in-study/index.html
 * for instant offline-first boot, zero Chrome TWA bar, dynamic theme system bars,
 * native Share/Gallery Receipt export, hardware back handling, and Focus Guard integration.
 */
public class MainActivity extends Activity {
    private static final String DEFAULT_LAUNCH_URL = "https://localhost/locked-in-study/index.html";
    private static final int REQ_MEDIA_PERMS = 4001;
    private static final int APP_ICON_CACHE_LIMIT = 96;
    private final Map<String, String> appIconCache = new LinkedHashMap<String, String>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > APP_ICON_CACHE_LIMIT;
        }
    };
    private static final int REQ_FILE_CHOOSER = 4002;

    private WebView webView;
    private WebView oauthPopupWebView;
    private FrameLayout rootContainer;
    private WebViewAssetLoader assetLoader;
    private PermissionRequest pendingWebPermissionRequest;
    private ValueCallback<Uri[]> filePathCallback;
    private long lastBackPressMs = 0L;
    private String cachedUsageJson = null;
    private int cachedUsageDays = 0;
    private long cachedUsageAtMs = 0L;
    private String cachedUsageDate = "";

    private final ExecutorService updateExecutor = Executors.newSingleThreadExecutor();
    private volatile boolean updateDownloadInFlight = false;
    private volatile String latestReleaseTag = "";
    private volatile String latestReleaseVersion = "";
    private volatile String latestReleaseApkUrl = "";
    private volatile String latestReleaseNotes = "";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        deleteCachedApkFiles(getCacheDir());
        deleteCachedApkFiles(getFilesDir());
        if (getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) != null) {
            deleteCachedApkFiles(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS));
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        applySystemBarTheme("#090d16", false);
        requestHighestRefreshRate();

        assetLoader = new WebViewAssetLoader.Builder()
                .setDomain("localhost")
                .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(Color.parseColor("#090d16"));

        webView = new WebView(this);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setBackgroundColor(Color.parseColor("#090d16"));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new LockedInNativeBridge(), "LockedInAndroid");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                injectNativeBridgeState(view);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript("(function(){document.addEventListener('contextmenu',function(e){var t=e.target;if(!t.closest('input,textarea,[contenteditable=\\\"true\\\"]'))e.preventDefault();},true);document.documentElement.style.webkitTapHighlightColor='transparent';})();", null);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request != null ? request.getUrl() : null;
                if (uri != null && "localhost".equalsIgnoreCase(uri.getHost())) {
                    String path = uri.getPath();
                    if (path == null || path.isEmpty() || "/".equals(path)
                            || "/locked-in-study".equals(path) || "/locked-in-study/".equals(path)) {
                        uri = uri.buildUpon().path("/locked-in-study/index.html").build();
                    }
                    WebResourceResponse res = assetLoader.shouldInterceptRequest(uri);
                    if (res != null) return res;
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || !request.isForMainFrame()) {
                    return false;
                }
                Uri uri = request.getUrl();
                String scheme = uri.getScheme() != null ? uri.getScheme() : "";
                if ("lockedin".equalsIgnoreCase(scheme)) {
                    Intent bridge = new Intent(MainActivity.this, FocusBridgeActivity.class);
                    bridge.setData(uri);
                    startActivity(bridge);
                    return true;
                }
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                    String host = uri.getHost() != null ? uri.getHost() : "";
                    if ("localhost".equalsIgnoreCase(host)) {
                        return false;
                    }
                    if (host.endsWith("github.io") && uri.getPath() != null && uri.getPath().startsWith("/locked-in-study")) {
                        view.loadUrl(mapToLocalUrl(uri));
                        return true;
                    }
                    if (host.contains("accounts.google.com")
                            || host.contains("firebaseapp.com")
                            || host.contains("googleapis.com")) {
                        return false;
                    }
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    return true;
                }
                return false;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> handleWebPermissionRequest(request));
            }

            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params
            ) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    startActivityForResult(intent, REQ_FILE_CHOOSER);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                oauthPopupWebView = new WebView(MainActivity.this);
                WebSettings ps = oauthPopupWebView.getSettings();
                ps.setJavaScriptEnabled(true);
                ps.setDomStorageEnabled(true);
                ps.setJavaScriptCanOpenWindowsAutomatically(true);
                CookieManager.getInstance().setAcceptThirdPartyCookies(oauthPopupWebView, true);
                oauthPopupWebView.setWebViewClient(new WebViewClient());
                oauthPopupWebView.setWebChromeClient(new WebChromeClient() {
                    @Override
                    public void onCloseWindow(WebView window) {
                        closeOAuthPopup();
                    }
                });
                rootContainer.addView(oauthPopupWebView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(oauthPopupWebView);
                resultMsg.sendToTarget();
                return true;
            }
        });

        rootContainer.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        setContentView(rootContainer);

        webView.loadUrl(resolveLaunchUrl(getIntent()));

        // Non-blocking in-app GitHub Releases startup check (3s after startup, strictly when idle).
        // Uses the streaming bridge so the UI can offer a one-tap install without DownloadManager.
        webView.postDelayed(() -> {
            if (!isFinishing() && !FocusConfigStore.isFocusing(MainActivity.this)) {
                checkLatestReleaseNative();
            }
        }, 3000L);
    }

    public static void deleteCachedApkFiles(File directory) {
        if (directory == null || !directory.exists()) return;
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) deleteCachedApkFiles(file);
            else if (file.getName().toLowerCase(java.util.Locale.US).endsWith(".apk")) {
                // Ignore best-effort cleanup failures; update checks retry this cleanup.
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
    }

    private void requestHighestRefreshRate() {
        try {
            Window window = getWindow();
            WindowManager.LayoutParams params = window.getAttributes();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.view.Display display = getWindowManager().getDefaultDisplay();
                android.view.Display.Mode best = null;
                for (android.view.Display.Mode mode : display.getSupportedModes()) {
                    if (best == null || mode.getRefreshRate() > best.getRefreshRate()) best = mode;
                }
                if (best != null) {
                    params.preferredRefreshRate = best.getRefreshRate();
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) params.preferredDisplayModeId = best.getModeId();
                }
            }
            window.setAttributes(params);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.setStatusBarContrastEnforced(false);
                window.setNavigationBarContrastEnforced(false);
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (webView != null && intent != null && intent.getData() != null) {
            webView.loadUrl(resolveLaunchUrl(intent));
        }
    }

    private String resolveLaunchUrl(Intent intent) {
        if (intent != null && intent.getData() != null) {
            Uri data = intent.getData();
            String host = data.getHost() != null ? data.getHost() : "";
            if ("localhost".equalsIgnoreCase(host) || host.endsWith("github.io")) {
                return mapToLocalUrl(data);
            }
        }
        return DEFAULT_LAUNCH_URL;
    }

    private String mapToLocalUrl(Uri uri) {
        Uri.Builder builder = Uri.parse(DEFAULT_LAUNCH_URL).buildUpon();
        if (uri.getEncodedQuery() != null) {
            builder.encodedQuery(uri.getEncodedQuery());
        }
        if (uri.getEncodedFragment() != null) {
            builder.encodedFragment(uri.getEncodedFragment());
        }
        return builder.build().toString();
    }

    private void applySystemBarTheme(String hexColor, boolean isLight) {
        runOnUiThread(() -> {
            try {
                int color = Color.parseColor(hexColor != null && !hexColor.isEmpty() ? hexColor : "#090d16");
                Window w = getWindow();
                w.setStatusBarColor(color);
                w.setNavigationBarColor(color);
                if (rootContainer != null) rootContainer.setBackgroundColor(color);
                if (webView != null) webView.setBackgroundColor(color);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowInsetsController controller = w.getInsetsController();
                    if (controller != null) {
                        int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        controller.setSystemBarsAppearance(isLight ? mask : 0, mask);
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    View decor = w.getDecorView();
                    int flags = decor.getSystemUiVisibility();
                    if (isLight) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                        }
                    } else {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                        }
                    }
                    decor.setSystemUiVisibility(flags);
                }
            } catch (Exception ignored) {}
        });
    }

    private void closeOAuthPopup() {
        if (oauthPopupWebView != null) {
            if (rootContainer != null) rootContainer.removeView(oauthPopupWebView);
            oauthPopupWebView.stopLoading();
            oauthPopupWebView.onPause();
            oauthPopupWebView.destroy();
            oauthPopupWebView = null;
        }
    }

    private void handleWebPermissionRequest(PermissionRequest request) {
        if (request == null) return;
        List<String> needed = new ArrayList<>();
        for (String res : request.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)
                    && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.CAMERA);
            }
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)
                    && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.RECORD_AUDIO);
            }
        }
        if (needed.isEmpty()) {
            request.grant(request.getResources());
        } else {
            pendingWebPermissionRequest = request;
            requestPermissions(needed.toArray(new String[0]), REQ_MEDIA_PERMS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA_PERMS && pendingWebPermissionRequest != null) {
            boolean allGranted = grantResults.length > 0;
            for (int r : grantResults) {
                if (r != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (allGranted) {
                pendingWebPermissionRequest.grant(pendingWebPermissionRequest.getResources());
            } else {
                pendingWebPermissionRequest.deny();
            }
            pendingWebPermissionRequest = null;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE_CHOOSER && filePathCallback != null) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (oauthPopupWebView != null) {
            closeOAuthPopup();
            return;
        }
        if (webView != null) {
            webView.evaluateJavascript(
                    "(function(){try{return !!(window.__lockedInHandleBackButton&&window.__lockedInHandleBackButton());}catch(e){return false;}})()",
                    value -> {
                        if ("true".equals(value)) {
                            return;
                        }
                        if (webView != null && webView.canGoBack()) {
                            webView.goBack();
                            return;
                        }
                        long now = System.currentTimeMillis();
                        if (now - lastBackPressMs < 2000L) {
                            MainActivity.super.onBackPressed();
                        } else {
                            lastBackPressMs = now;
                            Toast.makeText(MainActivity.this, "Press back again to exit LOCKED-IN", Toast.LENGTH_SHORT).show();
                        }
                    }
            );
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        if (oauthPopupWebView != null) oauthPopupWebView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.resumeTimers();
            webView.onResume();
            webView.post(() -> injectNativeBridgeState(webView));
        }
        if (oauthPopupWebView != null) oauthPopupWebView.onResume();
    }

    private JSONObject buildNativeStateJson() {
        JSONObject state = new JSONObject();
        try {
            state.put("isNativeShell", true);
            state.put("packageName", getPackageName());
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            state.put("versionName", pi.versionName != null ? pi.versionName : "1.6.8.0");
            long code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? pi.getLongVersionCode()
                    : pi.versionCode;
            state.put("versionCode", code);

            JSONObject perms = new JSONObject();
            perms.put("usageAccess", FocusMonitorService.hasUsageStatsPermission(this));
            perms.put("overlay", Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this));
            perms.put("accessibility", FocusAccessibilityService.isServiceEnabled(this));
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(this, FocusDeviceAdminReceiver.class);
            perms.put("deviceAdmin", dpm != null && dpm.isAdminActive(admin));
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            boolean notifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.N || nm == null || nm.areNotificationsEnabled();
            perms.put("notifications", notifOk);
            perms.put("battery", FocusBridgeActivity.isIgnoringBatteryOptimizations(this));
            state.put("permissions", perms);

            JSONObject shield = new JSONObject();
            shield.put("blockShorts", FocusConfigStore.isBlockShorts(this));
            shield.put("youtubeStudyOnly", FocusConfigStore.isYoutubeStudyOnly(this));
            shield.put("silentShortsAutoBack", FocusConfigStore.isSilentShortsAutoBack(this));
            shield.put("blockAdultSites", FocusConfigStore.isBlockAdultSites(this));
            state.put("shieldPrefs", shield);
        } catch (Exception ignored) {}
        return state;
    }

    private void injectNativeBridgeState(WebView view) {
        if (view == null) return;
        String json = buildNativeStateJson().toString();
        String js = "window.__LOCKEDIN_APP_CONTEXT__=true;"
                + "window.__LOCKEDIN_NATIVE_STATE__=" + json + ";"
                + "window.dispatchEvent(new CustomEvent('lockedin:native-sync',{detail:window.__LOCKEDIN_NATIVE_STATE__}));";
        view.evaluateJavascript(js, null);
    }

    private String resolveFriendlyAppName(String pkg) {
        if (pkg == null || pkg.trim().isEmpty()) return "";
        String clean = pkg.trim();
        if ("app.omkar.lockedin".equals(clean)) return "LOCKED-IN";
        if ("com.android.permissioncontroller".equals(clean)
                || "com.google.android.permissioncontroller".equals(clean)) {
            return "Permissions";
        }
        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(clean, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null && label.length() > 0) {
                return label.toString().trim();
            }
        } catch (Exception ignored) {}
        int dot = clean.lastIndexOf('.');
        String tail = dot >= 0 && dot < clean.length() - 1 ? clean.substring(dot + 1) : clean;
        return tail.isEmpty() ? clean : Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
    }

    @Override
    protected void onStop() {
        if (webView != null) webView.pauseTimers();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        closeOAuthPopup();
        updateExecutor.shutdownNow();
        if (webView != null) {
            webView.pauseTimers();
            webView.onPause();
            if (rootContainer != null) rootContainer.removeView(webView);
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    /**
     * Returns the installed version name, falling back to the release version
     * when the package manager is unavailable during early boot.
     */
    private String getAppVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName != null && !pi.versionName.trim().isEmpty()
                    ? pi.versionName.trim()
                    : "1.6.8.0";
        } catch (Exception e) {
            return "1.6.8.0";
        }
    }

    /**
     * Streams the release APK directly with HttpURLConnection, following GitHub's
     * cross-domain 301/302/307/308 redirects manually. DownloadManager is avoided
     * because it can remain STATUS_PENDING at 0% on GitHub -> objects.githubusercontent.com
     * redirects and previously caused an external-browser fallback.
     */
    private void startStreamingApkUpdate(final String apkUrl, final String versionLabel) {
        final String cleanUrl = apkUrl != null ? apkUrl.trim() : "";
        if (cleanUrl.isEmpty()) {
            dispatchUpdateError("Missing update download URL.");
            return;
        }
        if (updateDownloadInFlight) return;
        updateDownloadInFlight = true;
        final String label = versionLabel != null && !versionLabel.trim().isEmpty()
                ? versionLabel.trim()
                : "update";

        updateExecutor.execute(() -> {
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
                    conn.setRequestProperty("User-Agent", "LOCKED-IN-Android/" + getAppVersionName());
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
                File downloadsDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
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
                        if (pct >= 0 && (pct >= lastPct + 2 || pct >= 100)
                                || now - lastUiMs >= 250L) {
                            lastPct = pct;
                            lastUiMs = now;
                            dispatchUpdateProgress(pct, "downloading");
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

                dispatchUpdateProgress(100, "completed");
                launchApkInstaller(apkFile);
            } catch (Exception e) {
                dispatchUpdateError(e.getMessage() != null
                        ? e.getMessage()
                        : "Update download failed");
            } finally {
                if (partFile != null && partFile.exists()) partFile.delete();
                if (conn != null) conn.disconnect();
                updateDownloadInFlight = false;
            }
        });
    }

    private void launchApkInstaller(File apkFile) {
        try {
            Uri apkUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    apkFile
            );
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(apkUri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(install);
        } catch (Exception e) {
            dispatchUpdateError("Could not launch the APK installer: " + e.getMessage());
        }
    }

    private void dispatchUpdateProgress(final int pct, final String status) {
        final String safeStatus = (status == null ? "downloading" : status)
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", " ")
                .replace("\r", " ");
        runOnUiThread(() -> {
            if (webView != null) {
                webView.evaluateJavascript(
                        "window.onNativeUpdateProgress && window.onNativeUpdateProgress("
                                + pct + ", '" + safeStatus + "')",
                        null
                );
            }
        });
    }

    private void dispatchUpdateError(final String message) {
        final String safeMessage = (message == null ? "Update failed" : message)
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", " ")
                .replace("\r", " ");
        runOnUiThread(() -> {
            if (webView != null) {
                webView.evaluateJavascript(
                        "window.onNativeUpdateError && window.onNativeUpdateError('"
                                + safeMessage + "')",
                        null
                );
            }
        });
    }

    private void dispatchReleaseChecked(final String jsonPayload) {
        runOnUiThread(() -> {
            if (webView != null) {
                webView.evaluateJavascript(
                        "window.onNativeReleaseChecked && window.onNativeReleaseChecked("
                                + JSONObject.quote(jsonPayload) + ")",
                        null
                );
            }
        });
    }

    private void checkLatestReleaseNative() {
        updateExecutor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://api.github.com/repos/Omkar5144S/locked-in-study/releases/latest");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("User-Agent", "LOCKED-IN-Android");
                conn.setRequestProperty("Accept", "application/vnd.github+json");

                int code = conn.getResponseCode();
                if (code == 403 || code == 429) {
                    StreamingApkUpdater.ReleaseInfo fallback =
                            StreamingApkUpdater.resolveLatestReleaseViaWebRedirect(getAppVersionName());
                    latestReleaseTag = fallback.tagName;
                    latestReleaseVersion = fallback.version;
                    latestReleaseApkUrl = fallback.apkUrl;
                    latestReleaseNotes = fallback.notes;

                    JSONObject out = new JSONObject();
                    out.put("tag_name", fallback.tagName);
                    out.put("version", fallback.version);
                    out.put("body", fallback.notes);
                    out.put("apkUrl", fallback.apkUrl);
                    out.put("apk_url", fallback.apkUrl);
                    out.put("installedVersion", fallback.installedVersion);
                    dispatchReleaseChecked(out.toString());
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

                JSONObject json = new JSONObject(body.toString());
                String tag = json.optString("tag_name", "").trim();
                String version = tag.replaceFirst("^[vV]", "");
                String notes = json.optString("body", "").trim();
                if (notes.length() > 500) notes = notes.substring(0, 500).trim() + "…";

                String apkUrl = "";
                JSONArray assets = json.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset == null) continue;
                        String name = asset.optString("name", "");
                        if (name.toLowerCase(Locale.US).endsWith(".apk")) {
                            apkUrl = asset.optString("browser_download_url", "");
                            break;
                        }
                    }
                }

                latestReleaseTag = tag;
                latestReleaseVersion = version;
                latestReleaseApkUrl = apkUrl;
                latestReleaseNotes = notes;

                JSONObject out = new JSONObject();
                out.put("tag_name", tag);
                out.put("version", version);
                out.put("body", notes);
                out.put("apkUrl", apkUrl);
                out.put("apk_url", apkUrl);
                out.put("installedVersion", getAppVersionName());
                dispatchReleaseChecked(out.toString());
            } catch (Exception e) {
                try {
                    JSONObject err = new JSONObject();
                    err.put("error", "Could not check for updates: "
                            + (e.getMessage() != null ? e.getMessage() : "network error"));
                    dispatchReleaseChecked(err.toString());
                } catch (Exception ignored) {}
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private final class LockedInNativeBridge {
        @JavascriptInterface
        public String getAppIconBase64(String packageName) {
            if (packageName == null || packageName.trim().isEmpty()) return "";
            synchronized (appIconCache) {
                String cached = appIconCache.get(packageName);
                if (cached != null) return cached;
            }
            try {
                Drawable icon = getPackageManager().getApplicationIcon(packageName);
                Bitmap bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                icon.setBounds(0, 0, 64, 64);
                icon.draw(canvas);
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes);
                bitmap.recycle();
                String result = "data:image/png;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
                synchronized (appIconCache) { appIconCache.put(packageName, result); }
                return result;
            } catch (Exception ignored) {
                return "";
            }
        }
        @JavascriptInterface
        public String getAppVersion() {
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                JSONObject obj = new JSONObject();
                obj.put("versionName", pi.versionName != null ? pi.versionName : "1.6.8.0");
                long code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                        ? pi.getLongVersionCode()
                        : pi.versionCode;
                obj.put("versionCode", code);
                obj.put("packageName", getPackageName());
                return obj.toString();
            } catch (Exception e) {
                return "{\"versionName\":\"1.6.8.0\",\"versionCode\":210,\"packageName\":\"app.omkar.lockedin\"}";
            }
        }

        @JavascriptInterface
        public void haptic() {
            runOnUiThread(() -> {
                if (webView != null) {
                    webView.performHapticFeedback(
                            HapticFeedbackConstants.KEYBOARD_TAP,
                            HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                    );
                }
            });
        }

        @JavascriptInterface
        public void setSystemBarTheme(String hexColor, boolean isLight) {
            applySystemBarTheme(hexColor, isLight);
        }

        @JavascriptInterface
        public void setKeepScreenOn(boolean keepOn) {
            runOnUiThread(() -> {
                if (keepOn) {
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } else {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
        }

        @JavascriptInterface
        public boolean saveAndShareReceipt(String base64Png, String mode) {
            try {
                if (base64Png == null || base64Png.isEmpty()) return false;
                String clean = base64Png;
                int comma = clean.indexOf(',');
                if (comma >= 0) clean = clean.substring(comma + 1);
                byte[] bytes = Base64.decode(clean, Base64.DEFAULT);
                String actionMode = mode != null ? mode.trim().toLowerCase() : "both";
                String fileName = "locked-in-focus-receipt-" + System.currentTimeMillis() + ".png";

                if ("save".equals(actionMode) || "both".equals(actionMode)) {
                    saveReceiptToGallery(bytes, fileName);
                }

                if ("share".equals(actionMode) || "both".equals(actionMode)) {
                    File cacheDir = new File(getCacheDir(), "receipts");
                    if (!cacheDir.exists()) cacheDir.mkdirs();
                    File outFile = new File(cacheDir, "locked-in-focus-receipt.png");
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        fos.write(bytes);
                    }
                    Uri shareUri = FileProvider.getUriForFile(
                            MainActivity.this,
                            getPackageName() + ".fileprovider",
                            outFile
                    );
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("image/png");
                    shareIntent.putExtra(Intent.EXTRA_STREAM, shareUri);
                    shareIntent.putExtra(Intent.EXTRA_SUBJECT, "My LOCKED-IN Focus Receipt");
                    shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(shareIntent, "Share Focus Receipt"));
                }
                return true;
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Could not export Focus Receipt.", Toast.LENGTH_SHORT).show());
                return false;
            }
        }

        private void saveReceiptToGallery(byte[] bytes, String fileName) throws Exception {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/LOCKED-IN");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);

                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) throw new IOException("Could not create Focus Receipt media entry");
                try {
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                        if (os == null) throw new IOException("Could not open Focus Receipt output stream");
                        os.write(bytes);
                    }
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, values, null, null);
                } catch (Exception e) {
                    try { getContentResolver().delete(uri, null, null); } catch (Exception ignored) {}
                    throw e;
                }
            } else {
                File dir = new File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "LOCKED-IN");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, fileName);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(bytes);
                }
                MediaScannerConnection.scanFile(MainActivity.this, new String[]{out.getAbsolutePath()}, new String[]{"image/png"}, null);
            }
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "Focus Receipt saved to Pictures/LOCKED-IN!", Toast.LENGTH_SHORT).show());
        }

        @JavascriptInterface
        public void syncFocusState(
                boolean isFocusing,
                int remainingSeconds,
                String allowedAppsJson,
                String allowedChannelsJson,
                boolean blockShorts,
                boolean blockAdultSites
        ) {
            setKeepScreenOn(isFocusing);
            FocusConfigStore.syncFocusState(
                    MainActivity.this,
                    isFocusing,
                    remainingSeconds,
                    allowedAppsJson,
                    allowedChannelsJson,
                    blockShorts,
                    blockAdultSites
            );
            FocusMonitorService.refreshAllowlistInMemory(MainActivity.this);

            Intent svc = new Intent(MainActivity.this, FocusMonitorService.class);
            svc.setAction(isFocusing ? FocusMonitorService.ACTION_START : FocusMonitorService.ACTION_STOP);
            if (isFocusing && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
        }

        @JavascriptInterface
        public void setYoutubeStudyOnly(boolean enabled) {
            FocusConfigStore.setYoutubeStudyOnly(MainActivity.this, enabled);
        }

        @JavascriptInterface
        public void setBlockShorts(boolean enabled) {
            FocusConfigStore.setBlockShorts(MainActivity.this, enabled);
        }

        @JavascriptInterface
        public void setSilentShortsAutoBack(boolean enabled) {
            FocusConfigStore.setSilentShortsAutoBack(MainActivity.this, enabled);
        }

        @JavascriptInterface
        public void setAllowedChannels(String allowedChannelsJson) {
            FocusConfigStore.setAllowedChannelsJson(MainActivity.this, allowedChannelsJson);
        }

        @JavascriptInterface
        public String getPermissionStatuses() {
            try {
                JSONObject obj = new JSONObject();
                obj.put("usageAccess", FocusMonitorService.hasUsageStatsPermission(MainActivity.this));
                obj.put("overlay", Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(MainActivity.this));
                obj.put("accessibility", FocusAccessibilityService.isServiceEnabled(MainActivity.this));

                DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName admin = new ComponentName(MainActivity.this, FocusDeviceAdminReceiver.class);
                obj.put("deviceAdmin", dpm != null && dpm.isAdminActive(admin));

                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                boolean notifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.N || nm == null || nm.areNotificationsEnabled();
                obj.put("notifications", notifOk);
                obj.put("battery", FocusBridgeActivity.isIgnoringBatteryOptimizations(MainActivity.this));
                return obj.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void openSystemSettings(String screen) {
            String target = screen != null ? screen.trim().toLowerCase() : "";
            Intent intent = null;
            if ("accessibility".equals(target)) {
                intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            } else if ("usage".equals(target)) {
                intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            } else if ("overlay".equals(target)) {
                intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
            } else if ("device_admin".equals(target)) {
                ComponentName admin = new ComponentName(MainActivity.this, FocusDeviceAdminReceiver.class);
                DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
                if (dpm != null && dpm.isAdminActive(admin)) {
                    intent = new Intent("android.settings.DEVICE_ADMIN_SETTINGS");
                } else {
                    intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                    intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
                    intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            "Optional anti-uninstall lock during active focus sessions. Automatically relaxes when your timer stops.");
                }
            } else if ("private_dns".equals(target)) {
                intent = new Intent(Settings.ACTION_WIRELESS_SETTINGS);
            } else if ("notifications".equals(target)) {
                intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            } else {
                intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
            }
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception ignored) {
                startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        }

        @JavascriptInterface
        public void checkForAppUpdate() {
            checkLatestReleaseNative();
        }

        @JavascriptInterface
        public void checkLatestReleaseNative() {
            MainActivity.this.checkLatestReleaseNative();
        }

        @JavascriptInterface
        public void startAppUpdateDownload() {
            String url = latestReleaseApkUrl;
            if (url == null || url.isEmpty()) {
                checkLatestReleaseNative();
                return;
            }
            downloadAndInstallUpdate(url, latestReleaseVersion);
        }

        @JavascriptInterface
        public void downloadAndInstallUpdate(String apkUrl, String versionLabel) {
            final String requestedUrl = apkUrl;
            final String requestedVersion = versionLabel;
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        && !getPackageManager().canRequestPackageInstalls()) {
                    dispatchUpdateError("Allow LOCKED-IN to install app updates, then tap Install Now again.");
                    try {
                        Intent permission = new Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName())
                        );
                        permission.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(permission);
                    } catch (Exception ignored) {}
                    return;
                }
                startStreamingApkUpdate(requestedUrl, requestedVersion);
            });
        }

        @JavascriptInterface
        public String getAppLabel(String packageName) {
            return resolveFriendlyAppName(packageName);
        }

        @JavascriptInterface
        public String getAppLabelsJson(String packagesJson) {
            JSONObject out = new JSONObject();
            try {
                JSONArray arr = new JSONArray(packagesJson != null ? packagesJson : "[]");
                for (int i = 0; i < arr.length(); i++) {
                    String pkg = arr.optString(i, "").trim();
                    if (!pkg.isEmpty()) {
                        out.put(pkg, resolveFriendlyAppName(pkg));
                    }
                }
            } catch (Exception ignored) {}
            return out.toString();
        }

        @JavascriptInterface
        public String getDailyUsageStats(int days) {
            final long requestNow = System.currentTimeMillis();
            final int requestedDays = Math.max(1, Math.min(7, days));
            final String requestDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(requestNow));
            if (cachedUsageJson != null && cachedUsageDays == requestedDays
                    && requestDate.equals(cachedUsageDate) && requestNow - cachedUsageAtMs < 45000L) return cachedUsageJson;
            JSONObject result = new JSONObject();
            boolean granted = FocusMonitorService.hasUsageStatsPermission(MainActivity.this);
            try {
                result.put("granted", granted);
                result.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
                JSONArray appsArr = new JSONArray();
                if (!granted) {
                    result.put("totalMinutes", 0);
                    result.put("apps", appsArr);
                    return result.toString();
                }

                UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
                if (usm == null) {
                    result.put("totalMinutes", 0);
                    result.put("apps", appsArr);
                    return result.toString();
                }

                Calendar dayStart = Calendar.getInstance();
                dayStart.set(Calendar.HOUR_OF_DAY, 0);
                dayStart.set(Calendar.MINUTE, 0);
                dayStart.set(Calendar.SECOND, 0);
                dayStart.set(Calendar.MILLISECOND, 0);
                long todayStartMs = dayStart.getTimeInMillis();
                int spanDays = requestedDays;
                if (spanDays > 1) dayStart.add(Calendar.DAY_OF_YEAR, -(spanDays - 1));
                long startMs = dayStart.getTimeInMillis();
                long endMs = System.currentTimeMillis();
                long elapsedRange = Math.max(0L, endMs - startMs);
                long queryStartMs = UsageStatsCalculator.lookbackStartMs(startMs);
                UsageEvents events = usm.queryEvents(queryStartMs, endMs);
                List<UsageStatsCalculator.UsageEventRecord> records = new ArrayList<>();
                if (events != null) {
                    UsageEvents.Event event = new UsageEvents.Event();
                    while (events.hasNextEvent()) {
                        events.getNextEvent(event);
                        String pkg = event.getPackageName();
                        if (pkg == null) continue;
                        int type = event.getEventType();
                        boolean resumed = type == UsageEvents.Event.MOVE_TO_FOREGROUND
                                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && type == UsageEvents.Event.ACTIVITY_RESUMED);
                        boolean paused = type == UsageEvents.Event.MOVE_TO_BACKGROUND
                                || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && type == UsageEvents.Event.ACTIVITY_PAUSED);
                        if (resumed) {
                            records.add(new UsageStatsCalculator.UsageEventRecord(
                                    pkg, UsageStatsCalculator.EVENT_RESUMED, event.getTimeStamp()));
                        } else if (paused) {
                            records.add(new UsageStatsCalculator.UsageEventRecord(
                                    pkg, UsageStatsCalculator.EVENT_PAUSED, event.getTimeStamp()));
                        }
                    }
                }
                Map<String, Long> totals = UsageStatsCalculator.computeDailyTotals(
                        records, startMs, endMs, todayStartMs, spanDays);
                long twentyFourHours = 24L * 60L * 60L * 1000L;
                long overallCap = Math.min(elapsedRange, spanDays * twentyFourHours);

                List<Map.Entry<String, Long>> sorted = new ArrayList<>(totals.entrySet());
                Collections.sort(sorted, (a, b) -> Long.compare(b.getValue(), a.getValue()));

                int totalMins = 0;
                long summedMs = 0L;
                int limit = Math.min(sorted.size(), 25);
                for (int i = 0; i < limit; i++) {
                    Map.Entry<String, Long> entry = sorted.get(i);
                    String pkg = entry.getKey();
                    int mins = (int) Math.round(entry.getValue() / 60000.0);
                    if (mins <= 0) continue;
                    summedMs += entry.getValue();
                    JSONObject item = new JSONObject();
                    item.put("packageName", pkg);
                    item.put("appName", resolveFriendlyAppName(pkg));
                    item.put("minutes", mins);
                    appsArr.put(item);
                }
                totalMins = (int) Math.min(overallCap, summedMs) / 60000;
                result.put("totalMinutes", totalMins);
                result.put("apps", appsArr);
            } catch (Exception e) {
                try {
                    result.put("granted", granted);
                    result.put("totalMinutes", 0);
                    result.put("apps", new JSONArray());
                } catch (Exception ignored) {}
            }
            String output = result.toString();
            if (granted) {
                cachedUsageJson = output;
                cachedUsageDays = requestedDays;
                cachedUsageAtMs = requestNow;
                cachedUsageDate = requestDate;
            }
            return output;
        }
    }
}
