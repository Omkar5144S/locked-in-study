package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Custom URL scheme bridge (`lockedin://focus/...`) for TWA <-> Native communication.
 * Pure Trusted Web Activity runs inside Chrome's process and cannot attach WebView.addJavascriptInterface,
 * so the PWA invokes `lockedin://focus/start`, `/stop`, `/allowlist`, or `/permissions`.
 */
public class FocusBridgeActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        handleUri(getIntent() != null ? getIntent().getData() : null);
        finish();
    }

    private void handleUri(Uri uri) {
        if (uri == null) return;
        String path = uri.getPath() != null ? uri.getPath() : "";

        if ("/start".equals(path)) {
            int mins = 25;
            try {
                String m = uri.getQueryParameter("minutes");
                if (m != null) mins = Integer.parseInt(m);
            } catch (Exception ignored) {}
            String allow = uri.getQueryParameter("allow");
            FocusConfigStore.startSession(this, mins, allow);

            Intent svc = new Intent(this, FocusMonitorService.class);
            svc.setAction(FocusMonitorService.ACTION_START);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
        } else if ("/stop".equals(path)) {
            FocusConfigStore.stopSession(this);
            Intent svc = new Intent(this, FocusMonitorService.class);
            svc.setAction(FocusMonitorService.ACTION_STOP);
            startService(svc);
        } else if ("/allowlist".equals(path)) {
            String pkgs = uri.getQueryParameter("packages");
            FocusConfigStore.setAllowlistJson(this, pkgs);
        } else if ("/permissions".equals(path)) {
            if (!FocusMonitorService.hasUsageStatsPermission(this)) {
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            }
        }
    }
}
