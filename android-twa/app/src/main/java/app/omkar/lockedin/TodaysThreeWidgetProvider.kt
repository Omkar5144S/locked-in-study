package app.omkar.lockedin

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.omkar.lockedin.nativeui.NativeMainActivity
import app.omkar.lockedin.nativeui.data.DailyMissionEngine
import app.omkar.lockedin.nativeui.data.DailyPyqScheduler
import app.omkar.lockedin.nativeui.data.ExamCountdownLogic
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.chapterAccuracyWithRepoFallback
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TodaysThreeWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent?) {
        super.onReceive(context, intent)
        val action = intent?.action ?: return
        if (action == ACTION_LOG_25M) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            widgetScope.launch {
                try {
                    log25mSession(appCtx)
                    updateAll(appCtx)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        if (action == ACTION_REFRESH ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            widgetScope.launch {
                try {
                    updateAll(appCtx)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        val idsCopy = appWidgetIds.copyOf()
        widgetScope.launch {
            try {
                updateWidgets(appCtx, appWidgetManager, idsCopy)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "app.omkar.lockedin.ACTION_TODAYS_THREE_WIDGET_REFRESH"
        const val ACTION_LOG_25M = "app.omkar.lockedin.ACTION_TODAYS_THREE_LOG_25M"
        const val EXTRA_START_25M = "extra_start_25m"
        private const val REQUEST_CODE_OPEN_TODAY = 7110
        private const val REQUEST_CODE_QUICK_FOCUS = 7111
        private const val REQUEST_CODE_LOG_25M = 7112
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Milestone E3: logs a completed 25m sprint from the widget "+25m" action. */
        internal fun log25mSession(
            context: Context,
            recorder: (Context, Int, String, String) -> Unit = { ctx, mins, subj, mode ->
                StudyHistoryStore.recordSession(ctx = ctx, minutes = mins, subject = subj, mode = mode)
            }
        ) {
            recorder(context, 25, "Focus", "Pomodoro")
        }

        fun formatMissionLines(missions: List<DailyMissionEngine.Mission>): List<String> {
            if (missions.isEmpty()) {
                return listOf(
                    "1. Start a 25m focus sprint",
                    "2. Review due flashcards",
                    "3. Solve 10 PYQs"
                )
            }
            return (0 until 3).map { idx ->
                val m = missions.getOrNull(idx)
                if (m != null) "${idx + 1}. ${m.title} (${m.estimateMinutes}m)" else ""
            }
        }

        fun updateAll(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val ids = manager.getAppWidgetIds(ComponentName(appCtx, TodaysThreeWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                widgetScope.launch { updateWidgets(appCtx, manager, ids) }
            }
        }

        private suspend fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val today = StudyHistoryStore.todayKey()
            val dailyMap = StudyHistoryStore.getDailyMinutesMap(context)
            val minutesToday = dailyMap[today] ?: 0
            val streakDays = StudyHistoryStore.computeCurrentStreak(dailyMap, today)
            val dueCards = runCatching {
                RevisionDeckStore.loadAllDecks(context).sumOf { deck -> ReviewScheduler.dueCards(deck.cards).size }
            }.getOrDefault(0)
            val examDateKey = StudyHistoryStore.getExamDateKey(context)
            val daysToExam = ExamCountdownLogic.daysUntilExam(examDateKey, today)?.toInt()
            val weakChapters = runCatching {
                val qs = PyqBankStore.loadBundled(context)
                chapterAccuracyWithRepoFallback(context, qs)
                    .filter { it.attempted >= 3 }
                    .map { ch ->
                        DailyMissionEngine.ChapterStrength(
                            chapter = ch.chapter,
                            subject = ch.subject,
                            accuracy = ch.correct.toFloat() / ch.attempted.toFloat()
                        )
                    }
            }.getOrDefault(emptyList())
            val missions = DailyMissionEngine.rank(
                DailyMissionEngine.Inputs(
                    minutesToday = minutesToday,
                    streakDays = streakDays,
                    dueCards = dueCards,
                    weakChapters = weakChapters,
                    daysToExam = daysToExam
                )
            )
            val lines = formatMissionLines(missions)

            val openTodayIntent = Intent(context, NativeMainActivity::class.java).apply {
                putExtra(DailyPyqScheduler.EXTRA_OPEN_TODAY, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openTodayPi = PendingIntent.getActivity(
                context,
                REQUEST_CODE_OPEN_TODAY,
                openTodayIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val quickFocusIntent = Intent(context, NativeMainActivity::class.java).apply {
                putExtra("start_focus", true)
                putExtra(EXTRA_START_25M, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val quickFocusPi = PendingIntent.getActivity(
                context,
                REQUEST_CODE_QUICK_FOCUS,
                quickFocusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val log25mIntent = Intent(context, TodaysThreeWidgetProvider::class.java).apply {
                action = ACTION_LOG_25M
            }
            val log25mPi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE_LOG_25M,
                log25mIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_todays_three)
                views.setTextViewText(R.id.widget_mission_1, lines[0])
                views.setTextViewText(R.id.widget_mission_2, lines[1])
                views.setTextViewText(R.id.widget_mission_3, lines[2])
                views.setOnClickPendingIntent(R.id.widget_todays_three_root, openTodayPi)
                views.setOnClickPendingIntent(R.id.widget_todays_quick_focus, quickFocusPi)
                views.setOnClickPendingIntent(R.id.widget_todays_log_25m, log25mPi)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
