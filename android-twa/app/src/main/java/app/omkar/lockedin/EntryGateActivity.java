package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import app.omkar.lockedin.nativeui.NativeMainActivity;
import app.omkar.lockedin.nativeui.ui.onboarding.OnboardingV2Activity;
import app.omkar.lockedin.nativeui.ui.onboarding.OnboardingV2Gate;

/**
 * Live hardware permission gate before launching LOCKED-IN.
 * Installs API 31+ system SplashScreen fade-through exit (no holding splash)
 * and routes fresh installs through the 3-slide v2 welcome onboarding.
 */
public class EntryGateActivity extends Activity {
    public static final String EXTRA_SKIP_ONBOARDING_V2 = "extra_skip_onboarding_v2";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Android 12+ SplashScreen API compat (minSdk 26): fade-through exit, no holding splash.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSplashScreen().setOnExitAnimationListener(splashView -> {
                splashView.animate()
                        .alpha(0f)
                        .scaleX(0.94f)
                        .scaleY(0.94f)
                        .setDuration(220L)
                        .withEndAction(splashView::remove)
                        .start();
            });
        }

        boolean skipV2 = getIntent() != null && getIntent().getBooleanExtra(EXTRA_SKIP_ONBOARDING_V2, false);
        if (!skipV2 && OnboardingV2Gate.INSTANCE.shouldShow(this)) {
            startActivity(new Intent(this, OnboardingV2Activity.class));
            finish();
            return;
        }

        boolean hasUsage = FocusMonitorService.hasUsageStatsPermission(this);

        if (!hasUsage) {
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
