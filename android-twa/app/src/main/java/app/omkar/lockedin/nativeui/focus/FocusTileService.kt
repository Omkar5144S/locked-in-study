package app.omkar.lockedin.nativeui.focus

import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.omkar.lockedin.FocusConfigStore
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.FocusSessionStore
import app.omkar.lockedin.nativeui.ui.home.FocusMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Quick Settings tile:
 * - Tap to start a 25-minute Pomodoro focus session (or toggle pause/resume if active).
 * - Long-press opens NativeMainActivity via QS_TILE_PREFERENCES.
 * - Displays remaining time in the tile subtitle (API 29+) when active.
 */
class FocusTileService : TileService() {

    companion object {
        const val QUICK_FOCUS_MINUTES = 25
        const val QUICK_FOCUS_MS = QUICK_FOCUS_MINUTES * 60_000L

        fun formatTileSubtitle(isActive: Boolean, isPaused: Boolean, formattedTime: String): String = when {
            isActive && isPaused -> "Paused · $formattedTime"
            isActive -> "$formattedTime left"
            else -> "Start 25 min focus"
        }

        fun startQuickFocusSession(context: Context) {
            val nowElapsed = SystemClock.elapsedRealtime()
            val nowWall = System.currentTimeMillis()
            val anchor = FocusSessionStore.Anchor(
                mode = FocusMode.Pomodoro.name,
                totalDurationMs = QUICK_FOCUS_MS,
                remainingMs = QUICK_FOCUS_MS,
                elapsedMs = 0L,
                isRunning = true,
                isPaused = false,
                isPowerBreak = false,
                anchorElapsedRealtimeMs = nowElapsed,
                anchorWallMs = nowWall
            )
            FocusSessionStore.save(context, anchor)
            FocusConfigStore.startSession(context, QUICK_FOCUS_MINUTES, QUICK_FOCUS_MINUTES * 60, null)
            FocusSessionBridge.updateFromFocusState(
                mode = FocusMode.Pomodoro,
                totalDurationMs = QUICK_FOCUS_MS,
                remainingMs = QUICK_FOCUS_MS,
                elapsedMs = 0L,
                progress = 0f,
                formattedTime = "25:00",
                isRunning = true,
                isPaused = false,
                subjectTag = anchor.subjectTag,
                sessionQuestionsSolved = 0,
                questionLapElapsedMs = 0L,
                sessionMistakeNotesCount = 0,
                floatingHudEnabled = true,
                strictModeEnabled = false
            )
            FocusTimerService.sync(context, isActiveSession = true)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var listenJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        listenJob?.cancel()
        listenJob = scope.launch {
            FocusSessionBridge.snapshot.collectLatest { snap ->
                updateTile(snap)
            }
        }
    }

    override fun onStopListening() {
        listenJob?.cancel()
        listenJob = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val snap = FocusSessionBridge.snapshot.value
        val saved = FocusSessionStore.load(this)
        if (snap.isActiveSession) {
            FocusSessionBridge.dispatchAction(FocusRemoteAction.TogglePauseResume)
        } else if (saved != null && saved.isResumable) {
            FocusTimerService.sync(this, isActiveSession = true)
        } else {
            startQuickFocusSession(this)
        }
        updateTile(FocusSessionBridge.snapshot.value)
    }

    private fun updateTile(snap: FocusSessionSnapshot) {
        val tile = qsTile ?: return
        val saved = FocusSessionStore.load(this)
        val active = snap.isActiveSession || (saved?.isResumable == true)
        val paused = if (snap.isActiveSession) snap.isPaused else (saved?.isPaused == true)
        val timeText = if (snap.isActiveSession) snap.formattedTime else "25:00"

        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Focus 25m"
        tile.icon = Icon.createWithResource(this, R.drawable.ic_notification_icon)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = formatTileSubtitle(active, paused, timeText)
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        listenJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }
}
