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
import androidx.core.content.edit
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.NativeMainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * v3.3.0.4 Group 2: Daily body check-in reminder receiver.
 * Reuses AlarmManager + DailyPyqScheduler.CHANNEL_ID (no extra WorkManager dependency).
 * Skips notification if today's `body_checkins` row already exists.
 */
class BodyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            if (BodyReminderScheduler.isEnabled(context)) {
                BodyReminderScheduler.scheduleDaily(
                    context,
                    BodyReminderScheduler.getHour(context),
                    BodyReminderScheduler.getMinute(context)
                )
            }
            return
        }

        if (!BodyReminderScheduler.isEnabled(context)) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (BodyReminderScheduler.shouldFireReminder(context)) {
                    BodyReminderScheduler.showReminderNotification(context)
                }
                BodyReminderScheduler.scheduleDaily(
                    context,
                    BodyReminderScheduler.getHour(context),
                    BodyReminderScheduler.getMinute(context)
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object BodyReminderScheduler {
    const val PREFS_NAME = "lockedin_body_prefs"
    const val KEY_REMINDER_ENABLED = "body_reminder_enabled"
    const val KEY_REMINDER_HOUR = "body_reminder_hour"
    const val KEY_REMINDER_MINUTE = "body_reminder_minute"
    const val DEFAULT_HOUR = 21
    const val DEFAULT_MINUTE = 0
    const val NOTIFICATION_ID = 1820
    private const val REQUEST_CODE = 1821
    const val EXTRA_OPEN_BODY_CHECKIN = "open_body_checkin"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_REMINDER_ENABLED, false)

    fun getHour(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_REMINDER_HOUR, DEFAULT_HOUR)
            .coerceIn(0, 23)

    fun getMinute(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_REMINDER_MINUTE, DEFAULT_MINUTE)
            .coerceIn(0, 59)

    fun formatTime(hour: Int, minute: Int): String =
        "%02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_REMINDER_ENABLED, enabled)
        }
        if (enabled) {
            scheduleDaily(context, getHour(context), getMinute(context))
        } else {
            cancelDaily(context)
        }
    }

    fun setTime(context: Context, hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putInt(KEY_REMINDER_HOUR, h)
            putInt(KEY_REMINDER_MINUTE, m)
        }
        if (isEnabled(context)) {
            scheduleDaily(context, h, m)
        }
    }

    /** Returns true only when reminder is enabled and today has no body_checkins row yet. */
    suspend fun shouldFireReminder(
        context: Context,
        todayKey: String = BodyLogic.todayDateKey()
    ): Boolean {
        if (!isEnabled(context)) return false
        return !BodyRepository.hasCheckInForDate(context, todayKey)
    }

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
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        }
    }

    fun cancelDaily(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(alarmPendingIntent(context))
    }

    fun showReminderNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = DailyPyqScheduler.CHANNEL_ID
        if (nm.getNotificationChannel(channelId) == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    context.getString(R.string.daily_pyq_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val openIntent = Intent(context, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_BODY_CHECKIN, true)
        }
        val openPi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = Notification.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.body_reminder_notif_title))
            .setContentText(context.getString(R.string.body_reminder_notif_body))
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, notif)
    }

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BodyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
