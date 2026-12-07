package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Build;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.speech.tts.TextToSpeech;
import app.omkar.lockedin.nativeui.ai.JarvisCheckInPrompt;
import java.util.Locale;

/**
 * Gentle "Come back / gentle ask" overlay activity shown when a distracting app
 * is opened during an active focus session.
 */
public class FocusOverlayActivity extends Activity {
    private TextToSpeech tts;
    public static final String EXTRA_DISTRACTING_PKG = "distracting_pkg";
    public static final String EXTRA_DISTRACTING_LABEL = "distracting_label";
    public static final String EXTRA_SHIELD_TITLE = "shield_title";
    public static final String EXTRA_SHIELD_BODY = "shield_body";
    public static final String EXTRA_YT_CHANNEL = "yt_channel";
    public static final String EXTRA_SUBJECT = "focus_subject";
    public static final String EXTRA_BREAK_RETURN = "break_return";
    public static final String EXTRA_OPEN_DESTINATION = "open_destination";
    public static final String EXTRA_OPEN_DOUBT_APP = "doubt_app_label";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String pkg = getIntent().getStringExtra(EXTRA_DISTRACTING_PKG);
        String passedLabel = getIntent().getStringExtra(EXTRA_DISTRACTING_LABEL);
        String shieldTitle = getIntent().getStringExtra(EXTRA_SHIELD_TITLE);
        String shieldBody = getIntent().getStringExtra(EXTRA_SHIELD_BODY);
        String ytChannel = getIntent().getStringExtra(EXTRA_YT_CHANNEL);
        boolean breakReturn = getIntent().getBooleanExtra(EXTRA_BREAK_RETURN, false);
        String appLabel = (passedLabel != null && !passedLabel.trim().isEmpty())
                ? passedLabel.trim()
                : resolveAppLabel(pkg);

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
        title.setText(shieldTitle != null && !shieldTitle.isEmpty() ? shieldTitle : "⏸️ Paused: You opened " + appLabel);
        title.setTextColor(Color.WHITE);
        title.setTextSize(19f);
        title.setPadding(0, 0, 0, dp(10));
        card.addView(title);

        String subject = getIntent().getStringExtra(EXTRA_SUBJECT);
        if (subject == null || subject.trim().isEmpty()) {
            subject = getSharedPreferences("lockedin_native_prefs", MODE_PRIVATE).getString("subject_tag", "your study");
        }
        final String cleanSubject = subject == null || subject.trim().isEmpty() ? "your study" : subject.trim();
        final String cleanAppLabel = appLabel;
        TextView body = new TextView(this);
        String question = shieldBody != null && !shieldBody.isEmpty() ? shieldBody
                : breakReturn ? "Your break is over. Ready to return to " + cleanSubject + "?"
                : "You opened " + cleanAppLabel + " mid-" + cleanSubject + " session—quick doubt or back to focus?\n\nTry explaining what you just studied in 10 seconds.";
        body.setText(question);
        body.setTextColor(Color.parseColor("#CBD5E1"));
        body.setTextSize(15f);
        body.setLineSpacing(0f, 1.3f);
        body.setPadding(0, 0, 0, dp(20));
        card.addView(body);
        if ((shieldBody == null || shieldBody.isEmpty()) && !breakReturn) {
            final TextView promptView = body;
            JarvisCheckInPrompt.request(this, cleanSubject, cleanAppLabel, prompt -> runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                promptView.setText(prompt + "\n\nLog a doubt, or head back to focus?");
                if (tts != null) tts.speak(prompt, TextToSpeech.QUEUE_FLUSH, null, "jarvis-ai-checkin");
            }));
        }

        Button backBtn = new Button(this);
        backBtn.setText("↩️ Back to Study");
        backBtn.setTextColor(Color.WHITE);
        backBtn.setAllCaps(false);
        GradientDrawable primaryBg = new GradientDrawable();
        primaryBg.setColor(Color.parseColor("#3B82F6"));
        primaryBg.setCornerRadius(dp(12));
        backBtn.setBackground(primaryBg);
        backBtn.setOnClickListener(v -> {
            boolean useLegacy = getSharedPreferences("lockedin_native_prefs", MODE_PRIVATE)
                    .getBoolean("use_legacy_webview", false);
            Class<?> target = useLegacy
                    ? MainActivity.class
                    : app.omkar.lockedin.nativeui.NativeMainActivity.class;
            Intent home = new Intent(this, target);
            home.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(home);
            finish();
        });
        card.addView(backBtn);

        Button logDoubt = new Button(this);
        logDoubt.setText("✎ Log Doubt");
        logDoubt.setAllCaps(false);
        logDoubt.setTextColor(Color.parseColor("#93C5FD"));
        logDoubt.setOnClickListener(v -> {
            Intent home = new Intent(this, app.omkar.lockedin.nativeui.NativeMainActivity.class);
            home.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            home.putExtra(EXTRA_OPEN_DESTINATION, "ai");
            home.putExtra(EXTRA_SUBJECT, cleanSubject);
            home.putExtra(EXTRA_OPEN_DOUBT_APP, cleanAppLabel);
            startActivity(home);
            finish();
        });
        card.addView(logDoubt);

        tts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS || tts == null) return;
            tts.setLanguage(new Locale("en", "IN"));
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                android.speech.tts.Voice best = null;
                for (android.speech.tts.Voice voice : tts.getVoices()) {
                    Locale locale = voice.getLocale();
                    if (locale != null && "en".equals(locale.getLanguage()) && "IN".equals(locale.getCountry())
                            && !voice.isNetworkConnectionRequired()
                            && (best == null || voice.getQuality() > best.getQuality())) best = voice;
                }
                if (best != null) tts.setVoice(best);
                tts.speak(question, TextToSpeech.QUEUE_FLUSH, null, "jarvis-checkin");
            }
        });

        if (ytChannel != null && !ytChannel.trim().isEmpty()) {
            Button allowChannelBtn = new Button(this);
            allowChannelBtn.setText("✓ Allow This Channel (" + ytChannel.trim() + ")");
            allowChannelBtn.setTextColor(Color.parseColor("#86EFAC"));
            allowChannelBtn.setAllCaps(false);
            GradientDrawable chBg = new GradientDrawable();
            chBg.setColor(Color.parseColor("#1E293B"));
            chBg.setCornerRadius(dp(10));
            chBg.setStroke(dp(1), Color.parseColor("#22C55E"));
            allowChannelBtn.setBackground(chBg);
            LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            chLp.topMargin = dp(10);
            allowChannelBtn.setLayoutParams(chLp);
            allowChannelBtn.setOnClickListener(v -> {
                FocusConfigStore.addAllowedChannel(this, ytChannel.trim());
                Toast.makeText(this, "Allowed study channel: " + ytChannel.trim(), Toast.LENGTH_SHORT).show();
                finish();
            });
            card.addView(allowChannelBtn);
        }

        if (pkg != null && !pkg.isEmpty() && !getPackageName().equals(pkg)) {
            Button allowBtn = new Button(this);
            allowBtn.setText("✓ Allow " + appLabel + " as Study App");
            allowBtn.setTextColor(Color.parseColor("#93C5FD"));
            allowBtn.setAllCaps(false);
            GradientDrawable allowBg = new GradientDrawable();
            allowBg.setColor(Color.parseColor("#1E293B"));
            allowBg.setCornerRadius(dp(10));
            allowBg.setStroke(dp(1), Color.parseColor("#334155"));
            allowBtn.setBackground(allowBg);
            LinearLayout.LayoutParams allowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            allowLp.topMargin = dp(10);
            allowBtn.setLayoutParams(allowLp);
            allowBtn.setOnClickListener(v -> {
                FocusConfigStore.addAllowlistPackage(this, pkg);
                FocusMonitorService.refreshAllowlistInMemory(this);
                Toast.makeText(this, "Added " + appLabel + " to Study Allowlist", Toast.LENGTH_SHORT).show();
                finish();
            });
            card.addView(allowBtn);
        }

        Button breakBtn = new Button(this);
        breakBtn.setText("☕ Snooze guard for 2 min");
        breakBtn.setTextColor(Color.parseColor("#94A3B8"));
        breakBtn.setAllCaps(false);
        breakBtn.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams breakLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        breakLp.topMargin = dp(8);
        breakBtn.setLayoutParams(breakLp);
        breakBtn.setOnClickListener(v -> {
            FocusConfigStore.snooze(this, 2 * 60 * 1000L);
            finish();
        });
        card.addView(breakBtn);

        TextView breakHint = new TextView(this);
        breakHint.setText("Want a real break? Open LOCKED-IN.");
        breakHint.setTextColor(Color.parseColor("#64748B"));
        breakHint.setTextSize(12f);
        breakHint.setGravity(Gravity.CENTER);
        breakHint.setPadding(0, dp(2), 0, 0);
        card.addView(breakHint);

        root.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        setContentView(root);
    }

    @Override protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        super.onDestroy();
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
