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
import org.json.JSONArray;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Legacy internal bridge activity (`lockedin://focus/...`).
 * Export disabled (B-01): native shortcuts/widgets target NativeMainActivity directly.
 * Dead TWA localhost return-URL helpers removed (L-06).
 */
public class FocusBridgeActivity extends Activity {
    private static final String PRESENCE_PREFS = "lockedin_presence_prefs";
    private static final String KEY_PRESENCE_API = "api_key";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        handleUri(getIntent() != null ? getIntent().getData() : null);
        finish();
    }

    void handleUri(Uri uri) {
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
            String allow = filterInstalledPackagesCsv(this, uri.getQueryParameter("allow"));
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
            // B-01: Never accept key/room/peer/name overrides from URI query parameters.
            // Require internal presence prefs to already be configured; otherwise reject.
            String apiKey = getSharedPreferences(PRESENCE_PREFS, Context.MODE_PRIVATE)
                    .getString(KEY_PRESENCE_API, "");
            if (apiKey == null || apiKey.trim().isEmpty() || !FocusConfigStore.hasPresenceTarget(this)) {
                return;
            }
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
            String validatedJson = filterInstalledPackagesJson(this, pkgs);
            FocusConfigStore.setAllowlistJson(this, validatedJson);
            FocusMonitorService.refreshAllowlistInMemory(this);
        } else if ("/pick-apps".equals(path)) {
            Intent picker = new Intent(this, AppPickerActivity.class);
            String selected = uri.getQueryParameter("selected");
            if (selected != null) {
                picker.putExtra(AppPickerActivity.EXTRA_SELECTED_CSV, selected);
            }
            startActivity(picker);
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
            }
        }
    }

    static boolean isPackageInstalled(Context ctx, String pkg) {
        if (ctx == null || pkg == null) return false;
        String clean = pkg.trim();
        if (clean.isEmpty()) return false;
        try {
            ctx.getPackageManager().getApplicationInfo(clean, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static List<String> parsePackageCandidates(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String p = arr.optString(i, "").trim();
                if (!p.isEmpty()) out.add(p);
            }
        } catch (Exception ignored) {
            for (String item : Arrays.asList(raw.split(","))) {
                String p = item.trim();
                if (!p.isEmpty()) out.add(p);
            }
        }
        return out;
    }

    static String filterInstalledPackagesJson(Context ctx, String raw) {
        JSONArray valid = new JSONArray();
        for (String pkg : parsePackageCandidates(raw)) {
            if (isPackageInstalled(ctx, pkg)) {
                valid.put(pkg);
            }
        }
        return valid.toString();
    }

    static String filterInstalledPackagesCsv(Context ctx, String raw) {
        StringBuilder sb = new StringBuilder();
        for (String pkg : parsePackageCandidates(raw)) {
            if (isPackageInstalled(ctx, pkg)) {
                if (sb.length() > 0) sb.append(',');
                sb.append(pkg);
            }
        }
        return sb.toString();
    }

    public static boolean isIgnoringBatteryOptimizations(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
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
                // Play policy safe: open standard battery optimization settings list instead of direct exemption prompt.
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
