package app.omkar.lockedin.nativeui.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.NativeMainActivity
import app.omkar.lockedin.nativeui.data.FirestoreSyncManager
import app.omkar.lockedin.nativeui.ui.home.FocusMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Silent Foreground Service displaying a rich live lock-screen notification bar timer
 * with monotonic elapsedRealtime persistence, Pause/Resume + End actions, deep-link tap,
 * and high-priority background completion alert.
 */
class FocusTimerService : Service() {

    companion object {
        const val ACTION_START_OR_SYNC = "app.omkar.lockedin.TIMER_SYNC"
        const val ACTION_STOP = "app.omkar.lockedin.TIMER_STOP"
        const val ACTION_END = "app.omkar.lockedin.TIMER_END"
        const val ACTION_TOGGLE_PAUSE = "app.omkar.lockedin.TIMER_TOGGLE_PAUSE"
        const val ACTION_INCREMENT_Q = "app.omkar.lockedin.TIMER_INCREMENT_Q"
        const val ACTION_SHOW_BUBBLE_OR_OPEN = "app.omkar.lockedin.TIMER_SHOW_BUBBLE_OR_OPEN"
        const val ACTION_STATE_CHANGED = "app.omkar.lockedin.FOCUS_STATE_CHANGED"

        const val CHANNEL_ID = "lockedin_live_timer_channel"
        const val COMPLETION_CHANNEL_ID = "lockedin_timer_complete_channel"
        const val NOTIFICATION_ID = 1002
        const val COMPLETION_NOTIFICATION_ID = 1003

        const val EXTRA_SESSION_DEEP_LINK = "lockedin://focus?action=resume"

        fun sync(context: Context, isActiveSession: Boolean) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = if (isActiveSession) ACTION_START_OR_SYNC else ACTION_STOP
            }
            try {
                if (isActiveSession && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Exception) {
            }
        }

        fun notifyWidgetStateChanged(context: Context) {
            try {
                context.sendBroadcast(
                    Intent(ACTION_STATE_CHANGED).setPackage(context.packageName)
                )
            } catch (_: Exception) {
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var persistence: FocusTimerPersistence
    private var lastRenderedKey: String = ""
    private var isForegroundStarted = false
    private var completionWatcherJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        persistence = FocusTimerPersistence.fromContext(this)
        ensureNotificationChannel()

        serviceScope.launch {
            FocusSessionBridge.snapshot.collectLatest { snap ->
                if (!snap.isActiveSession) {
                    val persisted = persistence.restore()
                    if (persisted.active) {
                        val elapsed = persisted.elapsedSeconds(SystemClock.elapsedRealtime())
                        if (persisted.isCompleted(SystemClock.elapsedRealtime())) {
                            handleBackgroundCompletion(persisted)
                            return@collectLatest
                        }
                        if (isForegroundStarted) {
                            val notification = buildRestoredNotification(persisted, elapsed)
                            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
                        }
                        return@collectLatest
                    }
                    if (isForegroundStarted) {
                        stopTimerForeground()
                    }
                    return@collectLatest
                }

                // Keep monotonic clock state synced
                val currentPersisted = persistence.restore()
                if (!currentPersisted.active) {
                    val targetMs = if (snap.mode != FocusMode.Stopwatch) {
                        (snap.elapsedMs + snap.remainingMs).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    persistence.start(
                        sessionId = "s_${System.currentTimeMillis()}",
                        targetDurationMs = targetMs,
                        subjectTag = snap.subjectTag.ifBlank { "Focus" }
                    )
                } else if (snap.isPaused && !currentPersisted.paused) {
                    persistence.pause()
                } else if (snap.isRunning && currentPersisted.paused) {
                    persistence.resume()
                }

                val renderKey = "${snap.formattedTime}|${snap.isRunning}|${snap.isPaused}|${snap.isPowerBreak}|${snap.powerBreakRemainingMs}|" +
                    "${snap.subjectTag}|${snap.sessionQuestionsSolved}|${snap.overlayHiddenUntilNotificationTap}"
                if (renderKey != lastRenderedKey) {
                    lastRenderedKey = renderKey
                    val notification = buildLiveNotification(snap)
                    if (!isForegroundStarted) {
                        startTimerForeground(notification)
                    } else {
                        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
                    }
                    notifyWidgetStateChanged(this@FocusTimerService)
                }
            }
        }

        startCompletionWatcher()
    }

    private fun startCompletionWatcher() {
        completionWatcherJob?.cancel()
        completionWatcherJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                persistence.checkAndCompleteIfElapsed(
                    onCompleted = { finished -> handleBackgroundCompletion(finished) }
                )
            }
        }
    }

    private fun handleBackgroundCompletion(finished: PersistedTimerState) {
        try {
            FirestoreSyncManager.notifyLocalWrite(applicationContext, "session")
        } catch (_: Exception) {
        }
        postCompletionNotification(finished)
        notifyWidgetStateChanged(this)
        stopTimerForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                persistence.clear()
                notifyWidgetStateChanged(this)
                stopTimerForeground()
                return START_NOT_STICKY
            }
            ACTION_END -> {
                persistence.clear()
                FocusSessionBridge.dispatchAction(FocusRemoteAction.EndSession)
                try {
                    FirestoreSyncManager.notifyLocalWrite(applicationContext, "session")
                } catch (_: Exception) {
                }
                notifyWidgetStateChanged(this)
                stopTimerForeground()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                val persisted = persistence.restore()
                if (persisted.active) {
                    if (persisted.paused) persistence.resume() else persistence.pause()
                }
                FocusSessionBridge.dispatchAction(FocusRemoteAction.TogglePauseResume)
                notifyWidgetStateChanged(this)
            }
            ACTION_INCREMENT_Q -> {
                FocusSessionBridge.dispatchAction(FocusRemoteAction.IncrementQuestionLap)
            }
            ACTION_SHOW_BUBBLE_OR_OPEN -> {
                val snap = FocusSessionBridge.snapshot.value
                val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
                if (canDraw && !snap.isAppInForeground && snap.overlayHiddenUntilNotificationTap) {
                    FocusSessionBridge.dispatchAction(FocusRemoteAction.ShowOverlayBubble)
                    FocusOverlayService.sync(this)
                } else {
                    startActivity(buildResumeDeepLinkIntent())
                }
            }
        }

        val snap = FocusSessionBridge.snapshot.value
        val persisted = persistence.restore()
        if (!snap.isActiveSession && !persisted.active && intent?.action == ACTION_START_OR_SYNC) {
            startTimerForeground(buildLiveNotification(snap))
            stopTimerForeground()
            return START_NOT_STICKY
        }

        if (!isForegroundStarted) {
            val notification = if (snap.isActiveSession) {
                buildLiveNotification(snap)
            } else {
                buildRestoredNotification(persisted, persisted.elapsedSeconds(SystemClock.elapsedRealtime()))
            }
            startTimerForeground(notification)
        }
        return START_STICKY
    }

    private fun startTimerForeground(notification: Notification) {
        isForegroundStarted = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopTimerForeground() {
        isForegroundStarted = false
        lastRenderedKey = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "LOCKED-IN Live Focus Timer",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silent live countdown, question counter, and quick focus controls."
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            val completeChannel = NotificationChannel(
                COMPLETION_CHANNEL_ID,
                "Session Complete Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority alert when a focus session finishes."
                setShowBadge(true)
            }
            nm.createNotificationChannel(channel)
            nm.createNotificationChannel(completeChannel)
        }
    }

    private fun buildResumeDeepLinkIntent(): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(EXTRA_SESSION_DEEP_LINK), this, NativeMainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
    }

    private fun postCompletionNotification(finished: PersistedTimerState) {
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPendingIntent = PendingIntent.getActivity(this, 20, buildResumeDeepLinkIntent(), piFlags)
        val mins = (finished.targetDurationMs / 60_000L).coerceAtLeast(1L)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, COMPLETION_CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification = builder
            .setContentTitle("Session complete")
            .setContentText("${finished.subjectTag.ifBlank { "Focus" }} • ${mins}m completed")
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentIntent(openPendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_ALARM)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(COMPLETION_NOTIFICATION_ID, notification)
    }

    private fun buildRestoredNotification(persisted: PersistedTimerState, elapsedSeconds: Long): Notification {
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPendingIntent = PendingIntent.getActivity(this, 10, buildResumeDeepLinkIntent(), piFlags)
        val pauseResumeIntent = PendingIntent.getService(
            this, 11, Intent(this, FocusTimerService::class.java).setAction(ACTION_TOGGLE_PAUSE), piFlags
        )
        val endIntent = PendingIntent.getService(
            this, 14, Intent(this, FocusTimerService::class.java).setAction(ACTION_END), piFlags
        )
        val mins = elapsedSeconds / 60L
        val secs = elapsedSeconds % 60L
        val label = String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        val pauseLabel = if (persisted.paused) "Resume" else "Pause"
        val pauseIcon = if (persisted.paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(if (persisted.paused) "LOCKED-IN • Paused" else "LOCKED-IN • Focusing")
            .setContentText("$label elapsed • ${persisted.subjectTag.ifBlank { "Focus" }}")
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .addAction(Notification.Action.Builder(pauseIcon, pauseLabel, pauseResumeIntent).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "End", endIntent).build())
            .build()
    }

    private fun buildLiveNotification(snap: FocusSessionSnapshot): Notification {
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPendingIntent = PendingIntent.getActivity(this, 10, buildResumeDeepLinkIntent(), piFlags)

        val pauseResumeIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, FocusTimerService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            piFlags
        )
        val endIntent = PendingIntent.getService(
            this,
            14,
            Intent(this, FocusTimerService::class.java).setAction(ACTION_END),
            piFlags
        )

        val subjectLabel = snap.subjectTag.ifBlank { "Focus" }
        val statusSuffix = if (snap.mode == FocusMode.Stopwatch) "elapsed" else "left"
        val title = when {
            snap.isPowerBreak -> "LOCKED-IN • Break"
            snap.isPaused -> "LOCKED-IN • Paused"
            else -> "LOCKED-IN • Focusing"
        }
        val breakSeconds = ((snap.powerBreakRemainingMs.coerceAtLeast(0L) + 999L) / 1000L)
        val breakLabel = String.format(java.util.Locale.US, "%02d:%02d", breakSeconds / 60L, breakSeconds % 60L)
        val contentText = if (snap.isPowerBreak) "Break: $breakLabel remaining"
        else "${snap.formattedTime} $statusSuffix • $subjectLabel • ${snap.sessionQuestionsSolved} Qs solved"

        val progressMax = 1000
        val progressCurrent = (snap.progress * progressMax).toInt().coerceIn(0, progressMax)
        val indeterminate = snap.mode == FocusMode.Stopwatch

        val pauseLabel = if (snap.isRunning) "Pause" else "Resume"
        val pauseIcon = if (snap.isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setContentTitle(title)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setProgress(progressMax, if (snap.isPowerBreak) 0 else progressCurrent, indeterminate && !snap.isPowerBreak)

        if (!snap.isPowerBreak) {
            builder
                .addAction(Notification.Action.Builder(pauseIcon, pauseLabel, pauseResumeIntent).build())
                .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "End", endIntent).build())
        } else {
            builder.addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "End", endIntent).build())
        }

        if (snap.isPowerBreak) {
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(true)
            builder.setWhen(System.currentTimeMillis() + snap.powerBreakRemainingMs.coerceAtLeast(0L))
        } else if (snap.isRunning && snap.mode != FocusMode.Stopwatch) {
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(true)
            builder.setWhen(System.currentTimeMillis() + snap.remainingMs.coerceAtLeast(0L))
        } else if (snap.isRunning && snap.mode == FocusMode.Stopwatch) {
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(false)
            builder.setWhen(System.currentTimeMillis() - snap.elapsedMs.coerceAtLeast(0L))
        } else {
            builder.setUsesChronometer(false)
        }

        return builder.build()
    }

    override fun onDestroy() {
        completionWatcherJob?.cancel()
        isForegroundStarted = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
