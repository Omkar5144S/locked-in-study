package app.omkar.lockedin.nativeui.habits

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
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import java.util.Calendar
import java.util.Locale

enum class HabitNotificationKind(val action: String) {
    MORNING("app.omkar.lockedin.HABIT_MORNING_DIGEST"),
    EVENING("app.omkar.lockedin.HABIT_EVENING_NUDGE")
}

/**
 * Pure JVM-testable policy for G3 notification cadence:
 * - Quiet hours: 22:00–07:00 suppressed
 * - Per-day cap: max 3 notifications/day
 * - Copy rules for morning digest & evening streak nudge
 */
object HabitNotificationPolicy {
    const val PREFS_NAME = "lockedin_habit_notif_prefs"
    const val KEY_MORNING_ENABLED = "notif_morning_enabled"
    const val KEY_MORNING_TIME = "notif_morning_time"
    const val KEY_EVENING_ENABLED = "notif_evening_enabled"
    const val KEY_EVENING_TIME = "notif_evening_time"
    const val KEY_DAILY_COUNT_DATE = "notif_daily_count_date"
    const val KEY_DAILY_COUNT = "notif_daily_count"
    const val KEY_LAST_MORNING_SHOWN_DATE = "notif_last_morning_shown_date"
    const val KEY_LAST_EVENING_SHOWN_DATE = "notif_last_evening_shown_date"

    const val DEFAULT_MORNING_TIME = "08:00"
    const val DEFAULT_EVENING_TIME = "20:00"
    const val MAX_PER_DAY = 3

    const val CHANNEL_STUDY_REMINDERS = "study_reminders"
    const val CHANNEL_STREAK_ALERTS = "streak_alerts"
    const val EXTRA_OPEN_HABIT_DEST = "open_habit_dest"
    const val DEST_TODAY_HUB = "today_hub"
    const val DEST_FOCUS = "focus"

    fun isQuietHour(hourOfDay: Int): Boolean = hourOfDay >= 22 || hourOfDay < 7

    fun canSendNow(sentToday: Int, hourOfDay: Int, maxPerDay: Int = MAX_PER_DAY): Boolean =
        !isQuietHour(hourOfDay) && sentToday < maxPerDay

    fun parseTime(raw: String?, defaultHour: Int, defaultMinute: Int): Pair<Int, Int> {
        if (raw.isNullOrBlank()) return defaultHour.coerceIn(0, 23) to defaultMinute.coerceIn(0, 59)
        val parts = raw.trim().split(":")
        if (parts.size != 2) return defaultHour.coerceIn(0, 23) to defaultMinute.coerceIn(0, 59)
        val h = parts[0].toIntOrNull()?.coerceIn(0, 23) ?: defaultHour
        val m = parts[1].toIntOrNull()?.coerceIn(0, 59) ?: defaultMinute
        return h to m
    }

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun buildMorningCopy(dueCards: Int, streakDays: Int): Pair<String, String>? = when {
        dueCards > 0 -> "LOCKED-IN Morning" to "$dueCards cards due today. 2 minutes."
        streakDays > 0 -> "LOCKED-IN Morning" to "Don't break your $streakDays-day streak."
        else -> null
    }

    fun buildEveningCopy(studiedToday: Boolean, streakDays: Int): Pair<String, String>? = when {
        studiedToday -> null
        streakDays > 0 -> "Streak at risk" to "$streakDays-day streak at risk. 5 minutes?"
        else -> "Evening check-in" to "Quick 5-minute focus session tonight?"
    }

    fun isPastScheduledTime(
        nowHour: Int,
        nowMinute: Int,
        scheduledHour: Int,
        scheduledMinute: Int
    ): Boolean = (nowHour > scheduledHour) || (nowHour == scheduledHour && nowMinute >= scheduledMinute)

    fun shouldCatchUp(
        enabled: Boolean,
        alreadyShownToday: Boolean,
        sentToday: Int,
        nowHour: Int,
        nowMinute: Int,
        scheduledHour: Int,
        scheduledMinute: Int
    ): Boolean = enabled &&
        !alreadyShownToday &&
        canSendNow(sentToday, nowHour) &&
        isPastScheduledTime(nowHour, nowMinute, scheduledHour, scheduledMinute)

    fun nextTriggerMillis(hour: Int, minute: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }
}

class HabitNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED, "android.intent.action.QUICKBOOT_POWERON" -> {
                HabitNotificationScheduler.rescheduleAll(context)
            }
            HabitNotificationKind.MORNING.action -> {
                HabitNotificationScheduler.showMorningDigest(context)
                HabitNotificationScheduler.scheduleMorning(context)
            }
            HabitNotificationKind.EVENING.action -> {
                HabitNotificationScheduler.showEveningNudge(context)
                HabitNotificationScheduler.scheduleEvening(context)
            }
        }
    }
}

/**
 * AlarmManager-based notification scheduler (fallback path — WorkManager is not a project dependency).
 */
object HabitNotificationScheduler {
    private const val RC_MORNING = 34161
    private const val RC_EVENING = 34162
    private const val NOTIF_ID_MORNING = 34163
    private const val NOTIF_ID_EVENING = 34164

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(HabitNotificationPolicy.PREFS_NAME, Context.MODE_PRIVATE)

    fun isMorningEnabled(context: Context): Boolean =
        prefs(context).getBoolean(HabitNotificationPolicy.KEY_MORNING_ENABLED, true)

    fun setMorningEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(HabitNotificationPolicy.KEY_MORNING_ENABLED, enabled) }
        if (enabled) scheduleMorning(context) else cancelMorning(context)
    }

    fun getMorningTime(context: Context): String =
        prefs(context).getString(HabitNotificationPolicy.KEY_MORNING_TIME, HabitNotificationPolicy.DEFAULT_MORNING_TIME)
            ?: HabitNotificationPolicy.DEFAULT_MORNING_TIME

    fun setMorningTime(context: Context, hour: Int, minute: Int) {
        prefs(context).edit {
            putString(HabitNotificationPolicy.KEY_MORNING_TIME, HabitNotificationPolicy.formatTime(hour, minute))
        }
        cancelMorning(context)
        if (isMorningEnabled(context)) scheduleMorning(context)
    }

    fun isEveningEnabled(context: Context): Boolean =
        prefs(context).getBoolean(HabitNotificationPolicy.KEY_EVENING_ENABLED, true)

    fun setEveningEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(HabitNotificationPolicy.KEY_EVENING_ENABLED, enabled) }
        if (enabled) scheduleEvening(context) else cancelEvening(context)
    }

    fun getEveningTime(context: Context): String =
        prefs(context).getString(HabitNotificationPolicy.KEY_EVENING_TIME, HabitNotificationPolicy.DEFAULT_EVENING_TIME)
            ?: HabitNotificationPolicy.DEFAULT_EVENING_TIME

    fun setEveningTime(context: Context, hour: Int, minute: Int) {
        prefs(context).edit {
            putString(HabitNotificationPolicy.KEY_EVENING_TIME, HabitNotificationPolicy.formatTime(hour, minute))
        }
        cancelEvening(context)
        if (isEveningEnabled(context)) scheduleEvening(context)
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                HabitNotificationPolicy.CHANNEL_STUDY_REMINDERS,
                context.getString(R.string.notif_channel_study_reminders),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_study_reminders_desc)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                HabitNotificationPolicy.CHANNEL_STREAK_ALERTS,
                context.getString(R.string.notif_channel_streak_alerts),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_streak_alerts_desc)
            }
        )
    }

    fun rescheduleAll(context: Context) {
        ensureChannels(context)
        cancelMorning(context)
        cancelEvening(context)
        if (isMorningEnabled(context)) scheduleMorning(context)
        if (isEveningEnabled(context)) scheduleEvening(context)
    }

    /**
     * Missed-day/window catch-up invoked on app open so process death or quiet-hour skips
     * do not silently drop today's digest or evening nudge. Respects quiet hours & daily cap.
     */
    fun catchUpMissed(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val today = StudyHistoryStore.todayKey()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val nowHour = cal.get(Calendar.HOUR_OF_DAY)
        val nowMinute = cal.get(Calendar.MINUTE)
        val p = prefs(context)
        val sentToday = sentCountToday(context, today)
        val (mH, mM) = HabitNotificationPolicy.parseTime(getMorningTime(context), 8, 0)
        val morningShown = p.getString(HabitNotificationPolicy.KEY_LAST_MORNING_SHOWN_DATE, null) == today
        if (HabitNotificationPolicy.shouldCatchUp(
                enabled = isMorningEnabled(context),
                alreadyShownToday = morningShown,
                sentToday = sentToday,
                nowHour = nowHour,
                nowMinute = nowMinute,
                scheduledHour = mH,
                scheduledMinute = mM
            )
        ) {
            showMorningDigest(context)
        }
        val (eH, eM) = HabitNotificationPolicy.parseTime(getEveningTime(context), 20, 0)
        val eveningShown = p.getString(HabitNotificationPolicy.KEY_LAST_EVENING_SHOWN_DATE, null) == today
        if (HabitNotificationPolicy.shouldCatchUp(
                enabled = isEveningEnabled(context),
                alreadyShownToday = eveningShown,
                sentToday = sentCountToday(context, today),
                nowHour = nowHour,
                nowMinute = nowMinute,
                scheduledHour = eH,
                scheduledMinute = eM
            )
        ) {
            showEveningNudge(context)
        }
    }

    fun scheduleMorning(context: Context) {
        val (h, m) = HabitNotificationPolicy.parseTime(getMorningTime(context), 8, 0)
        scheduleAlarm(context, HabitNotificationKind.MORNING, RC_MORNING, h, m)
    }

    fun scheduleEvening(context: Context) {
        val (h, m) = HabitNotificationPolicy.parseTime(getEveningTime(context), 20, 0)
        scheduleAlarm(context, HabitNotificationKind.EVENING, RC_EVENING, h, m)
    }

    fun cancelMorning(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(receiverPendingIntent(context, HabitNotificationKind.MORNING, RC_MORNING))
    }

    fun cancelEvening(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(receiverPendingIntent(context, HabitNotificationKind.EVENING, RC_EVENING))
    }

    private fun scheduleAlarm(
        context: Context,
        kind: HabitNotificationKind,
        requestCode: Int,
        hour: Int,
        minute: Int
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = receiverPendingIntent(context, kind, requestCode)
        val triggerAt = HabitNotificationPolicy.nextTriggerMillis(hour, minute)
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    private fun receiverPendingIntent(
        context: Context,
        kind: HabitNotificationKind,
        requestCode: Int
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, HabitNotificationReceiver::class.java).apply { action = kind.action },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun sentCountToday(context: Context, today: String): Int {
        val p = prefs(context)
        return if (p.getString(HabitNotificationPolicy.KEY_DAILY_COUNT_DATE, null) == today) {
            p.getInt(HabitNotificationPolicy.KEY_DAILY_COUNT, 0)
        } else 0
    }

    private fun incrementSentToday(context: Context, today: String) {
        val next = sentCountToday(context, today) + 1
        prefs(context).edit {
            putString(HabitNotificationPolicy.KEY_DAILY_COUNT_DATE, today)
            putInt(HabitNotificationPolicy.KEY_DAILY_COUNT, next)
        }
    }

    fun showMorningDigest(context: Context) {
        if (!isMorningEnabled(context) || !hasPermission(context)) return
        val today = StudyHistoryStore.todayKey()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (!HabitNotificationPolicy.canSendNow(sentCountToday(context, today), hour)) return

        val dueCards = RevisionDeckStore.loadAllDecks(context)
            .sumOf { ReviewScheduler.dueCards(it.cards).size }
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
        val streak = StudyHistoryStore.computeCurrentStreak(dailyMap, today, StudyHistoryStore.getRecoveredDates(context))
        val (title, body) = HabitNotificationPolicy.buildMorningCopy(dueCards, streak) ?: return

        ensureChannels(context)
        postNotification(
            context = context,
            channelId = HabitNotificationPolicy.CHANNEL_STUDY_REMINDERS,
            notifId = NOTIF_ID_MORNING,
            title = title,
            body = body,
            destExtra = HabitNotificationPolicy.DEST_TODAY_HUB
        )
        prefs(context).edit { putString(HabitNotificationPolicy.KEY_LAST_MORNING_SHOWN_DATE, today) }
        incrementSentToday(context, today)
    }

    fun showEveningNudge(context: Context) {
        if (!isEveningEnabled(context) || !hasPermission(context)) return
        val today = StudyHistoryStore.todayKey()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (!HabitNotificationPolicy.canSendNow(sentCountToday(context, today), hour)) return

        val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
        val studiedToday = (dailyMap[today] ?: 0) > 0
        val streak = StudyHistoryStore.computeCurrentStreak(dailyMap, today, StudyHistoryStore.getRecoveredDates(context))
        val (title, body) = HabitNotificationPolicy.buildEveningCopy(studiedToday, streak) ?: return

        ensureChannels(context)
        postNotification(
            context = context,
            channelId = HabitNotificationPolicy.CHANNEL_STREAK_ALERTS,
            notifId = NOTIF_ID_EVENING,
            title = title,
            body = body,
            destExtra = HabitNotificationPolicy.DEST_FOCUS
        )
        prefs(context).edit { putString(HabitNotificationPolicy.KEY_LAST_EVENING_SHOWN_DATE, today) }
        incrementSentToday(context, today)
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notifId: Int,
        title: String,
        body: String,
        destExtra: String
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val openIntent = Intent(context, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(HabitNotificationPolicy.EXTRA_OPEN_HABIT_DEST, destExtra)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()
        nm.notify(notifId, notification)
    }
}
