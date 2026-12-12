package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Optional 2-step native setup wizard for study-app selection & focus permissions.
 * Every step is skippable and the app is never blocked behind it. Overlay and
 * accessibility permissions are requested later, only when focus lock is enabled.
 */
public class OnboardingActivity extends Activity {
    private TextView stepBadgeTv;
    private TextView titleTv;
    private TextView descTv;
    private TextView statusTv;
    private Button primaryActionBtn;
    private Button secondaryActionBtn;
    private Button enterAppBtn;

    private int currentStep = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0F172A"));
        root.setPadding(dp(24), dp(28), dp(24), dp(28));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#1E293B"));
        cardBg.setCornerRadius(dp(18));
        cardBg.setStroke(dp(1), Color.parseColor("#334155"));
        card.setBackground(cardBg);

        stepBadgeTv = new TextView(this);
        stepBadgeTv.setTextColor(Color.parseColor("#60A5FA"));
        stepBadgeTv.setTextSize(12.5f);
        stepBadgeTv.setPadding(0, 0, 0, dp(8));
        card.addView(stepBadgeTv);

        titleTv = new TextView(this);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(21f);
        titleTv.setPadding(0, 0, 0, dp(10));
        card.addView(titleTv);

        descTv = new TextView(this);
        descTv.setTextColor(Color.parseColor("#CBD5E1"));
        descTv.setTextSize(14.5f);
        descTv.setLineSpacing(0f, 1.35f);
        descTv.setPadding(0, 0, 0, dp(16));
        card.addView(descTv);

        statusTv = new TextView(this);
        statusTv.setTextSize(13.5f);
        statusTv.setPadding(0, 0, 0, dp(18));
        card.addView(statusTv);

        primaryActionBtn = styledButton("#3B82F6", Color.WHITE);
        card.addView(primaryActionBtn);

        secondaryActionBtn = styledButton("#0F172A", Color.parseColor("#93C5FD"));
        LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        secondaryActionBtn.setMinHeight(dp(44));
        secLp.topMargin = dp(10);
        secondaryActionBtn.setLayoutParams(secLp);
        card.addView(secondaryActionBtn);

        enterAppBtn = styledButton("#10B981", Color.WHITE);
        LinearLayout.LayoutParams enterLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        enterLp.topMargin = dp(16);
        enterAppBtn.setLayoutParams(enterLp);
        enterAppBtn.setText("Enter LOCKED-IN \u2794");
        enterAppBtn.setOnClickListener(v -> launchApp());
        card.addView(enterAppBtn);

        Button skipBtn = styledButton("#0F172A", Color.parseColor("#94A3B8"));
        LinearLayout.LayoutParams skipLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        skipLp.topMargin = dp(8);
        skipBtn.setLayoutParams(skipLp);
        skipBtn.setText("Skip for now");
        skipBtn.setOnClickListener(v -> launchApp());
        card.addView(skipBtn);

        root.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        setContentView(root);
        refreshStepState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStepState();
    }

    private void refreshStepState() {
        boolean hasUsage = FocusMonitorService.hasUsageStatsPermission(this);
        boolean hasBattery = FocusBridgeActivity.isIgnoringBatteryOptimizations(this);
        currentStep = hasUsage ? 2 : 1;

        if (currentStep == 1) {
            stepBadgeTv.setText("STEP 1 OF 2 \u00b7 FOCUS GUARD");
            titleTv.setText("Stay on track while you study");
            descTv.setText("During a focus session, LOCKED-IN can gently notice when you open a distracting app and remind you to come back.\n\n"
                    + "This needs Usage Access. You can skip it and enable it later from Focus \u2192 strict mode.");
            statusTv.setText("Status: Usage Access not granted (optional)");
            statusTv.setTextColor(Color.parseColor("#F59E0B"));

            primaryActionBtn.setText("Grant Usage Access");
            primaryActionBtn.setOnClickListener(v -> {
                try { startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); } catch (Exception ignored) {}
            });
            secondaryActionBtn.setVisibility(View.GONE);
        } else {
            stepBadgeTv.setText("STEP 2 OF 2 \u00b7 STUDY APPS & FINISH");
            titleTv.setText("Choose what stays allowed");
            descTv.setText("\u2713 Usage Access granted!\n\n"
                    + "Pick the apps (like YouTube or Physics Wallah) that stay allowed during focus time, "
                    + "and optionally protect the timer from battery savers.");
            statusTv.setText(hasBattery
                    ? "\u2713 Background battery protection active"
                    : "Optional: enable Background Protection on iQOO / Vivo / Xiaomi");
            statusTv.setTextColor(Color.parseColor(hasBattery ? "#10B981" : "#94A3B8"));

            primaryActionBtn.setText("Pick Your Study Apps");
            primaryActionBtn.setOnClickListener(v -> startActivity(new Intent(this, AppPickerActivity.class)));

            secondaryActionBtn.setVisibility(View.VISIBLE);
            secondaryActionBtn.setText(hasBattery ? "\u2713 Background Protection Enabled" : "Enable Background Protection");
            secondaryActionBtn.setOnClickListener(v -> openBatteryExemption());
        }
        // Never block the app: both actions are always enabled.
        enterAppBtn.setEnabled(true);
        enterAppBtn.setAlpha(1.0f);
    }

    private void openBatteryExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
                return;
            } catch (Exception ignored) {}
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {}
        }
    }

    private void launchApp() {
        boolean hasUsage = FocusMonitorService.hasUsageStatsPermission(this);
        boolean hasBattery = FocusBridgeActivity.isIgnoringBatteryOptimizations(this);

        Uri returnUri = Uri.parse("https://localhost/locked-in-study/index.html").buildUpon()
                .appendQueryParameter("fg_usage", hasUsage ? "1" : "0")
                .appendQueryParameter("fg_overlay", "0")
                .appendQueryParameter("fg_battery", hasBattery ? "1" : "0")
                .build();

        Intent twa = new Intent(this, app.omkar.lockedin.nativeui.NativeMainActivity.class);
        twa.setData(returnUri);
        twa.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(twa);
        finish();
    }

    private Button styledButton(String bgHex, int textColor) {
        Button b = new Button(this);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setTextSize(14.5f);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgHex));
        bg.setCornerRadius(dp(12));
        b.setBackground(bg);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        b.setMinHeight(dp(44));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
