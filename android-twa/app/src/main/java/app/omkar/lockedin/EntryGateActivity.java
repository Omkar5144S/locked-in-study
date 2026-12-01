package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Live hardware permission gate before launching the main TWA.
 * Always checks real device permissions on launch (never relies on stale web localStorage).
 */
public class EntryGateActivity extends Activity {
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
            twa.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(twa);
        }
        finish();
    }
}
