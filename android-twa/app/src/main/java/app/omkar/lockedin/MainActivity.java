package app.omkar.lockedin;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/**
 * Standalone native Android WebView shell for LOCKED-IN Study.
 * Replaces Chrome TWA so pull-to-refresh is disabled, system bars stay dark (#0B0E14),
 * and native Focus Guard / GitHub Updater / WebRTC permissions integrate seamlessly.
 */
public class MainActivity extends Activity {
    private static final String DEFAULT_LAUNCH_URL = "https://omkar5144s.github.io/locked-in-study/";
    private static final int REQ_MEDIA_PERMS = 4001;
    private static final int REQ_FILE_CHOOSER = 4002;

    private WebView webView;
    private WebView oauthPopupWebView;
    private FrameLayout rootContainer;
    private PermissionRequest pendingWebPermissionRequest;
    private ValueCallback<Uri[]> filePathCallback;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#0B0E14"));
        w.setNavigationBarColor(Color.parseColor("#0B0E14"));

        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(Color.parseColor("#0B0E14"));

        webView = new WebView(this);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setBackgroundColor(Color.parseColor("#0B0E14"));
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

        webView.addJavascriptInterface(new LockedInNativeBridge(), "LockedInNative");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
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
                    if (host.endsWith("github.io")
                            || host.contains("accounts.google.com")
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

        String targetUrl = DEFAULT_LAUNCH_URL;
        if (getIntent() != null && getIntent().getData() != null) {
            String incoming = getIntent().getData().toString();
            if (incoming.startsWith("https://omkar5144s.github.io/")) {
                targetUrl = incoming;
            }
        }
        webView.loadUrl(targetUrl);

        // Non-blocking free GitHub Releases startup check
        GitHubReleaseUpdater.checkForUpdates(this, false);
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
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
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
        WebView.resumeTimers();
        if (webView != null) webView.onResume();
        if (oauthPopupWebView != null) oauthPopupWebView.onResume();
    }

    @Override
    protected void onStop() {
        WebView.pauseTimers();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        closeOAuthPopup();
        if (webView != null) {
            WebView.pauseTimers();
            webView.onPause();
            if (rootContainer != null) rootContainer.removeView(webView);
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private final class LockedInNativeBridge {
        @JavascriptInterface
        public String getAppVersion() {
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                JSONObject obj = new JSONObject();
                obj.put("versionName", pi.versionName != null ? pi.versionName : "1.3.0");
                long code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                        ? pi.getLongVersionCode()
                        : pi.versionCode;
                obj.put("versionCode", code);
                obj.put("packageName", getPackageName());
                return obj.toString();
            } catch (Exception e) {
                return "{\"versionName\":\"1.3.0\",\"versionCode\":4,\"packageName\":\"app.omkar.lockedin\"}";
            }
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
                intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
                intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "Optional anti-uninstall lock during active focus sessions. Automatically relaxes when your timer stops.");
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
            GitHubReleaseUpdater.checkForUpdates(MainActivity.this, true);
        }
    }
}
