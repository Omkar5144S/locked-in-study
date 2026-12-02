package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Live hardware permission gate before launching the main TWA.
 * Always checks real device permissions on launch (never relies on stale web localStorage).
 */
public class EntryGateActivity extends Activity {
    private static final String PWA_BASE_URL = "https://omkar5144s.github.io/locked-in-study/";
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
            Intent twa = new Intent(this, LauncherActivity.class);
            if (!hasLaunchedThisProcess) {
                hasLaunchedThisProcess = true;
                String battery = FocusBridgeActivity.isIgnoringBatteryOptimizations(this) ? "1" : "0";
                Uri launchUri = Uri.parse(PWA_BASE_URL).buildUpon()
                        .appendQueryParameter("fg_usage", "1")
                        .appendQueryParameter("fg_overlay", "1")
                        .appendQueryParameter("fg_battery", battery)
                        .build();
                twa.setData(launchUri);
            }
            twa.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(twa);
        }
        finish();
    }
}
