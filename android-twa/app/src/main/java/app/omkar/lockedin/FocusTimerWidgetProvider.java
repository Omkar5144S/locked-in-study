package app.omkar.lockedin;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import app.omkar.lockedin.nativeui.NativeMainActivity;
import app.omkar.lockedin.nativeui.data.StudyHistoryStore;
import app.omkar.lockedin.nativeui.focus.FocusTimerPersistence;
import app.omkar.lockedin.nativeui.focus.FocusTimerService;
import app.omkar.lockedin.nativeui.focus.FocusWidgetStateResolver;
import app.omkar.lockedin.nativeui.focus.FocusWidgetUiState;
import app.omkar.lockedin.nativeui.focus.PersistedTimerState;

public class FocusTimerWidgetProvider extends AppWidgetProvider {

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && FocusTimerService.ACTION_STATE_CHANGED.equals(intent.getAction())) {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, FocusTimerWidgetProvider.class));
            onUpdate(context, manager, ids);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        int minutes = StudyHistoryStore.INSTANCE.getDailyMinutesMap(context).getOrDefault(today, 0);
        int streak = StudyHistoryStore.INSTANCE.computeCurrentStreak(
                StudyHistoryStore.INSTANCE.getDailyMinutesMap(context),
                today
        );
        PersistedTimerState timer = FocusTimerPersistence.Companion.fromContext(context).restore();
        long now = SystemClock.elapsedRealtime();
        boolean active = timer.getActive() && !timer.isCompleted(now);
        int remainingMinutes = active ? (int) Math.max(1, (timer.remainingSeconds(now) + 59) / 60) : 0;

        FocusWidgetUiState state = FocusWidgetStateResolver.INSTANCE.resolve(
                active,
                remainingMinutes,
                streak,
                minutes
        );

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        for (int id : ids) {
            RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget_focus_timer);
            view.setTextViewText(R.id.widget_focus_stats, state.getTitle());
            view.setTextViewText(R.id.widget_start_focus, state.getPrimaryCta());

            Intent primaryIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(state.getDeepLink()), context, NativeMainActivity.class);
            primaryIntent.putExtra("start_focus", !active);
            primaryIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            view.setOnClickPendingIntent(R.id.widget_start_focus, PendingIntent.getActivity(context, 7101, primaryIntent, flags));
            view.setOnClickPendingIntent(R.id.widget_focus_stats, PendingIntent.getActivity(context, 7102, primaryIntent, flags));

            Intent captureIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(FocusWidgetStateResolver.DEEP_LINK_QUICK_CAPTURE), context, NativeMainActivity.class);
            captureIntent.putExtra("quick_capture", true);
            captureIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            view.setOnClickPendingIntent(R.id.widget_quick_capture, PendingIntent.getActivity(context, 7103, captureIntent, flags));

            manager.updateAppWidget(id, view);
        }
    }
}
