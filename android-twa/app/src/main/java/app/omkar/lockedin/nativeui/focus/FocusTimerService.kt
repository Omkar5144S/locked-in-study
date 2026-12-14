package app.omkar.lockedin.nativeui.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.NativeMainActivity
import app.omkar.lockedin.nativeui.ui.home.FocusMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Silent Foreground Service displaying a rich live notification bar timer
 * with deterministic progress, chronometer state, and 3 quick actions:
 * Pause / Resume, +1 Q, and Show Bubble / Open.
 */
class FocusTimerService : Service() {

    companion object {
        const val ACTION_START_OR_SYNC = "app.omkar.lockedin.TIMER_SYNC"
        const val ACTION_STOP = "app.omkar.lockedin.TIMER_STOP"
        const val ACTION_TOGGLE_PAUSE = "app.omkar.lockedin.TIMER_TOGGLE_PAUSE"
        const val ACTION_INCREMENT_Q = "app.omkar.lockedin.TIMER_INCREMENT_Q"
        const val ACTION_SHOW_BUBBLE_OR_OPEN = "app.omkar.lockedin.TIMER_SHOW_BUBBLE_OR_OPEN"

        const val CHANNEL_ID = "lockedin_live_timer_channel"
        const val NOTIFICATION_ID = 1002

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
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastRenderedKey: String = ""
    private var isForegroundStarted = false

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()

        serviceScope.launch {
            FocusSessionBridge.snapshot.collectLatest { snap ->
                if (!snap.isActiveSession) {
                    if (isForegroundStarted) {
                        stopTimerForeground()
                    }
                    return@collectLatest
                }
                val renderKey = "${snap.formattedTime}|${snap.isRunning}|${snap.isPaused}|${snap.isPowerBreak}|${snap.powerBreakRemainingMs}|" +
                    "${snap.subjectTag}|${snap.sessionQuestionsSolved}|${snap.overlayHiddenUntilNotificationTap}"
                if (renderKey != lastRenderedKey) {
                    lastRenderedKey = renderKey
                    val notification = buildLiveNotification(snap)
                    if (!isForegroundStarted) {
                        startTimerForeground(notification)
                    } else {
                        val nm = getSystemService(NotificationManager::class.java)
                        nm?.notify(NOTIFICATION_ID, notification)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTimerForeground()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                FocusSessionBridge.dispatchAction(FocusRemoteAction.TogglePauseResume)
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
                    val openIntent = Intent(this, NativeMainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                    }
                    startActivity(openIntent)
                }
            }
        }

        val snap = FocusSessionBridge.snapshot.value
        if (!snap.isActiveSession && intent?.action == ACTION_START_OR_SYNC) {
            // Ensure startForeground contract is satisfied even if session stopped immediately
            startTimerForeground(buildLiveNotification(snap))
            stopTimerForeground()
            return START_NOT_STICKY
        }

        if (!isForegroundStarted) {
            startTimerForeground(buildLiveNotification(snap))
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
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildLiveNotification(snap: FocusSessionSnapshot): Notification {
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val openIntent = Intent(this, NativeMainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val openPendingIntent = PendingIntent.getActivity(this, 10, openIntent, piFlags)

        val pauseResumeIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, FocusTimerService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            piFlags
        )
        val incrementQIntent = PendingIntent.getService(
            this,
            12,
            Intent(this, FocusTimerService::class.java).setAction(ACTION_INCREMENT_Q),
            piFlags
        )
        val showBubbleOrOpenIntent = PendingIntent.getService(
            this,
            13,
            Intent(this, FocusTimerService::class.java).setAction(ACTION_SHOW_BUBBLE_OR_OPEN),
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
        val canShowBubble = (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) &&
            !snap.isAppInForeground && snap.overlayHiddenUntilNotificationTap
        val thirdActionLabel = if (canShowBubble) "Show Bubble" else "Open"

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
                .addAction(Notification.Action.Builder(android.R.drawable.ic_input_add, "+1 Q", incrementQIntent).build())
        }
        builder.addAction(Notification.Action.Builder(android.R.drawable.ic_menu_view, thirdActionLabel, showBubbleOrOpenIntent).build())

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
        isForegroundStarted = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
