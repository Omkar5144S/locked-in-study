package app.omkar.lockedin;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * On-device Focus Shield AccessibilityService.
 * - Line-1 battery guard: returns immediately when no focus session is active.
 * - Debounced >= 450ms and recycles AccessibilityNodeInfo safely.
 * - Zero browsing history or titles are logged or transmitted.
 */
public class FocusAccessibilityService extends AccessibilityService {
    private static final long SCAN_DEBOUNCE_MS = 450L;
    private static final long NON_STUDY_GRACE_MS = 4000L;

    private static final Set<String> YOUTUBE_PACKAGES = new HashSet<>(Arrays.asList(
            "com.google.android.youtube",
            "com.google.android.apps.youtube.revanced"
    ));

    private static final Set<String> BROWSER_PACKAGES = new HashSet<>(Arrays.asList(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.opera.browser",
            "com.sec.android.app.sbrowser"
    ));

    private static final List<String> EDU_KEYWORDS = Arrays.asList(
            "lecture", "class 11", "class 12", "jee", "neet", "calculus",
            "physics", "chemistry", "tutorial", "coding", "course"
    );

    private final Set<String> adultDomains = new HashSet<>();
    private long lastScanMs = 0L;
    private long lastOverlayMs = 0L;
    private long nonStudyDetectedAtMs = 0L;
    private String lastNonStudyKey = "";

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        loadAdultBlocklist();
    }

    private void loadAdultBlocklist() {
        if (!adultDomains.isEmpty()) return;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(getAssets().open("adult_blocklist.txt")))) {
            String line;
            while ((line = br.readLine()) != null) {
                String d = line.trim().toLowerCase(Locale.US);
                if (!d.isEmpty() && !d.startsWith("#")) {
                    adultDomains.add(d);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!FocusConfigStore.isFocusing(this)) return;
        if (FocusConfigStore.isSnoozed(this)) return;
        if (event == null || event.getPackageName() == null) return;

        long now = System.currentTimeMillis();
        if (now - lastScanMs < SCAN_DEBOUNCE_MS) return;
        lastScanMs = now;

        String pkg = event.getPackageName().toString().trim();
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) return;

            if (YOUTUBE_PACKAGES.contains(pkg)) {
                handleYouTubeWindow(root, now);
                return;
            }

            if (FocusConfigStore.isBlockAdultSites(this) && BROWSER_PACKAGES.contains(pkg)) {
                handleBrowserUrlBar(root, now);
                return;
            }

            if (FocusConfigStore.isAntiUninstallEnabled(this)
                    && ("com.android.settings".equals(pkg) || "com.google.android.packageinstaller".equals(pkg))) {
                handleUninstallGuard(root, now);
            }
        } catch (Exception ignored) {
        } finally {
            if (root != null) {
                try { root.recycle(); } catch (Exception ignored) {}
            }
        }
    }

    private void handleYouTubeWindow(AccessibilityNodeInfo root, long now) {
        if (FocusConfigStore.isBlockShorts(this) && isYouTubeShortsVisible(root)) {
            performGlobalAction(GLOBAL_ACTION_BACK);
            launchShieldOverlay(
                    now,
                    "YouTube Shorts Paused",
                    "YouTube Shorts are paused during your focus block.",
                    null
            );
            return;
        }

        if (!FocusConfigStore.isYoutubeStudyOnly(this)) return;

        String titleText = firstTextByViewIds(root, Arrays.asList(
                "com.google.android.youtube:id/title",
                "com.google.android.youtube:id/watch_title"
        ));
        String channelText = firstTextByViewIds(root, Arrays.asList(
                "com.google.android.youtube:id/channel_name",
                "com.google.android.youtube:id/owner_name"
        ));
        boolean isWatchPage = hasViewId(root, "com.google.android.youtube:id/watch_while_time_bar_view")
                || (!titleText.isEmpty() && !channelText.isEmpty());

        if (!isWatchPage) {
            nonStudyDetectedAtMs = 0L;
            lastNonStudyKey = "";
            return;
        }

        if (isApprovedStudyVideo(titleText, channelText)) {
            nonStudyDetectedAtMs = 0L;
            lastNonStudyKey = "";
            return;
        }

        String key = (channelText + "|" + titleText).toLowerCase(Locale.US);
        if (!key.equals(lastNonStudyKey)) {
            lastNonStudyKey = key;
            nonStudyDetectedAtMs = now;
            return;
        }

        if (now - nonStudyDetectedAtMs >= NON_STUDY_GRACE_MS) {
            nonStudyDetectedAtMs = 0L;
            int minsLeft = FocusConfigStore.getRemainingMinutes(this);
            String msg = minsLeft > 0
                    ? "This video doesn't look like a study lecture. " + minsLeft + "m left in your focus session."
                    : "This video doesn't look like a study lecture.";
            launchShieldOverlay(now, "Study-Only YouTube Filter", msg, channelText);
        }
    }

    private boolean isYouTubeShortsVisible(AccessibilityNodeInfo root) {
        if (hasViewId(root, "com.google.android.youtube:id/reel_player_page_container")
                || hasViewId(root, "com.google.android.youtube:id/reel_watch_player")) {
            return true;
        }
        List<AccessibilityNodeInfo> shortsNodes = root.findAccessibilityNodeInfosByText("Shorts");
        if (shortsNodes != null) {
            boolean selected = false;
            for (AccessibilityNodeInfo n : shortsNodes) {
                if (n != null) {
                    if (n.isSelected() && "Shorts".equalsIgnoreCase(String.valueOf(n.getText()))) {
                        selected = true;
                    }
                    try { n.recycle(); } catch (Exception ignored) {}
                }
            }
            return selected;
        }
        return false;
    }

    private boolean isApprovedStudyVideo(String title, String channel) {
        String chLower = channel == null ? "" : channel.toLowerCase(Locale.US);
        String titleLower = title == null ? "" : title.toLowerCase(Locale.US);
        for (String allowed : FocusConfigStore.getAllowedChannels(this)) {
            if (!allowed.isEmpty() && chLower.contains(allowed.toLowerCase(Locale.US))) {
                return true;
            }
        }
        for (String kw : EDU_KEYWORDS) {
            if (titleLower.contains(kw) || chLower.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private void handleBrowserUrlBar(AccessibilityNodeInfo root, long now) {
        loadAdultBlocklist();
        String urlText = firstTextByViewIds(root, Arrays.asList(
                "com.android.chrome:id/url_bar",
                "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
                "com.brave.browser:id/url_bar",
                "com.microsoft.emmx:id/url_bar",
                "com.opera.browser:id/url_field",
                "com.sec.android.app.sbrowser:id/location_bar_edit_text"
        )).toLowerCase(Locale.US);

        if (urlText.isEmpty()) return;
        for (String domain : adultDomains) {
            if (urlText.contains(domain)) {
                performGlobalAction(GLOBAL_ACTION_BACK);
                launchShieldOverlay(
                        now,
                        "Distracting Site Blocked",
                        "Distracting site blocked by LOCKED-IN Shield — stay focused on your goals.",
                        null
                );
                return;
            }
        }
    }

    private void handleUninstallGuard(AccessibilityNodeInfo root, long now) {
        boolean hasAppName = containsText(root, "LOCKED-IN");
        boolean hasUninstall = containsText(root, "Uninstall");
        if (hasAppName && hasUninstall) {
            performGlobalAction(GLOBAL_ACTION_BACK);
            launchShieldOverlay(
                    now,
                    "Anti-Uninstall Lock Active",
                    "Uninstall lock is active while your focus timer is running. Finish your block or take a scheduled break first.",
                    null
            );
        }
    }

    private void launchShieldOverlay(long now, String title, String body, String ytChannel) {
        if (now - lastOverlayMs < 2000L) return;
        lastOverlayMs = now;
        Intent i = new Intent(this, FocusOverlayActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(FocusOverlayActivity.EXTRA_SHIELD_TITLE, title);
        i.putExtra(FocusOverlayActivity.EXTRA_SHIELD_BODY, body);
        if (ytChannel != null && !ytChannel.trim().isEmpty()) {
            i.putExtra(FocusOverlayActivity.EXTRA_YT_CHANNEL, ytChannel.trim());
        }
        startActivity(i);
    }

    private static boolean hasViewId(AccessibilityNodeInfo root, String viewId) {
        List<AccessibilityNodeInfo> list = root.findAccessibilityNodeInfosByViewId(viewId);
        if (list == null || list.isEmpty()) return false;
        for (AccessibilityNodeInfo n : list) {
            if (n != null) try { n.recycle(); } catch (Exception ignored) {}
        }
        return true;
    }

    private static String firstTextByViewIds(AccessibilityNodeInfo root, List<String> viewIds) {
        for (String id : viewIds) {
            List<AccessibilityNodeInfo> list = root.findAccessibilityNodeInfosByViewId(id);
            if (list == null) continue;
            String found = "";
            for (AccessibilityNodeInfo n : list) {
                if (n != null) {
                    if (found.isEmpty() && n.getText() != null) {
                        found = n.getText().toString().trim();
                    }
                    try { n.recycle(); } catch (Exception ignored) {}
                }
            }
            if (!found.isEmpty()) return found;
        }
        return "";
    }

    private static boolean containsText(AccessibilityNodeInfo root, String needle) {
        List<AccessibilityNodeInfo> list = root.findAccessibilityNodeInfosByText(needle);
        if (list == null || list.isEmpty()) return false;
        for (AccessibilityNodeInfo n : list) {
            if (n != null) try { n.recycle(); } catch (Exception ignored) {}
        }
        return true;
    }

    public static boolean isServiceEnabled(Context ctx) {
        if (ctx == null) return false;
        ComponentName expectedComp = new ComponentName(ctx, FocusAccessibilityService.class);
        try {
            AccessibilityManager am = (AccessibilityManager) ctx.getSystemService(Context.ACCESSIBILITY_SERVICE);
            if (am != null) {
                List<AccessibilityServiceInfo> enabledList =
                        am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
                if (enabledList != null) {
                    for (AccessibilityServiceInfo info : enabledList) {
                        if (info == null) continue;
                        if (info.getResolveInfo() != null && info.getResolveInfo().serviceInfo != null) {
                            ServiceInfo si = info.getResolveInfo().serviceInfo;
                            if (ctx.getPackageName().equals(si.packageName)
                                    && FocusAccessibilityService.class.getName().equals(si.name)) {
                                return true;
                            }
                        }
                        String infoId = info.getId();
                        if (!TextUtils.isEmpty(infoId)) {
                            ComponentName idComp = ComponentName.unflattenFromString(infoId.trim());
                            if (expectedComp.equals(idComp)) {
                                return true;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        try {
            String expectedFull = expectedComp.flattenToString();
            String expectedShort = expectedComp.flattenToShortString();
            String enabled = Settings.Secure.getString(
                    ctx.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (TextUtils.isEmpty(enabled)) return false;
            TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
            splitter.setString(enabled);
            while (splitter.hasNext()) {
                String entry = splitter.next().trim();
                if (entry.isEmpty()) continue;
                ComponentName parsed = ComponentName.unflattenFromString(entry);
                if (expectedComp.equals(parsed)
                        || expectedFull.equalsIgnoreCase(entry)
                        || expectedShort.equalsIgnoreCase(entry)) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    @Override
    public void onInterrupt() {}
}
