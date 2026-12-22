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
import app.omkar.lockedin.nativeui.data.ExamCountdownLogic
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.NativeMainActivity
import app.omkar.lockedin.nativeui.focus.FocusOverlayService
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import androidx.core.content.edit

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
            // H1: never runBlocking on the main thread; finish the broadcast when done.
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    DailyPyqScheduler.showDailyNotification(context)
                    // Schedule tomorrow's reminder
                    DailyPyqScheduler.scheduleDaily(
                        context,
                        PyqBankStore.getDailyReminderHour(context),
                        PyqBankStore.getDailyReminderMinute(context)
                    )
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

object DailyPyqScheduler {
    const val CHANNEL_ID = "daily_pyq_channel"
    const val NOTIFICATION_ID = 1810
    const val EXTRA_OPEN_PYQ_DAILY = "open_pyq_daily"
    const val EXTRA_OPEN_TODAY = "open_today"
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

    /**
     * Milestone B6: updates stored adaptive notification hour and reschedules daily AlarmManager.
     */
    fun setNotificationTime(context: Context, hour: Int) {
        val safeHour = hour.coerceIn(0, 23)
        context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putInt(AdaptiveNotificationLogic.PREF_KEY_ADAPTIVE_HOUR, safeHour) }
        if (PyqBankStore.isDailyReminderEnabled(context)) {
            scheduleDaily(context, safeHour, 0)
        }
    }

    /**
     * Milestone B6: recomputes peak study hour from last 14 days of sessions.
     * Reschedules only when shifted by more than 1 hour from stored adaptive hour.
     */
    fun refreshAdaptiveScheduleIfNeeded(context: Context) {
        if (!PyqBankStore.isDailyReminderEnabled(context)) return
        val today = StudyHistoryStore.todayKey()
        val samples = ArrayList<AdaptiveNotificationLogic.SessionHourSample>()
        val cal = Calendar.getInstance()
        for (offset in 0 until 14) {
            val key = RetentionLogic.addDays(today, -offset)
            for (session in StudyHistoryStore.getSessionsForDate(context, key)) {
                cal.timeInMillis = session.timestampMs
                samples += AdaptiveNotificationLogic.SessionHourSample(
                    hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
                    durationMinutes = session.minutes
                )
            }
        }
        val defaultHour = PyqBankStore.getDailyReminderHour(context)
        val peakHour = AdaptiveNotificationLogic.computePeakHour(samples, defaultHour)
        val prefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        val storedHour = prefs.getInt(AdaptiveNotificationLogic.PREF_KEY_ADAPTIVE_HOUR, -1)
        if (AdaptiveNotificationLogic.shouldReschedule(storedHour, peakHour)) {
            setNotificationTime(context, peakHour)
        }
    }

    suspend fun showDailyNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val today = StudyHistoryStore.todayKey()
        val lastNotified = StudyHistoryStore.getLastDailyNotificationDate(context)
        val lastOpened = StudyHistoryStore.getLastAppOpenedDate(context)
        if (!RetentionLogic.canSendDailyNotification(lastNotified, today, lastOpened)) {
            return
        }

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Study Reminder",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Daily study plan, streak, and PYQ reminders"
        }
        nm.createNotificationChannel(channel)

        val focusPrefs = context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
        val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
        val yesterday = StudyHistoryStore.yesterdayKey()
        val yesterdayMinutes = dailyMap[yesterday] ?: 0
        val currentStreak = StudyHistoryStore.computeCurrentStreak(
            dailyMap,
            today,
            StudyHistoryStore.getRecoveredDates(context)
        )
        val plannedChapters = StudyHistoryStore.getPlannedChaptersToday(context, today)
        val plannedHours = focusPrefs.getInt("daily_goal_hours", 4).coerceIn(1, 16)
        val isSunday = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        val weeklyEnabled = StudyHistoryStore.isWeeklyReportNotificationEnabled(context)
        val streamSubjects = AcademicStreams.getSubjectsForStream(focusPrefs)
        val weeklyReport = if (isSunday && weeklyEnabled) {
            StudyHistoryStore.weeklyReport(context, streamSubjects, today)
        } else {
            null
        }
        val weakestSubject = weeklyReport?.subjectSplit?.minByOrNull { it.minutes }?.subject
            ?: streamSubjects.firstOrNull()
        // H2: resolve a real weakest chapter name for notification copy, never a subject stand-in.
        val weakestChapter = weakestChapterName(context)

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val quiet = NotificationPreferences.quietHours(context)
        if (quiet != null && TodaysThreeLogic.isQuietHour(currentHour, quiet)) return

        val content = RetentionLogic.buildDailyNotificationContent(
            plannedChapters = plannedChapters,
            plannedHours = plannedHours,
            yesterdayMinutes = yesterdayMinutes,
            currentStreak = currentStreak,
            isSunday = isSunday,
            weeklyReportEnabled = weeklyEnabled,
            weeklyTotalMinutes = weeklyReport?.weekMinutes ?: 0,
            weeklyWeakestSubject = weakestSubject
        )

        val todayThree = NotificationPreferences.isTodayThreeEnabled(context)
        val (baseTitle, baseBody) = if (todayThree) {
            TodaysThreeLogic.notificationText(todaySnapshot(context))
        } else {
            content.title to content.body
        }
        val dueCards = runCatching {
            RevisionDeckStore.loadAllDecks(context).sumOf { deck -> ReviewScheduler.dueCards(deck.cards).size }
        }.getOrDefault(0)
        val daysOff = if (!lastOpened.isNullOrBlank()) {
            RetentionLogic.daysBetween(lastOpened, today)
        } else 0
        val regretPrefs = context.getSharedPreferences(StudyHistoryStore.PREFS_NAME, Context.MODE_PRIVATE)
        val regretKey = RegretNudgeLogic.prefKey(today)
        val historyDayCount = dailyMap.count { it.value > 0 }
        val streakAlreadyBroken = currentStreak <= 0 && yesterdayMinutes == 0
        val regretCopy = if (
            RegretNudgeLogic.shouldFire(
                yesterdayMinutes = yesterdayMinutes,
                historyDayCount = historyDayCount,
                streakAlreadyBroken = streakAlreadyBroken,
                alreadySentToday = regretPrefs.getBoolean(regretKey, false)
            )
        ) {
            regretPrefs.edit { putBoolean(regretKey, true) }
            RegretNudgeLogic.regretNudgeCopy(daysOff)
        } else {
            null
        }
        val reengage = RetentionLogic.reengagementCopy(daysOff)
        val digestEnabled = SenseiPreferences.isDailyDigestEnabled(context)
        val richEnabled = SenseiPreferences.isRichNotificationsEnabled(context)
        val daysToExam = ExamCountdownLogic.daysUntilExam(StudyHistoryStore.getExamDateKey(context), today)
        val streakNow = StreakStateProvider.load(context).current

        // L11: Exam countdown milestone nudges (30d, 14d, 7d, 1d — fired once per milestone).
        if (daysToExam != null && daysToExam in ExamNudgeLogic.MILESTONES) {
            val examId = StudyHistoryStore.getExamDateKey(context)
            if (ExamNudgeLogic.shouldSend(context, daysToExam, examId)) {
                val nudge = ExamNudgeLogic.buildNudge(
                    daysLeft = daysToExam,
                    weakestChapter = weakestChapter ?: "your weakest chapter"
                )
                if (nudge != null) {
                    val mockIntent = Intent(context, NativeMainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Study.route)
                    }
                    val mockPi = PendingIntent.getActivity(
                        context, 1820, mockIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val formulaIntent = Intent(context, NativeMainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Notes.route)
                    }
                    val formulaPi = PendingIntent.getActivity(
                        context, 1821, formulaIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val nudgeNotif = Notification.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle(nudge.title)
                        .setContentText(nudge.body)
                        .setStyle(Notification.BigTextStyle().bigText(nudge.body))
                        .setContentIntent(mockPi)
                        .addAction(Notification.Action.Builder(null, "Start mock", mockPi).build())
                        .addAction(Notification.Action.Builder(null, "Formula Bank", formulaPi).build())
                        .setAutoCancel(true)
                        .build()
                    nm.notify(NOTIFICATION_ID + daysToExam, nudgeNotif)
                    ExamNudgeLogic.markSent(context, daysToExam, examId)
                }
            }
        }

        // L12: Daily Digest replaces generic daily reminder when enabled.
        val (notificationTitle, notificationBody) = if (digestEnabled) {
            val parts = buildList {
                if (!weakestChapter.isNullOrBlank()) add("Weak chapter: $weakestChapter")
                add("Due cards: $dueCards")
                if (streakNow > 0) add("Day $streakNow · don't break it")
                if (daysToExam != null && daysToExam in 0..30) add("Exam in ${daysToExam}d")
            }
            val title = if (streakNow > 0) "Day $streakNow · Daily Sensei Digest" else "Daily Sensei Digest"
            title to parts.take(3).joinToString("\n")
        } else {
            regretCopy ?: reengage ?: AdaptiveNotificationLogic.contextAwareCopy(
                dueCards = dueCards,
                weakChapter = weakestChapter,
                defaultTitle = baseTitle,
                defaultBody = baseBody
            )
        }

        val openIntent = Intent(context, NativeMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (digestEnabled || todayThree) {
                putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Focus.route)
                putExtra(EXTRA_OPEN_TODAY, true)
            }
            if (!digestEnabled && !todayThree) when (content.target) {
                DailyNotificationTarget.PYQ_DAILY -> {
                    putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Study.route)
                    putExtra(EXTRA_OPEN_PYQ_DAILY, true)
                }
                DailyNotificationTarget.STUDY_PLAN -> {
                    putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Study.route)
                }
                DailyNotificationTarget.FOCUS,
                DailyNotificationTarget.WEEKLY_REPORT -> {
                    putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Focus.route)
                }
            }
        }
        val contentPi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(notificationTitle)
            .setContentText(notificationBody)
            .setStyle(Notification.BigTextStyle().bigText(notificationBody))
            .setContentIntent(contentPi)
            .setAutoCancel(true)

        // L13: Rich notification quick action for streak retention.
        if (richEnabled && streakNow > 0) {
            val focusIntent = Intent(context, NativeMainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(FocusOverlayService.EXTRA_OPEN_DESTINATION, LockedInDestination.Focus.route)
            }
            val start25mPi = PendingIntent.getActivity(
                context, 1822, focusIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(Notification.Action.Builder(null, "Start 25m", start25mPi).build())
        }

        nm.notify(NOTIFICATION_ID, builder.build())
        StudyHistoryStore.recordDailyNotificationSent(context, today)
    }

    /**
     * H2: computes the weakest chapter name from Room chapter stats with the legacy
     * SP stats as fallback. Returns null when no chapter has attempts (so callers use
     * the default body instead of mislabelling a subject as a chapter).
     */
    private suspend fun weakestChapterName(context: Context): String? {
        val repoChapter = runCatching {
            val container = (context.applicationContext as? app.omkar.lockedin.Application)?.getContainer()
                ?: return@runCatching null
            withTimeoutOrNull(1_500L) {
                container.pyqAttemptRepository.getWeakestChapters(limit = 1).firstOrNull()?.chapter
            }
        }.getOrNull()
        if (!repoChapter.isNullOrBlank()) return repoChapter
        return runCatching {
            val classConfig = ClassLevelFilter.readConfig(context)
            val questions = ClassLevelFilter.filterQuestions(PyqBankStore.loadBundled(context), classConfig)
            val accuracies = PyqBankLogic.chapterAccuracy(questions, PyqBankStore.getStats(context))
            PyqBankLogic.weakestChapters(accuracies, limit = 1).firstOrNull()?.chapter
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** R1: "Today's 3" text comes from the same deterministic engine as the UI. */
    private fun todaySnapshot(context: Context): TodaySnapshot {
        val focusPrefs = context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
        val dueCards = RevisionDeckStore.loadAllDecks(context)
            .sumOf { deck -> ReviewScheduler.dueCards(deck.cards).size }
        val todayKey = StudyHistoryStore.todayKey()
        return TodaySnapshot.build(
            streakDays = focusPrefs.getInt("streak_days", 0),
            minutesToday = focusPrefs.getInt("today_focus_minutes", 0),
            dueCards = dueCards,
            daysToExam = ExamCountdownLogic.daysUntilExam(
                StudyHistoryStore.getExamDateKey(context), todayKey
            ),
            examLabel = StudyHistoryStore.getExamLabel(context)
        )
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
