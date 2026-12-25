package app.omkar.lockedin.nativeui.focus

import android.animation.ValueAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.omkar.lockedin.nativeui.NativeMainActivity
import app.omkar.lockedin.nativeui.audio.SoundscapeController
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.rememberMotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Floating WindowManager overlay service hosting the Futuristic Radial HUD:
 * - Docked 60dp edge orb with horizontal edge-snapping when LOCKED-IN is backgrounded.
 * - Expanded 6-node radial wheel with rotary & up/down hold-drag selection.
 */
enum class FocusOverlayMode { DOCKED, QUICK_CARD, CENTER_RING }

class FocusOverlayService : Service() {

    companion object {
        const val ACTION_SHOW_OR_SYNC = "app.omkar.lockedin.OVERLAY_SYNC"
        const val ACTION_STOP = "app.omkar.lockedin.OVERLAY_STOP"
        const val EXTRA_OPEN_DESTINATION = "open_destination"

        fun sync(context: Context) {
            val snapshot = FocusSessionBridge.snapshot.value
            val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
            val shouldRun = snapshot.isActiveSession && canDraw && snapshot.floatingHudEnabled
            val intent = Intent(context, FocusOverlayService::class.java).apply {
                action = if (shouldRun) ACTION_SHOW_OR_SYNC else ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var snapAnimator: ValueAnimator? = null

    private var overlayMode by mutableStateOf(FocusOverlayMode.DOCKED)
    private var dockedX = 0
    private var dockedY = 0
    private var dockWidthPx = 0
    private var dockHeightPx = 0
    private var screenWidthPx = 1080
    private var screenHeightPx = 1920

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val dm = resources.displayMetrics
        screenWidthPx = dm.widthPixels
        screenHeightPx = dm.heightPixels
        dockWidthPx = (124f * dm.density).roundToInt()
        dockHeightPx = (52f * dm.density).roundToInt()
        dockedX = screenWidthPx - dockWidthPx
        dockedY = (screenHeightPx * 0.30f).roundToInt()

        serviceScope.launch {
            FocusSessionBridge.snapshot.collectLatest { snap ->
                val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this@FocusOverlayService)
                val shouldShow = snap.isActiveSession &&
                    !snap.isAppInForeground &&
                    snap.floatingHudEnabled &&
                    !snap.overlayHiddenUntilNotificationTap &&
                    canDraw

                if (shouldShow) {
                    ensureOverlayAttached()
                } else {
                    overlayMode = FocusOverlayMode.DOCKED
                    detachOverlay()
                    if (!snap.isActiveSession) {
                        stopSelf()
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            overlayMode = FocusOverlayMode.DOCKED
            detachOverlay()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun ensureOverlayAttached() {
        if (overlayView != null) return
        val wm = windowManager ?: return
        val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
        if (!canDraw) return

        val owner = OverlayLifecycleOwner().also {
            it.onCreate()
            it.onResume()
        }
        lifecycleOwner = owner

        val params = WindowManager.LayoutParams(
            dockWidthPx,
            dockHeightPx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dockedX
            y = dockedY
        }
        layoutParams = params

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                CompositionLocalProvider(
                    LocalReducedMotion provides (rememberMotionDurationScale() == 0f)
                ) {
                    val snap by FocusSessionBridge.snapshot.collectAsStateWithLifecycle()
                    val soundState by SoundscapeController.state.collectAsStateWithLifecycle()

                    when (overlayMode) {
                        FocusOverlayMode.DOCKED -> {
                            DockedFocusOrb(
                                snapshot = snap,
                                onDragDelta = { dx, dy ->
                                    moveDockedOrb(dx, dy)
                                },
                                onDragFinished = {
                                    snapToHorizontalEdge()
                                },
                                onSingleTapRequested = {
                                    switchOverlayMode(FocusOverlayMode.QUICK_CARD)
                                },
                                onLongPressRequested = {
                                    switchOverlayMode(FocusOverlayMode.CENTER_RING)
                                }
                            )
                        }
                        FocusOverlayMode.QUICK_CARD -> {
                            FloatingQuickControlCard(
                                snapshot = snap,
                                dockedX = dockedX,
                                dockedY = dockedY,
                                screenWidthPx = screenWidthPx,
                                screenHeightPx = screenHeightPx,
                                onPauseResume = {
                                    FocusSessionBridge.dispatchAction(FocusRemoteAction.TogglePauseResume)
                                },
                                onAddFiveMinutes = {
                                    FocusSessionBridge.dispatchAction(FocusRemoteAction.AddFiveMinutes)
                                },
                                onQuickMistakeNote = {
                                    FocusSessionBridge.dispatchAction(
                                        FocusRemoteAction.FlagMistake("Quick Mistake @ ${snap.formattedTime}")
                                    )
                                    switchOverlayMode(FocusOverlayMode.DOCKED)
                                },
                                onReturnToApp = {
                                    executeHudAction(RadialHudAction.OPEN_APP, snap)
                                    switchOverlayMode(FocusOverlayMode.DOCKED)
                                },
                                onDismiss = { switchOverlayMode(FocusOverlayMode.DOCKED) }
                            )
                        }
                        FocusOverlayMode.CENTER_RING -> {
                            CenterFocusRingOverlay(
                                snapshot = snap,
                                isSoundscapePlaying = soundState.isPlaying,
                                startOffsetX = dockedX + dockWidthPx / 2f - screenWidthPx / 2f,
                                startOffsetY = dockedY + dockHeightPx / 2f - screenHeightPx / 2f,
                                onToggleStrictBlocker = {
                                    FocusSessionBridge.dispatchAction(FocusRemoteAction.ToggleStrictBlocker)
                                },
                                onPauseResume = {
                                    FocusSessionBridge.dispatchAction(FocusRemoteAction.TogglePauseResume)
                                },
                                onDragReleaseToEdge = { releaseScreenX, releaseScreenY ->
                                    val targetEdgeX = if (releaseScreenX < screenWidthPx / 2f) 0 else (screenWidthPx - dockWidthPx).coerceAtLeast(0)
                                    dockedX = targetEdgeX
                                    dockedY = (releaseScreenY.roundToInt() - dockHeightPx / 2).coerceIn(0, (screenHeightPx - dockHeightPx).coerceAtLeast(0))
                                    switchOverlayMode(FocusOverlayMode.DOCKED)
                                },
                                onCollapse = { switchOverlayMode(FocusOverlayMode.DOCKED) }
                            )
                        }
                    }
                }
            }
        }

        try {
            wm.addView(composeView, params)
            overlayView = composeView
        } catch (_: Exception) {
            owner.onDestroy()
            lifecycleOwner = null
            overlayView = null
            layoutParams = null
        }
    }

    private fun switchOverlayMode(mode: FocusOverlayMode) {
        if (overlayMode == mode) return
        overlayMode = mode
        val wm = windowManager ?: return
        val view = overlayView ?: return
        val params = layoutParams ?: return
        snapAnimator?.cancel()

        if (mode != FocusOverlayMode.DOCKED) {
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = WindowManager.LayoutParams.MATCH_PARENT
            params.x = 0
            params.y = 0
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            params.width = dockWidthPx
            params.height = dockHeightPx
            params.x = dockedX
            params.y = dockedY
            params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }
        try {
            wm.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun moveDockedOrb(dx: Float, dy: Float) {
        val wm = windowManager ?: return
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (overlayMode != FocusOverlayMode.DOCKED) return

        snapAnimator?.cancel()
        val dm = resources.displayMetrics
        screenWidthPx = dm.widthPixels
        screenHeightPx = dm.heightPixels

        dockedX = (dockedX + dx.roundToInt()).coerceIn(0, (screenWidthPx - dockWidthPx).coerceAtLeast(0))
        dockedY = (dockedY + dy.roundToInt()).coerceIn(0, (screenHeightPx - dockHeightPx).coerceAtLeast(0))
        params.x = dockedX
        params.y = dockedY
        try {
            wm.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun snapToHorizontalEdge() {
        val wm = windowManager ?: return
        val view = overlayView ?: return
        val params = layoutParams ?: return
        if (overlayMode != FocusOverlayMode.DOCKED) return

        val dm = resources.displayMetrics
        screenWidthPx = dm.widthPixels
        val margin = (8f * dm.density).roundToInt()
        val maxX = (screenWidthPx - dockWidthPx - margin).coerceAtLeast(margin)
        val targetX = if (dockedX + dockWidthPx / 2 < screenWidthPx / 2) margin else maxX

        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(dockedX, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                dockedX = anim.animatedValue as Int
                params.x = dockedX
                try {
                    if (overlayView != null) {
                        wm.updateViewLayout(view, params)
                    }
                } catch (_: Exception) {
                }
            }
            start()
        }
    }

    private fun executeHudAction(action: RadialHudAction, snapshot: FocusSessionSnapshot) {
        when (action) {
            RadialHudAction.PAUSE_RESUME ->
                FocusSessionBridge.dispatchAction(FocusRemoteAction.TogglePauseResume)
            RadialHudAction.INCREMENT_QUESTION ->
                FocusSessionBridge.dispatchAction(FocusRemoteAction.IncrementQuestionLap)
            RadialHudAction.FLAG_MISTAKE ->
                FocusSessionBridge.dispatchAction(
                    FocusRemoteAction.FlagMistake("Mistake flagged @ ${snapshot.formattedTime}")
                )
            RadialHudAction.TOGGLE_SOUNDSCAPE ->
                FocusSessionBridge.dispatchAction(FocusRemoteAction.ToggleSoundscape)
            RadialHudAction.OPEN_NOTES -> {
                val openNotesIntent = Intent(this, NativeMainActivity::class.java).apply {
                    putExtra(EXTRA_OPEN_DESTINATION, "notes")
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                }
                startActivity(openNotesIntent)
            }
            RadialHudAction.OPEN_APP -> {
                val openIntent = Intent(this, NativeMainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                    )
                }
                startActivity(openIntent)
            }
            RadialHudAction.HIDE_BUBBLE ->
                FocusSessionBridge.dispatchAction(FocusRemoteAction.HideOverlayBubble)
        }
    }

    private fun detachOverlay() {
        snapAnimator?.cancel()
        snapAnimator = null
        val view = overlayView
        overlayView = null
        layoutParams = null
        if (view != null) {
            try {
                windowManager?.removeViewImmediate(view)
            } catch (_: Exception) {
            }
        }
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
    }

    override fun onDestroy() {
        detachOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

private class OverlayLifecycleOwner :
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    fun onCreate() {
        savedStateController.performRestore(Bundle())
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    fun onResume() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}
