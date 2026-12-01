package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Gentle "Come back / gentle ask" overlay activity shown when a distracting app
 * is opened during an active focus session.
 */
public class FocusOverlayActivity extends Activity {
    public static final String EXTRA_DISTRACTING_PKG = "distracting_pkg";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String pkg = getIntent().getStringExtra(EXTRA_DISTRACTING_PKG);
        String appLabel = resolveAppLabel(pkg);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#E60B0E14"));
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(22));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.parseColor("#151923"));
        cardBg.setCornerRadius(dp(18));
        cardBg.setStroke(dp(1), Color.parseColor("#3B82F6"));
        card.setBackground(cardBg);

        TextView title = new TextView(this);
        title.setText("🎯 Gentle Focus Check-In");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20f);
        title.setPadding(0, 0, 0, dp(10));
        card.addView(title);

        TextView body = new TextView(this);
        body.setText("You opened " + appLabel + " while your LOCKED-IN focus session is active.\n\nReady to jump back to what you planned?");
        body.setTextColor(Color.parseColor("#CBD5E1"));
        body.setTextSize(15f);
        body.setLineSpacing(0f, 1.3f);
        body.setPadding(0, 0, 0, dp(20));
        card.addView(body);

        Button backBtn = new Button(this);
        backBtn.setText("↩️ Back to LOCKED-IN");
        backBtn.setTextColor(Color.WHITE);
        backBtn.setAllCaps(false);
        GradientDrawable primaryBg = new GradientDrawable();
        primaryBg.setColor(Color.parseColor("#3B82F6"));
        primaryBg.setCornerRadius(dp(12));
        backBtn.setBackground(primaryBg);
        backBtn.setOnClickListener(v -> {
            Intent home = new Intent(this, LauncherActivity.class);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(home);
            finish();
        });
        card.addView(backBtn);

        Button breakBtn = new Button(this);
        breakBtn.setText("☕ Take a 2-min break");
        breakBtn.setTextColor(Color.parseColor("#94A3B8"));
        breakBtn.setAllCaps(false);
        breakBtn.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams breakLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        breakLp.topMargin = dp(10);
        breakBtn.setLayoutParams(breakLp);
        breakBtn.setOnClickListener(v -> {
            FocusConfigStore.snooze(this, 2 * 60 * 1000L);
            finish();
        });
        card.addView(breakBtn);

        root.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        setContentView(root);
    }

    private String resolveAppLabel(String pkg) {
        if (pkg == null || pkg.isEmpty()) return "another app";
        try {
            PackageManager pm = getPackageManager();
            CharSequence label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
            return label != null ? label.toString() : pkg;
        } catch (Exception e) {
            return pkg;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
