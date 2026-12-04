package app.omkar.lockedin;

import org.junit.Test;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class UsageStatsCalculatorTest {

    private static long localMidnight(int year, int monthZeroBased, int day) {
        Calendar cal = Calendar.getInstance();
        cal.set(year, monthZeroBased, day, 0, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    @Test
    public void creditsPreMidnightForegroundSessionWithOnlyPostMidnightPause() {
        long midnight = localMidnight(2026, Calendar.DECEMBER, 5);
        long nowMs = midnight + 30 * 60_000L; // 00:30
        long pausedAt = midnight + 15 * 60_000L; // 00:15

        List<UsageStatsCalculator.UsageEventRecord> events = Collections.singletonList(
                new UsageStatsCalculator.UsageEventRecord("com.example.reader", UsageStatsCalculator.EVENT_PAUSED, pausedAt)
        );

        Map<String, Long> totals = UsageStatsCalculator.computeDailyTotals(events, midnight, nowMs, midnight, 1);
        assertEquals(15 * 60_000L, (long) totals.getOrDefault("com.example.reader", 0L));
    }

    @Test
    public void creditsOngoingPreMidnightForegroundSessionFromMidnightToNow() {
        long midnight = localMidnight(2026, Calendar.DECEMBER, 5);
        long resumedBeforeMidnight = midnight - 20 * 60_000L; // 23:40
        long nowMs = midnight + 25 * 60_000L; // 00:25

        List<UsageStatsCalculator.UsageEventRecord> events = Collections.singletonList(
                new UsageStatsCalculator.UsageEventRecord("com.example.study", UsageStatsCalculator.EVENT_RESUMED, resumedBeforeMidnight)
        );

        Map<String, Long> totals = UsageStatsCalculator.computeDailyTotals(events, midnight, nowMs, midnight, 1);
        assertEquals(25 * 60_000L, (long) totals.getOrDefault("com.example.study", 0L));
    }

    @Test
    public void deduplicatesOverlappingResumedEventsAcrossMultiWindowTransitions() {
        long midnight = localMidnight(2026, Calendar.DECEMBER, 5);
        long t1 = midnight + 10 * 60_000L; // 00:10 RESUMED (primary window)
        long t2 = midnight + 12 * 60_000L; // 00:12 RESUMED (split-screen / PiP overlap)
        long t3 = midnight + 22 * 60_000L; // 00:22 PAUSED
        long nowMs = midnight + 30 * 60_000L;

        List<UsageStatsCalculator.UsageEventRecord> events = Arrays.asList(
                new UsageStatsCalculator.UsageEventRecord("com.example.video", UsageStatsCalculator.EVENT_RESUMED, t1),
                new UsageStatsCalculator.UsageEventRecord("com.example.video", UsageStatsCalculator.EVENT_RESUMED, t2),
                new UsageStatsCalculator.UsageEventRecord("com.example.video", UsageStatsCalculator.EVENT_PAUSED, t3)
        );

        Map<String, Long> totals = UsageStatsCalculator.computeDailyTotals(events, midnight, nowMs, midnight, 1);
        assertEquals(12 * 60_000L, (long) totals.getOrDefault("com.example.video", 0L));
    }

    @Test
    public void ignoresDuplicatePauseAfterPreMidnightPause() {
        long midnight = localMidnight(2026, Calendar.DECEMBER, 5);
        long prePause = midnight - 5 * 60_000L;
        long postPause = midnight + 10 * 60_000L;
        long nowMs = midnight + 20 * 60_000L;

        List<UsageStatsCalculator.UsageEventRecord> events = Arrays.asList(
                new UsageStatsCalculator.UsageEventRecord("com.example.browser", UsageStatsCalculator.EVENT_PAUSED, prePause),
                new UsageStatsCalculator.UsageEventRecord("com.example.browser", UsageStatsCalculator.EVENT_PAUSED, postPause)
        );

        Map<String, Long> totals = UsageStatsCalculator.computeDailyTotals(events, midnight, nowMs, midnight, 1);
        assertFalse(totals.containsKey("com.example.browser"));
    }
}
