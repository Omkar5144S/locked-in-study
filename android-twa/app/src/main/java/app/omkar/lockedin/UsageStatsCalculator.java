package app.omkar.lockedin;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java usage-event session calculator.
 * Handles pre-midnight foreground rollover, overlapping ACTIVITY_RESUMED deduplication,
 * and per-day / overall elapsed-time clamping.
 */
public final class UsageStatsCalculator {
    public static final int EVENT_RESUMED = 1;
    public static final int EVENT_PAUSED = 2;
    public static final long LOOKBACK_WINDOW_MS = 24L * 60L * 60L * 1000L;

    private UsageStatsCalculator() {}

    public static final class UsageEventRecord {
        public final String packageName;
        public final int eventType;
        public final long timestamp;

        public UsageEventRecord(String packageName, int eventType, long timestamp) {
            this.packageName = packageName;
            this.eventType = eventType;
            this.timestamp = timestamp;
        }
    }

    public static long lookbackStartMs(long startMs) {
        return Math.max(0L, startMs - LOOKBACK_WINDOW_MS);
    }

    public static Map<String, Long> computeDailyTotals(
            List<UsageEventRecord> events,
            long startMs,
            long endMs,
            long todayStartMs,
            int spanDays
    ) {
        Map<String, Long> totals = new HashMap<>();
        if (endMs <= startMs) return totals;

        Map<String, Long> foregroundSince = new HashMap<>();
        Map<String, Long> lastClosedAt = new HashMap<>();
        Map<String, Long> perAppDay = new HashMap<>();
        Set<String> seenPackages = new HashSet<>();

        if (events != null) {
            for (UsageEventRecord event : events) {
                if (event == null) continue;
                String pkg = event.packageName;
                if (pkg == null || pkg.isEmpty()) continue;
                long stamp = event.timestamp;
                if (stamp > endMs) continue;

                if (event.eventType == EVENT_RESUMED) {
                    seenPackages.add(pkg);
                    // Deduplicate overlapping ACTIVITY_RESUMED events (multi-window / split-screen / PiP)
                    if (!foregroundSince.containsKey(pkg)) {
                        long effectiveStart = stamp;
                        Long closedAt = lastClosedAt.get(pkg);
                        if (closedAt != null && effectiveStart < closedAt) {
                            effectiveStart = closedAt;
                        }
                        foregroundSince.put(pkg, effectiveStart);
                    }
                } else if (event.eventType == EVENT_PAUSED) {
                    if (foregroundSince.containsKey(pkg)) {
                        long from = foregroundSince.remove(pkg);
                        Long closedAt = lastClosedAt.get(pkg);
                        if (closedAt != null && from < closedAt) {
                            from = closedAt;
                        }
                        if (stamp > from) {
                            addUsageSession(perAppDay, pkg, from, stamp, startMs, endMs);
                            lastClosedAt.put(pkg, Math.min(stamp, endMs));
                        }
                    } else if (!seenPackages.contains(pkg) && stamp > startMs) {
                        // App was already in foreground before 00:00 midnight without a post-midnight RESUMED event
                        addUsageSession(perAppDay, pkg, startMs, stamp, startMs, endMs);
                        lastClosedAt.put(pkg, Math.min(stamp, endMs));
                    }
                    seenPackages.add(pkg);
                }
            }
        }

        for (Map.Entry<String, Long> open : foregroundSince.entrySet()) {
            String pkg = open.getKey();
            long from = open.getValue();
            Long closedAt = lastClosedAt.get(pkg);
            if (closedAt != null && from < closedAt) {
                from = closedAt;
            }
            if (endMs > from) {
                addUsageSession(perAppDay, pkg, from, endMs, startMs, endMs);
            }
        }

        long elapsedRange = Math.max(0L, endMs - startMs);
        long twentyFourHours = 24L * 60L * 60L * 1000L;
        long overallCap = Math.min(elapsedRange, spanDays * twentyFourHours);
        long todayCap = Math.min(twentyFourHours, Math.max(0L, endMs - todayStartMs));
        String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(endMs));

        for (Map.Entry<String, Long> entry : perAppDay.entrySet()) {
            String key = entry.getKey();
            int split = key.indexOf('\u0000');
            String pkg = split >= 0 ? key.substring(0, split) : key;
            String dateKey = split >= 0 ? key.substring(split + 1) : "";
            long dailyCap = dateKey.equals(todayKey) ? todayCap : twentyFourHours;
            long clipped = Math.min(entry.getValue(), dailyCap);
            totals.put(pkg, Math.min(overallCap, totals.getOrDefault(pkg, 0L) + clipped));
        }

        // Package totals can overlap when Android reports multiple resumed activities.
        // Keep the reported device-wide total within the real time window.
        long remaining = Math.min(overallCap, elapsedRange);
        for (Map.Entry<String, Long> entry : totals.entrySet()) {
            long clipped = Math.min(Math.max(0L, entry.getValue()), remaining);
            entry.setValue(clipped);
            remaining -= clipped;
        }

        return totals;
    }

    public static void addUsageSession(
            Map<String, Long> totals,
            String pkg,
            long from,
            long to,
            long rangeStart,
            long rangeEnd
    ) {
        long cursor = Math.max(from, rangeStart);
        long end = Math.min(to, rangeEnd);
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        while (cursor < end) {
            Calendar boundary = Calendar.getInstance();
            boundary.setTimeInMillis(cursor);
            boundary.set(Calendar.HOUR_OF_DAY, 0);
            boundary.set(Calendar.MINUTE, 0);
            boundary.set(Calendar.SECOND, 0);
            boundary.set(Calendar.MILLISECOND, 0);
            boundary.add(Calendar.DAY_OF_YEAR, 1);
            long segmentEnd = Math.min(end, boundary.getTimeInMillis());
            String key = pkg + "\u0000" + dayFmt.format(new Date(cursor));
            totals.put(key, totals.getOrDefault(key, 0L) + (segmentEnd - cursor));
            cursor = segmentEnd;
        }
    }
}
