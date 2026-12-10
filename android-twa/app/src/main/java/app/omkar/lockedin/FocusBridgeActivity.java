package app.omkar.lockedin;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import java.util.Set;

/**
 * Custom URL scheme bridge (`lockedin://focus/...`) for TWA <-> Native communication.
 * Handles /start, /stop, /allowlist, /pick-apps, /sync-status, and /permissions.
 */
public class FocusBridgeActivity extends Activity {
    private static final String PWA_BASE_URL = "https://localhost/locked-in-study/index.html";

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
            int secs = 0;
            try {
                String m = uri.getQueryParameter("minutes");
                if (m != null) mins = Integer.parseInt(m);
            } catch (Exception ignored) {}
            try {
                String s = uri.getQueryParameter("seconds");
                if (s != null) secs = Integer.parseInt(s);
            } catch (Exception ignored) {}
            String allow = uri.getQueryParameter("allow");
            FocusConfigStore.startSession(this, mins, secs, allow);
            FocusMonitorService.refreshAllowlistInMemory(this);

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
        } else if ("/presence-start".equals(path)) {
            PresenceAuth.configure(this, uri.getQueryParameter("key"));
            FocusConfigStore.setPresenceTarget(
                    this,
                    uri.getQueryParameter("room"),
                    uri.getQueryParameter("peer"),
                    uri.getQueryParameter("name")
            );
            Intent svc = new Intent(this, FocusMonitorService.class);
            svc.setAction(FocusMonitorService.ACTION_START);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
        } else if ("/presence-stop".equals(path)) {
            FocusConfigStore.clearPresenceTarget(this);
            PresenceReporter.clear(this);
            Intent svc = new Intent(this, FocusMonitorService.class);
            svc.setAction(FocusMonitorService.ACTION_STOP);
            startService(svc);
        } else if ("/allowlist".equals(path)) {
            String pkgs = uri.getQueryParameter("packages");
            FocusConfigStore.setAllowlistJson(this, pkgs);
            FocusMonitorService.refreshAllowlistInMemory(this);
        } else if ("/pick-apps".equals(path)) {
            Intent picker = new Intent(this, AppPickerActivity.class);
            String selected = uri.getQueryParameter("selected");
            if (selected != null) {
                picker.putExtra(AppPickerActivity.EXTRA_SELECTED_CSV, selected);
            }
            startActivity(picker);
        } else if ("/sync-allowlist".equals(path)) {
            redirectBackWithAllowlist();
        } else if ("/sync-status".equals(path)) {
            redirectBackWithStatus();
        } else if ("/onboarding".equals(path)) {
            startActivity(new Intent(this, OnboardingActivity.class));
        } else if ("/permissions".equals(path)) {
            String target = uri.getQueryParameter("target");
            if ("usage".equals(target)) {
                openUsageAccess();
            } else if ("overlay".equals(target)) {
                openOverlaySettings();
            } else if ("notifications".equals(target)) {
                openNotificationSettings();
            } else if ("battery".equals(target)) {
                openBatteryOptimizationSettings();
            } else if (!FocusMonitorService.hasUsageStatsPermission(this)) {
                openUsageAccess();
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
                openOverlaySettings();
            } else if (!isIgnoringBatteryOptimizations(this)) {
                openBatteryOptimizationSettings();
            } else {
                redirectBackWithStatus();
            }
        }
    }

    public static boolean isIgnoringBatteryOptimizations(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
    }

    private void redirectBackWithStatus() {
        String usage = FocusMonitorService.hasUsageStatsPermission(this) ? "1" : "0";
        String overlay = (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) ? "1" : "0";
        String battery = isIgnoringBatteryOptimizations(this) ? "1" : "0";

        Uri returnUri = Uri.parse(PWA_BASE_URL).buildUpon()
                .appendQueryParameter("fg_usage", usage)
                .appendQueryParameter("fg_overlay", overlay)
                .appendQueryParameter("fg_battery", battery)
                .build();

        Intent back = new Intent(this, app.omkar.lockedin.nativeui.NativeMainActivity.class);
        back.setData(returnUri);
        back.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(back);
    }

    private void redirectBackWithAllowlist() {
        Set<String> allowlist = FocusConfigStore.getAllowlist(this);
        PackageManager pm = getPackageManager();
        StringBuilder pkgs = new StringBuilder();
        StringBuilder labels = new StringBuilder();

        for (String pkg : allowlist) {
            if (pkg == null || pkg.trim().isEmpty()) continue;
            String cleanPkg = pkg.trim();
            String label = cleanPkg;
            try {
                CharSequence seq = pm.getApplicationLabel(pm.getApplicationInfo(cleanPkg, 0));
                if (seq != null && seq.length() > 0) {
                    label = seq.toString();
                }
            } catch (Exception ignored) {}
            if (pkgs.length() > 0) {
                pkgs.append(',');
                labels.append('|');
            }
            pkgs.append(cleanPkg);
            labels.append(label.replace("|", " ").replace(",", " "));
        }

        Uri returnUri = Uri.parse(PWA_BASE_URL).buildUpon()
                .appendQueryParameter("fg_allowlist", pkgs.toString())
                .appendQueryParameter("fg_allowlist_labels", labels.toString())
                .build();

        Intent back = new Intent(this, app.omkar.lockedin.nativeui.NativeMainActivity.class);
        back.setData(returnUri);
        back.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(back);
    }

    private void openUsageAccess() {
        try {
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        } catch (Exception ignored) {}
    }

    private void openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {}
        }
    }

    private void openBatteryOptimizationSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Intent direct = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(direct);
                return;
            } catch (Exception ignored) {}
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {}
        }
    }

    private void openNotificationSettings() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                startActivity(i);
            } else {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
            }
        } catch (Exception ignored) {}
    }
}
