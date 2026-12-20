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
import androidx.core.content.edit

class ReviewReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            if (ReviewReminderScheduler.isEnabled(context)) {
                ReviewReminderScheduler.schedule(context)
            }
            return
        }
        if (ReviewReminderScheduler.isEnabled(context)) {
            ReviewReminderScheduler.showDueNotification(context)
            ReviewReminderScheduler.schedule(context)
        }
    }
}

/**
 * Daily due-review reminder. Honest guards: zero due cards, quiet hours,
 * and [RetentionLogic.canSendDailyNotification] all suppress the notification.
 */
object ReviewReminderScheduler {
    const val CHANNEL_ID = "review_due_channel"
    const val NOTIFICATION_ID = 1821
    const val EXTRA_OPEN_REVIEW_HUB = "open_review_hub"
    private const val REQUEST_CODE = 1822
    private const val PREFS_NAME = "review_reminder_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOUR = "hour"
    private const val KEY_MINUTE = "minute"
    private const val KEY_LAST_NOTIFIED = "last_notified_date"
    private const val DEFAULT_HOUR = 19
    private const val DEFAULT_MINUTE = 0

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_ENABLED, enabled) }
    }

    fun schedule(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent(context)
        val hour = prefs(context).getInt(KEY_HOUR, DEFAULT_HOUR).coerceIn(0, 23)
        val minute = prefs(context).getInt(KEY_MINUTE, DEFAULT_MINUTE).coerceIn(0, 59)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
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

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(alarmPendingIntent(context))
    }

    fun showDueNotification(context: Context) {
        if (!isEnabled(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val due = RevisionDeckStore.loadAllDecks(context)
            .sumOf { deck -> ReviewScheduler.dueCards(deck.cards).size }
        if (due <= 0) return

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val quiet = NotificationPreferences.quietHours(context)
        if (quiet != null && TodaysThreeLogic.isQuietHour(currentHour, quiet)) return

        val today = StudyHistoryStore.todayKey()
        val lastNotified = prefs(context).getString(KEY_LAST_NOTIFIED, null)
            ?: StudyHistoryStore.getLastDailyNotificationDate(context)
        val lastOpened = StudyHistoryStore.getLastAppOpenedDate(context)
        if (!RetentionLogic.canSendDailyNotification(lastNotified, today, lastOpened)) return

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Due Reviews",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Spaced-repetition cards that are due" }
        nm.createNotificationChannel(channel)

        val body = "$due card(s) due for revision. Tap to open the Review Hub."
        val openIntent = Intent(context, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Study.route)
            putExtra(EXTRA_OPEN_REVIEW_HUB, true)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Reviews due")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID, notification)
        prefs(context).edit { putString(KEY_LAST_NOTIFIED, today) }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun alarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReviewReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
