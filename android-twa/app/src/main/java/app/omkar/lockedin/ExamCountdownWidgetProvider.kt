package app.omkar.lockedin

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.omkar.lockedin.nativeui.NativeMainActivity
import app.omkar.lockedin.nativeui.data.ExamCountdownLogic
import app.omkar.lockedin.nativeui.data.StudyHistoryStore

class ExamCountdownWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent?) {
        super.onReceive(context, intent)
        val action = intent?.action ?: return
        if (action == ACTION_MIDNIGHT_UPDATE ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            updateAll(context)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
        scheduleMidnightAlarm(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleMidnightAlarm(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelMidnightAlarm(context)
    }

    companion object {
        const val ACTION_MIDNIGHT_UPDATE = "app.omkar.lockedin.ACTION_EXAM_WIDGET_MIDNIGHT_UPDATE"
        private const val REQUEST_CODE_ALARM = 7105
        private const val REQUEST_CODE_CLICK = 7106

        fun updateAll(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, ExamCountdownWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                updateWidgets(appCtx, manager, ids)
                scheduleMidnightAlarm(appCtx)
            }
        }

        private fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val today = StudyHistoryStore.todayKey()
            val examDateKey = StudyHistoryStore.getExamDateKey(context)
            val examLabel = StudyHistoryStore.getExamLabel(context)
            val daysLeft = ExamCountdownLogic.daysUntilExam(examDateKey, today)
            val todayMinutes = StudyHistoryStore.getDailyMinutesMap(context)[today] ?: 0

            val headline = ExamCountdownLogic.formatCountdownHeadline(daysLeft, examLabel)
            val minutesText = ExamCountdownLogic.formatTodayMinutes(todayMinutes)

            val launchIntent = Intent(context, NativeMainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val clickPendingIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE_CLICK,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_exam_countdown)
                views.setTextViewText(R.id.widget_exam_countdown_title, headline)
                views.setTextViewText(R.id.widget_exam_today_minutes, minutesText)
                views.setOnClickPendingIntent(R.id.widget_exam_root, clickPendingIntent)
                manager.updateAppWidget(id, views)
            }
        }

        fun scheduleMidnightAlarm(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = midnightPendingIntent(context)
            val triggerAt = ExamCountdownLogic.nextMidnightTriggerMs(System.currentTimeMillis())
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
            }
        }

        fun cancelMidnightAlarm(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(midnightPendingIntent(context))
        }

        private fun midnightPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, ExamCountdownWidgetProvider::class.java).apply {
                action = ACTION_MIDNIGHT_UPDATE
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
