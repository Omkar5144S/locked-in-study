package app.omkar.lockedin;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import app.omkar.lockedin.nativeui.NativeMainActivity;

/**
 * Live hardware permission gate before launching LOCKED-IN.
 * Defaults to the pure native Jetpack Compose UI (NativeMainActivity), with an opt-in
 * Legacy Web View fallback (MainActivity) toggled from Settings.
 */
public class EntryGateActivity extends Activity {
    private static final String PWA_BASE_URL = "https://localhost/locked-in-study/index.html";
    private static boolean hasLaunchedThisProcess = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        boolean hasUsage = FocusMonitorService.hasUsageStatsPermission(this);
        boolean hasOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this);

        if (!hasUsage || !hasOverlay) {
            Intent onboarding = new Intent(this, OnboardingActivity.class);
            startActivity(onboarding);
        } else {
            boolean useLegacy = getSharedPreferences("lockedin_native_prefs", Context.MODE_PRIVATE)
                    .getBoolean("use_legacy_webview", false);
            Class<?> targetActivity = useLegacy ? MainActivity.class : NativeMainActivity.class;
            Intent launch = new Intent(this, targetActivity);
            if (useLegacy && !hasLaunchedThisProcess) {
                hasLaunchedThisProcess = true;
                String battery = FocusBridgeActivity.isIgnoringBatteryOptimizations(this) ? "1" : "0";
                Uri launchUri = Uri.parse(PWA_BASE_URL).buildUpon()
                        .appendQueryParameter("fg_usage", "1")
                        .appendQueryParameter("fg_overlay", "1")
                        .appendQueryParameter("fg_battery", battery)
                        .build();
                launch.setData(launchUri);
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(launch);
        }
        finish();
    }
}
