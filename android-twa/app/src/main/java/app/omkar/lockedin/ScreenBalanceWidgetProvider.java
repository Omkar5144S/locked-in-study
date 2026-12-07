package app.omkar.lockedin;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Map;
import app.omkar.lockedin.nativeui.data.StudyHistoryStore;

public class ScreenBalanceWidgetProvider extends AppWidgetProvider {
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        int studied = StudyHistoryStore.INSTANCE.getDailyMinutesMap(context).getOrDefault(today, 0);
        int screenMinutes = getScreenMinutes(context);
        for (int id : ids) {
            RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget_screen_balance);
            view.setTextViewText(R.id.widget_balance_stats, "Study " + studied + "m  •  Screen " + screenMinutes / 60 + "h " + screenMinutes % 60 + "m");
            manager.updateAppWidget(id, view);
        }
    }

    private int getScreenMinutes(Context context) {
        try {
            UsageStatsManager manager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
            if (manager == null) return 0;
            java.util.Calendar midnight = java.util.Calendar.getInstance();
            midnight.set(java.util.Calendar.HOUR_OF_DAY, 0);
            midnight.set(java.util.Calendar.MINUTE, 0);
            midnight.set(java.util.Calendar.SECOND, 0);
            midnight.set(java.util.Calendar.MILLISECOND, 0);
            long start = midnight.getTimeInMillis();
            long now = System.currentTimeMillis();
            UsageEvents events = manager.queryEvents(start, now);
            if (events == null) return 0;
            ArrayList<UsageStatsCalculator.UsageEventRecord> records = new ArrayList<>();
            UsageEvents.Event event = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                int type = event.getEventType();
                if (type == UsageEvents.Event.ACTIVITY_RESUMED) records.add(new UsageStatsCalculator.UsageEventRecord(event.getPackageName(), UsageStatsCalculator.EVENT_RESUMED, event.getTimeStamp()));
                else if (type == UsageEvents.Event.ACTIVITY_PAUSED) records.add(new UsageStatsCalculator.UsageEventRecord(event.getPackageName(), UsageStatsCalculator.EVENT_PAUSED, event.getTimeStamp()));
            }
            Map<String, Long> totals = UsageStatsCalculator.computeDailyTotals(records, start, now, start, 1);
            long total = 0;
            for (Map.Entry<String, Long> item : totals.entrySet()) {
                String pkg = item.getKey().toLowerCase(Locale.US);
                if (pkg.equals(context.getPackageName()) || pkg.contains("launcher") || pkg.contains("systemui") || pkg.contains("inputmethod")) continue;
                total += item.getValue();
            }
            return (int) Math.min(Math.max(0L, now - start), total) / 60_000;
        } catch (Exception ignored) { return 0; }
    }
}
