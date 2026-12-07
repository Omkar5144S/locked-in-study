package app.omkar.lockedin;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.content.pm.ServiceInfo;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.Gravity;
import android.view.WindowManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.PixelFormat;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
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
    private static final long NON_STUDY_GRACE_MS = 1500L;
    private static final int MAX_TRAVERSAL_NODES = 450;

    private static final Set<String> YOUTUBE_PACKAGES = new HashSet<>(Arrays.asList(
            "com.google.android.youtube",
            "com.google.android.apps.youtube.revanced",
            "app.revanced.android.youtube"
    ));

    private static final Set<String> INSTAGRAM_PACKAGES = new HashSet<>(Arrays.asList(
            "com.instagram.android",
            "com.instagram.lite"
    ));

    private static final Set<String> BROWSER_PACKAGES = new HashSet<>(Arrays.asList(
            "com.android.chrome",
            "org.mozilla.firefox",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.opera.browser",
            "com.sec.android.app.sbrowser"
    ));

    private final Set<String> adultDomains = new HashSet<>();
    private long lastScanMs = 0L;
    private long lastOverlayMs = 0L;
    private long nonStudyDetectedAtMs = 0L;
    private String lastNonStudyKey = "";
    private long lastVerifiedWatchAtMs = 0L;
    private boolean shortsScreenWasOpen = false;
    private boolean reelsScreenWasOpen = false;
    private WindowManager youtubeOverlayManager;
    private android.view.View youtubeOverlay;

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
        if (event == null || event.getPackageName() == null) return;

        String pkg = event.getPackageName().toString().trim();
        if (pkg.isEmpty()) return;

        long now = System.currentTimeMillis();
        if (FocusConfigStore.shouldBlockPackageImmediately(this, pkg)) {
            removeYouTubeOverlay();
            if (now - lastOverlayMs >= 1500L) {
                performGlobalAction(GLOBAL_ACTION_BACK);
                launchBlockedAppOverlay(now, pkg);
            }
            return;
        }

        if (FocusConfigStore.isSnoozed(this)) return;

        if (!FocusConfigStore.isFocusing(this)) {
            resetYouTubeTrackingState();
            removeYouTubeOverlay();
            return;
        }

        if (now - lastScanMs < SCAN_DEBOUNCE_MS) return;
        lastScanMs = now;

        if (!YOUTUBE_PACKAGES.contains(pkg)) {
            resetYouTubeTrackingState();
            removeYouTubeOverlay();
        }
        if (!INSTAGRAM_PACKAGES.contains(pkg)) {
            reelsScreenWasOpen = false;
        }
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) return;

            if (FocusConfigStore.isPhysicsWallahPackage(pkg)) {
                return;
            }

            if (YOUTUBE_PACKAGES.contains(pkg)) {
                handleYouTubeWindow(root, now);
                return;
            }

            if (INSTAGRAM_PACKAGES.contains(pkg)) {
                handleInstagramWindow(root, now);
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

    private static final class YouTubeWindowSignals {
        boolean isShorts;
        boolean isShortsPlayerContainer;
        boolean isShortsTabSelected;
        boolean isSearch;
        boolean isWatchPage;
        boolean isDistractingFeed;
        boolean isInlineAutoplay;
        boolean matchedAllowedChannel;
        String titleText = "";
        String channelText = "";
        String watchKey = "";
    }

    private void handleYouTubeWindow(AccessibilityNodeInfo root, long now) {
        if (!FocusConfigStore.isFocusing(this)) return;

        YouTubeWindowSignals signals = scanYouTubeWindow(root);
        if (!signals.isShorts) shortsScreenWasOpen = false;

        if ((FocusConfigStore.isBlockShorts(this) || FocusConfigStore.isYoutubeStudyOnly(this)
                || FocusConfigStore.isSilentShortsAutoBack(this)) && signals.isShorts) {
            nonStudyDetectedAtMs = 0L;
            lastNonStudyKey = "";
            if (!shortsScreenWasOpen) {
                shortsScreenWasOpen = true;
                performGlobalAction(GLOBAL_ACTION_BACK);
            }
            if (!FocusConfigStore.isSilentShortsAutoBack(this)) {
                showYouTubeShieldOverlay("YouTube Shorts Paused", "Shorts are paused during your focus block.", null);
            } else {
                removeYouTubeOverlay();
            }
            return;
        }

        if (signals.isInlineAutoplay) {
            pauseInlinePreview(root);
            showYouTubeShieldOverlay("Video Preview Paused", "Inline video previews are paused during focus.", null);
            return;
        }

        if (!FocusConfigStore.isYoutubeStudyOnly(this)) {
            removeYouTubeOverlay();
            nonStudyDetectedAtMs = 0L;
            lastNonStudyKey = "";
            return;
        }

        if (signals.isWatchPage) {
            if (signals.matchedAllowedChannel) {
                lastVerifiedWatchAtMs = now;
                removeYouTubeOverlay();
                nonStudyDetectedAtMs = 0L;
                lastNonStudyKey = "";
                return;
            }
            if (app.omkar.lockedin.nativeui.data.StudyAppAllowlistLogic.shouldSuppressFullscreenChannelBlock(
                    signals.channelText, signals.isWatchPage, lastVerifiedWatchAtMs, now, 120 * 60_000L)) {
                lastVerifiedWatchAtMs = now;
                removeYouTubeOverlay();
                nonStudyDetectedAtMs = 0L;
                lastNonStudyKey = "";
                return;
            }

            String key = signals.watchKey.isEmpty()
                    ? (signals.channelText + "|" + signals.titleText).toLowerCase(Locale.US)
                    : signals.watchKey;
            if (!key.equals(lastNonStudyKey)) {
                lastNonStudyKey = key;
                nonStudyDetectedAtMs = now;
                return;
            }

            if (now - nonStudyDetectedAtMs >= NON_STUDY_GRACE_MS) {
                nonStudyDetectedAtMs = 0L;
                lastNonStudyKey = "";
                int minsLeft = FocusConfigStore.getRemainingMinutes(this);
                String msg = minsLeft > 0
                        ? "This video is not from an approved study channel. " + minsLeft + "m left in your focus session."
                        : "This video is not from an approved study channel.";
                showYouTubeShieldOverlay("Study-Only YouTube Filter", msg, signals.channelText);
            }
            return;
        }

        if (signals.isSearch || signals.matchedAllowedChannel) {
            removeYouTubeOverlay();
            nonStudyDetectedAtMs = 0L;
            lastNonStudyKey = "";
            return;
        }

        if (signals.isDistractingFeed) {
            nonStudyDetectedAtMs = 0L;
            lastNonStudyKey = "";
            showYouTubeShieldOverlay("YouTube Feed Paused",
                    "YouTube feeds are paused during focus. Search for a lesson or add its channel.", null);
        }
    }

    private YouTubeWindowSignals scanYouTubeWindow(AccessibilityNodeInfo root) {
        YouTubeWindowSignals signals = new YouTubeWindowSignals();
        List<String> allowedNormalized = new ArrayList<>();
        for (String ch : FocusConfigStore.getAllowedChannels(this)) {
            String norm = normalizeChannelCandidate(ch).toLowerCase(Locale.US);
            if (!norm.isEmpty()) allowedNormalized.add(norm);
        }

        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;

        while (!queue.isEmpty() && visited < MAX_TRAVERSAL_NODES) {
            AccessibilityNodeInfo node = queue.poll();
            if (node == null) continue;
            visited++;

            try {
                String viewId = safeLower(node.getViewIdResourceName());
                String rawText = node.getText() != null ? normalizeWhitespace(node.getText().toString()) : "";
                String rawDesc = node.getContentDescription() != null ? normalizeWhitespace(node.getContentDescription().toString()) : "";
                String textLower = rawText.toLowerCase(Locale.US);
                String descLower = rawDesc.toLowerCase(Locale.US);

                if (viewId.contains("reel_player_page_container")
                        || viewId.contains("reel_watch_player")
                        || viewId.contains("reel_recycler")) {
                    signals.isShortsPlayerContainer = true;
                }
                if (node.isSelected() && ("shorts".equals(textLower) || "shorts".equals(descLower) || descLower.startsWith("shorts,"))) {
                    signals.isShortsTabSelected = true;
                }

                if (viewId.contains("search_edit_text")
                        || viewId.contains("search_query")
                        || viewId.contains("search_box")
                        || (node.isEditable() && (descLower.contains("search") || textLower.contains("search") || viewId.contains("search")))) {
                    signals.isSearch = true;
                }

                if (viewId.contains("watch_while_time_bar_view")
                        || viewId.contains("player_fragment_container")
                        || viewId.contains("watch_player")
                        || viewId.contains("next_gen_watch_layout")
                        || viewId.contains("slim_video_information_renderer")
                        || viewId.contains("video_metadata_layout")
                        || descLower.contains("pause video")
                        || descLower.contains("play video")
                        || descLower.contains("enter fullscreen")
                        || descLower.contains("minimize player")) {
                    signals.isWatchPage = true;
                }

                if (viewId.endsWith(":id/title") || viewId.endsWith(":id/watch_title")) {
                    if (signals.titleText.isEmpty() && !rawText.isEmpty()) {
                        signals.titleText = rawText;
                    }
                }
                if (viewId.endsWith(":id/channel_name") || viewId.endsWith(":id/owner_name")) {
                    if (signals.channelText.isEmpty() && !rawText.isEmpty()) {
                        signals.channelText = normalizeChannelCandidate(rawText);
                    }
                }

                if (descLower.startsWith("go to channel ") || descLower.startsWith("channel ")) {
                    String stripped = normalizeChannelCandidate(rawDesc);
                    if (signals.channelText.isEmpty() && !stripped.isEmpty()) {
                        signals.channelText = stripped;
                    }
                }

                if (node.isSelected() && ("home".equals(textLower) || "home".equals(descLower)
                        || "explore".equals(textLower) || "explore".equals(descLower)
                        || "subscriptions".equals(textLower) || "subscriptions".equals(descLower))) {
                    signals.isDistractingFeed = true;
                }
                if (viewId.contains("home_feed") || viewId.contains("browse_recycler_view")) {
                    signals.isDistractingFeed = true;
                }
                if (!signals.isWatchPage && !signals.isSearch
                        && (signals.isDistractingFeed || viewId.contains("home_feed") || viewId.contains("browse_recycler_view"))
                        && (descLower.contains("preview playing") || viewId.contains("autoplay")
                        || viewId.contains("inline_player") || viewId.contains("video_preview")
                        || viewId.contains("inline_video"))) {
                    signals.isInlineAutoplay = true;
                }

                if (!signals.matchedAllowedChannel) {
                    String candText = normalizeChannelCandidate(rawText).toLowerCase(Locale.US);
                    String candDesc = normalizeChannelCandidate(rawDesc).toLowerCase(Locale.US);
                    for (String allowed : allowedNormalized) {
                        if ((!candText.isEmpty() && candText.contains(allowed))
                                || (!candDesc.isEmpty() && candDesc.contains(allowed))
                                || matchesNormalizedHandle(candText, allowed)
                                || matchesNormalizedHandle(candDesc, allowed)) {
                            signals.matchedAllowedChannel = true;
                            break;
                        }
                    }
                }

                int childCount = node.getChildCount();
                for (int i = 0; i < childCount; i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) {
                        queue.add(child);
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (node != root) {
                    try { node.recycle(); } catch (Exception ignored) {}
                }
            }
        }

        while (!queue.isEmpty()) {
            AccessibilityNodeInfo leftover = queue.poll();
            if (leftover != null && leftover != root) {
                try { leftover.recycle(); } catch (Exception ignored) {}
            }
        }

        if (signals.isWatchPage) {
            signals.watchKey = (signals.channelText + "|" + signals.titleText).toLowerCase(Locale.US);
            if ("|".equals(signals.watchKey)) {
                signals.watchKey = "watch_page_unknown";
            }
        }
        // Fail open on ambiguous lecture/watch or search views unless an explicit Shorts player container is active
        signals.isShorts = signals.isShortsPlayerContainer
                || (signals.isShortsTabSelected && !signals.isWatchPage && !signals.isSearch);
        return signals;
    }

    private void handleInstagramWindow(AccessibilityNodeInfo root, long now) {
        if (!FocusConfigStore.isFocusing(this)) return;
        if (!FocusConfigStore.isBlockShorts(this) && !FocusConfigStore.isSilentShortsAutoBack(this)) {
            reelsScreenWasOpen = false;
            return;
        }
        boolean isReels = scanInstagramReels(root);
        if (!isReels) {
            reelsScreenWasOpen = false;
            return;
        }
        if (!reelsScreenWasOpen) {
            reelsScreenWasOpen = true;
            performGlobalAction(GLOBAL_ACTION_BACK);
        }
        if (!FocusConfigStore.isSilentShortsAutoBack(this)) {
            showYouTubeShieldOverlay("Instagram Reels Paused", "Reels are paused during your focus block.", null);
        } else {
            removeYouTubeOverlay();
        }
    }

    private boolean scanInstagramReels(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;
        boolean hasReelsPlayer = false;
        boolean hasReelsTabSelected = false;
        boolean hasSafeStudyOrDmView = false;

        while (!queue.isEmpty() && visited < MAX_TRAVERSAL_NODES) {
            AccessibilityNodeInfo node = queue.poll();
            if (node == null) continue;
            visited++;
            try {
                String viewId = safeLower(node.getViewIdResourceName());
                String rawText = node.getText() != null ? normalizeWhitespace(node.getText().toString()) : "";
                String rawDesc = node.getContentDescription() != null ? normalizeWhitespace(node.getContentDescription().toString()) : "";
                String textLower = rawText.toLowerCase(Locale.US);
                String descLower = rawDesc.toLowerCase(Locale.US);

                if (viewId.contains("clips_viewer_view_pager")
                        || viewId.contains("clips_video_container")
                        || viewId.contains("clips_player")
                        || viewId.contains("reel_viewer_root")) {
                    hasReelsPlayer = true;
                    break;
                }
                if (node.isSelected() && ("reels".equals(textLower) || descLower.startsWith("reels"))) {
                    hasReelsTabSelected = true;
                }
                if (viewId.contains("direct_thread") || viewId.contains("profile_header") || node.isEditable()) {
                    hasSafeStudyOrDmView = true;
                }

                int childCount = node.getChildCount();
                for (int i = 0; i < childCount; i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) queue.add(child);
                }
            } catch (Exception ignored) {
            } finally {
                if (node != root) {
                    try { node.recycle(); } catch (Exception ignored) {}
                }
            }
        }
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo leftover = queue.poll();
            if (leftover != null && leftover != root) {
                try { leftover.recycle(); } catch (Exception ignored) {}
            }
        }
        // Fail open on ambiguous views (e.g. DMs/profile/search) unless explicit Reels player is active
        return hasReelsPlayer || (hasReelsTabSelected && !hasSafeStudyOrDmView);
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.US);
    }

    private static String normalizeWhitespace(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    private static String normalizeChannelCandidate(String raw) {
        String s = normalizeWhitespace(raw);
        if (s.isEmpty()) return "";
        String lower = s.toLowerCase(Locale.US);
        if (lower.startsWith("go to channel ")) {
            s = s.substring("go to channel ".length()).trim();
        } else if (lower.startsWith("channel ")) {
            s = s.substring("channel ".length()).trim();
        }
        return s;
    }

    private static boolean matchesNormalizedHandle(String candidate, String allowed) {
        if (candidate == null || allowed == null) return false;
        String compactCandidate = candidate.replaceAll("[^a-z0-9]", "");
        String compactAllowed = allowed.replaceAll("[^a-z0-9]", "");
        return compactCandidate.length() >= 5 && compactAllowed.length() >= 5
                && (compactCandidate.contains(compactAllowed) || compactAllowed.contains(compactCandidate));
    }

    private static void pauseInlinePreview(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;
        boolean paused = false;
        while (!queue.isEmpty() && visited++ < 180) {
            AccessibilityNodeInfo node = queue.poll();
            if (node == null) continue;
            try {
                String desc = node.getContentDescription() == null ? "" : node.getContentDescription().toString().toLowerCase(Locale.US);
                String id = safeLower(node.getViewIdResourceName());
                if ((desc.contains("pause video") || desc.equals("pause"))
                        && (id.contains("preview") || id.contains("inline") || id.contains("player"))) {
                    if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) paused = true;
                }
                if (!paused) for (int i = 0; i < node.getChildCount(); i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) queue.add(child);
                }
            } catch (Exception ignored) {
            } finally {
                if (node != root) try { node.recycle(); } catch (Exception ignored) {}
            }
            if (paused) break;
        }
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo leftover = queue.poll();
            if (leftover != null && leftover != root) try { leftover.recycle(); } catch (Exception ignored) {}
        }
    }

    private void showYouTubeShieldOverlay(String title, String body, String channel) {
        try {
            if (youtubeOverlayManager == null) youtubeOverlayManager = (WindowManager) getSystemService(WINDOW_SERVICE);
            if (youtubeOverlayManager == null) return;
            removeYouTubeOverlay();
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(18, 16, 18, 14);
            card.setBackgroundColor(Color.rgb(20, 29, 43));
            TextView heading = new TextView(this);
            heading.setText(title);
            heading.setTextColor(Color.WHITE);
            heading.setTextSize(17);
            heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            TextView message = new TextView(this);
            message.setText(body);
            message.setTextColor(Color.rgb(210, 220, 235));
            message.setTextSize(14);
            message.setPadding(0, 8, 0, 10);
            card.addView(heading);
            card.addView(message);
            Button search = new Button(this);
            search.setText("Search Study Video");
            search.setOnClickListener(v -> {
                removeYouTubeOverlay();
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=study+lesson"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try { startActivity(intent); } catch (Exception ignored) {}
            });
            card.addView(search);
            if (channel != null && !channel.trim().isEmpty()) {
                Button whitelist = new Button(this);
                whitelist.setText("+ Whitelist Channel");
                whitelist.setOnClickListener(v -> {
                    Set<String> allowed = FocusConfigStore.getAllowedChannels(this);
                    allowed.add(channel.trim());
                    org.json.JSONArray json = new org.json.JSONArray();
                    for (String item : allowed) json.put(item);
                    FocusConfigStore.setAllowedChannelsJson(this, json.toString());
                    removeYouTubeOverlay();
                });
                card.addView(whitelist);
            }
            youtubeOverlay = card;
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            params.y = 72;
            youtubeOverlayManager.addView(youtubeOverlay, params);
        } catch (Exception ignored) {
            removeYouTubeOverlay();
        }
    }

    private void removeYouTubeOverlay() {
        if (youtubeOverlay != null && youtubeOverlayManager != null) {
            try { youtubeOverlayManager.removeView(youtubeOverlay); } catch (Exception ignored) {}
        }
        youtubeOverlay = null;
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

    private void launchBlockedAppOverlay(long now, String pkg) {
        if (now - lastOverlayMs < 1500L) return;
        lastOverlayMs = now;
        String appLabel = pkg;
        try {
            CharSequence label = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(pkg, 0));
            if (label != null && label.length() > 0) {
                appLabel = label.toString();
            }
        } catch (Exception ignored) {}

        Intent i = new Intent(this, FocusOverlayActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(FocusOverlayActivity.EXTRA_DISTRACTING_PKG, pkg);
        i.putExtra(FocusOverlayActivity.EXTRA_DISTRACTING_LABEL, appLabel);
        i.putExtra(FocusOverlayActivity.EXTRA_SHIELD_TITLE, "⏸️ " + appLabel + " is Blocked");
        String body = FocusConfigStore.isDailyLimitExceeded(this, pkg)
                ? appLabel + " reached its daily usage limit. Change the limit in the Usage tab if needed."
                : FocusConfigStore.isFocusing(this)
                    ? "Your LOCKED-IN focus session is active. Stay locked in on your study goal!"
                    : appLabel + " is on your LOCKED-IN blocklist. Unblock it in the Usage tab if you need access.";
        i.putExtra(FocusOverlayActivity.EXTRA_SHIELD_BODY, body);
        startActivity(i);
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

    private void resetYouTubeTrackingState() {
        shortsScreenWasOpen = false;
        nonStudyDetectedAtMs = 0L;
        lastNonStudyKey = "";
        lastVerifiedWatchAtMs = 0L;
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        resetYouTubeTrackingState();
        removeYouTubeOverlay();
        super.onDestroy();
    }
}
