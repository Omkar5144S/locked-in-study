package app.omkar.lockedin;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import app.omkar.lockedin.nativeui.data.StudyHistoryStore;

public class FocusTimerWidgetProvider extends AppWidgetProvider {
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        int minutes = StudyHistoryStore.INSTANCE.getDailyMinutesMap(context).getOrDefault(today, 0);
        int streak = StudyHistoryStore.INSTANCE.computeCurrentStreak(StudyHistoryStore.INSTANCE.getDailyMinutesMap(context), today);
        for (int id : ids) {
            RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget_focus_timer);
            view.setTextViewText(R.id.widget_focus_stats, minutes + "m studied today  •  " + streak + " day streak");
            Intent launch = new Intent(context, app.omkar.lockedin.nativeui.NativeMainActivity.class);
            launch.putExtra("start_focus", true);
            view.setOnClickPendingIntent(R.id.widget_start_focus, PendingIntent.getActivity(context, 7101, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            manager.updateAppWidget(id, view);
        }
    }
}
