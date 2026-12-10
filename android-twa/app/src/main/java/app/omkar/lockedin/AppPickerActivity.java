package app.omkar.lockedin;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Native Visual App Picker for selecting allowed study apps without typing raw package names.
 * Uses ACTION_MAIN + CATEGORY_LAUNCHER (declared in <queries>) without QUERY_ALL_PACKAGES.
 */
public class AppPickerActivity extends Activity {
    public static final String EXTRA_SELECTED_CSV = "selected_csv";
    private static final String PWA_BASE_URL = "https://localhost/locked-in-study/index.html";

    private static final class AppEntry {
        final String label;
        final String packageName;
        final Drawable icon;
        final boolean locked;
        boolean checked;

        AppEntry(String label, String packageName, Drawable icon, boolean locked, boolean checked) {
            this.label = label;
            this.packageName = packageName;
            this.icon = icon;
            this.locked = locked;
            this.checked = checked;
        }
    }

    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> filteredApps = new ArrayList<>();
    private Set<String> initialSelection = new HashSet<>();
    private Button saveButton;
    private AppListAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Set<String> preselected = new HashSet<>(FocusConfigStore.getAllowlist(this));
        String extraCsv = getIntent().getStringExtra(EXTRA_SELECTED_CSV);
        if (extraCsv != null && !extraCsv.trim().isEmpty()) {
            for (String item : Arrays.asList(extraCsv.split(","))) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) preselected.add(trimmed);
            }
        }
        preselected.add(getPackageName());
        initialSelection = new HashSet<>(preselected);

        loadInstalledLauncherApps(preselected);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0F172A"));
        root.setPadding(dp(16), dp(18), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText("📚 Pick Allowed Study Apps");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20f);
        title.setPadding(0, 0, 0, dp(4));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Checked apps stay accessible during Focus sessions.");
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setTextSize(13f);
        subtitle.setPadding(0, 0, 0, dp(12));
        root.addView(subtitle);

        EditText searchInput = new EditText(this);
        searchInput.setHint("Search installed apps...");
        searchInput.setHintTextColor(Color.parseColor("#64748B"));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setSingleLine(true);
        searchInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(Color.parseColor("#1E293B"));
        searchBg.setCornerRadius(dp(10));
        searchBg.setStroke(dp(1), Color.parseColor("#334155"));
        searchInput.setBackground(searchBg);
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        searchLp.bottomMargin = dp(10);
        searchInput.setLayoutParams(searchLp);
        root.addView(searchInput);

        ListView listView = new ListView(this);
        listView.setDividerHeight(dp(6));
        listView.setDivider(null);
        adapter = new AppListAdapter();
        listView.setAdapter(adapter);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
        );
        root.addView(listView, listLp);

        saveButton = new Button(this);
        saveButton.setTextColor(Color.WHITE);
        saveButton.setAllCaps(false);
        saveButton.setTextSize(15f);
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setColor(Color.parseColor("#3B82F6"));
        saveBg.setCornerRadius(dp(12));
        saveButton.setBackground(saveBg);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48)
        );
        saveLp.topMargin = dp(10);
        saveButton.setLayoutParams(saveLp);
        updateSaveButtonText();
        saveButton.setOnClickListener(v -> saveAndReturn());
        root.addView(saveButton);

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterApps(s != null ? s.toString() : "");
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        setContentView(root);
    }

    private void loadInstalledLauncherApps(Set<String> preselected) {
        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);

        Map<String, AppEntry> dedup = new HashMap<>();
        String ownPkg = getPackageName();
        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            if (pkg == null || dedup.containsKey(pkg)) continue;
            CharSequence labelSeq = ri.loadLabel(pm);
            String label = labelSeq != null ? labelSeq.toString() : pkg;
            Drawable icon = null;
            try { icon = ri.loadIcon(pm); } catch (Exception ignored) {}
            boolean locked = FocusConfigStore.isProtectedPackage(this, pkg);
            boolean checked = locked || preselected.contains(pkg);
            dedup.put(pkg, new AppEntry(label, pkg, icon, locked, checked));
        }

        if (!dedup.containsKey(ownPkg)) {
            dedup.put(ownPkg, new AppEntry("LOCKED-IN", ownPkg, null, true, true));
        }

        allApps.clear();
        allApps.addAll(dedup.values());
        Collections.sort(allApps, (a, b) -> {
            if (a.checked != b.checked) return a.checked ? -1 : 1;
            return a.label.compareToIgnoreCase(b.label);
        });
        filteredApps.clear();
        filteredApps.addAll(allApps);
    }

    private void filterApps(String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        filteredApps.clear();
        if (q.isEmpty()) {
            filteredApps.addAll(allApps);
        } else {
            for (AppEntry entry : allApps) {
                if (entry.label.toLowerCase(Locale.ROOT).contains(q)
                        || entry.packageName.toLowerCase(Locale.ROOT).contains(q)) {
                    filteredApps.add(entry);
                }
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void updateSaveButtonText() {
        int count = 0;
        for (AppEntry entry : allApps) {
            if (entry.checked) count++;
        }
        if (saveButton != null) {
            saveButton.setText("Save Selected Apps (" + count + ")");
        }
    }

    private void saveAndReturn() {
        StringBuilder pkgs = new StringBuilder();
        StringBuilder labels = new StringBuilder();
        Set<String> nextSet = new HashSet<>();
        for (AppEntry entry : allApps) {
            if (!entry.checked) continue;
            nextSet.add(entry.packageName);
            if (pkgs.length() > 0) {
                pkgs.append(',');
                labels.append('|');
            }
            pkgs.append(entry.packageName);
            labels.append(entry.label.replace("|", " ").replace(",", " "));
        }

        boolean changed = !nextSet.equals(initialSelection);
        FocusConfigStore.setAllowlistFromCsv(this, pkgs.toString());
        FocusMonitorService.refreshAllowlistInMemory(this);

        Intent back = new Intent(this, app.omkar.lockedin.nativeui.NativeMainActivity.class);
        if (changed) {
            Uri returnUri = Uri.parse(PWA_BASE_URL).buildUpon()
                    .appendQueryParameter("fg_allowlist", pkgs.toString())
                    .appendQueryParameter("fg_allowlist_labels", labels.toString())
                    .build();
            back.setData(returnUri);
        }
        back.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(back);
        finish();
    }

    private final class AppListAdapter extends BaseAdapter {
        @Override public int getCount() { return filteredApps.size(); }
        @Override public Object getItem(int position) { return filteredApps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            AppEntry item = filteredApps.get(position);

            LinearLayout row = new LinearLayout(AppPickerActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(Color.parseColor("#1E293B"));
            rowBg.setCornerRadius(dp(10));
            row.setBackground(rowBg);

            ImageView iconView = new ImageView(AppPickerActivity.this);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(36), dp(36));
            iconLp.rightMargin = dp(12);
            iconView.setLayoutParams(iconLp);
            if (item.icon != null) iconView.setImageDrawable(item.icon);
            row.addView(iconView);

            LinearLayout textCol = new LinearLayout(AppPickerActivity.this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            textCol.setLayoutParams(textLp);

            TextView labelTv = new TextView(AppPickerActivity.this);
            labelTv.setText(item.locked ? "🔒 " + item.label + " (Always Allowed)" : item.label);
            labelTv.setTextColor(Color.WHITE);
            labelTv.setTextSize(15f);
            textCol.addView(labelTv);

            TextView pkgTv = new TextView(AppPickerActivity.this);
            pkgTv.setText(item.packageName);
            pkgTv.setTextColor(Color.parseColor("#94A3B8"));
            pkgTv.setTextSize(11.5f);
            textCol.addView(pkgTv);

            row.addView(textCol);

            CheckBox cb = new CheckBox(AppPickerActivity.this);
            cb.setChecked(item.checked);
            cb.setEnabled(!item.locked);
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (item.locked) return;
                item.checked = isChecked;
                updateSaveButtonText();
            });
            row.addView(cb);

            row.setOnClickListener(v -> {
                if (item.locked) return;
                item.checked = !item.checked;
                cb.setChecked(item.checked);
                updateSaveButtonText();
            });

            return row;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
