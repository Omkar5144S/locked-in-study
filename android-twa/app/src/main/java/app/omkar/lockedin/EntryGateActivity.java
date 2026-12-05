package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import app.omkar.lockedin.nativeui.NativeMainActivity;

/**
 * Live hardware permission gate before launching LOCKED-IN.
 * Routes directly to the 100% pure native Jetpack Compose UI (NativeMainActivity).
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
            Intent launch = new Intent(this, NativeMainActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(launch);
        }
        finish();
    }
}
