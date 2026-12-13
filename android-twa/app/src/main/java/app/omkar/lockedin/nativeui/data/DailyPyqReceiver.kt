package app.omkar.lockedin.nativeui.data

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.NativeMainActivity
import app.omkar.lockedin.nativeui.focus.FocusOverlayService
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import java.util.Calendar

class DailyPyqReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            if (PyqBankStore.isDailyReminderEnabled(context)) {
                DailyPyqScheduler.scheduleDaily(
                    context,
                    PyqBankStore.getDailyReminderHour(context),
                    PyqBankStore.getDailyReminderMinute(context)
                )
            }
            return
        }

        if (PyqBankStore.isDailyReminderEnabled(context)) {
            DailyPyqScheduler.showDailyNotification(context)
            // Schedule tomorrow's reminder
            DailyPyqScheduler.scheduleDaily(
                context,
                PyqBankStore.getDailyReminderHour(context),
                PyqBankStore.getDailyReminderMinute(context)
            )
        }
    }
}

object DailyPyqScheduler {
    const val CHANNEL_ID = "daily_pyq_channel"
    const val NOTIFICATION_ID = 1810
    const val EXTRA_OPEN_PYQ_DAILY = "open_pyq_daily"
    private const val REQUEST_CODE = 1811

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent(context)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    fun cancelDaily(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(alarmPendingIntent(context))
    }

    fun showDailyNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily PYQ Question",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Daily JEE practice question reminder"
        }
        nm.createNotificationChannel(channel)

        val questions = runCatching { PyqBankStore.loadBundled(context) }.getOrDefault(emptyList())
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val daily = PyqBankLogic.dailyQuestion(questions, dayOfYear)
        val contentText = if (daily != null) {
            "${daily.subject} • ${daily.chapter}: ${daily.q.take(80)}"
        } else {
            "Today's JEE practice question is ready. Keep your streak alive!"
        }

        val openIntent = Intent(context, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Study.route)
            putExtra(EXTRA_OPEN_PYQ_DAILY, true)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Today's PYQ is Ready")
            .setContentText(contentText)
            .setStyle(Notification.BigTextStyle().bigText(contentText))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()

        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailyPyqReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
