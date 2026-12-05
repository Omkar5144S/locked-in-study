package app.omkar.lockedin.nativeui.audio

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Singleton controller bridging FocusSoundscapeService (Media3 MediaSessionService)
 * with Compose UI and FocusViewModel timer sync.
 */
object SoundscapeController {

    private const val PREFS_NAME = "lockedin_native_prefs"
    private const val KEY_ACTIVE_TRACK = "soundscape_active_track"
    private const val KEY_VOLUME = "soundscape_volume"
    private const val KEY_AUTO_STOP_TIMER = "soundscape_auto_stop_with_timer"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(SoundscapeState())
    val state: StateFlow<SoundscapeState> = _state.asStateFlow()

    private var initialized = false
    private var appContext: Context? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingAction: ((MediaController) -> Unit)? = null

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (initialized) return
        initialized = true

        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTrack = SoundscapeTrack.fromId(prefs.getString(KEY_ACTIVE_TRACK, null))
        val savedVolume = prefs.getFloat(KEY_VOLUME, 0.75f).coerceIn(0f, 1f)
        val savedAutoStop = prefs.getBoolean(KEY_AUTO_STOP_TIMER, false)

        _state.value = SoundscapeState(
            activeTrack = savedTrack,
            isPlaying = false,
            volume = savedVolume,
            autoStopWithTimer = savedAutoStop
        )

        // Pre-generate offline WAV loops in background so playback starts instantaneously
        scope.launch(Dispatchers.IO) {
            SoundscapePcmGenerator.ensureAllTracksCached(ctx)
        }
    }

    fun playTrack(context: Context, track: SoundscapeTrack) {
        init(context)
        persistActiveTrack(context, track)
        _state.update { it.copy(activeTrack = track) }

        withController(context) { controller ->
            val targetIdx = SoundscapeTrack.entries.indexOf(track).coerceAtLeast(0)
            if (controller.currentMediaItemIndex != targetIdx) {
                controller.seekToDefaultPosition(targetIdx)
            }
            controller.volume = _state.value.volume
            controller.play()
        }
    }

    fun togglePlayPause(context: Context) {
        init(context)
        if (_state.value.isPlaying) {
            pause(context)
        } else {
            playTrack(context, _state.value.activeTrack)
        }
    }

    fun pause(context: Context) {
        init(context)
        val controller = mediaController
        if (controller != null) {
            controller.pause()
        } else {
            pendingAction = null
            _state.update { it.copy(isPlaying = false) }
        }
    }

    fun nextTrack(context: Context) {
        init(context)
        val currentIdx = SoundscapeTrack.entries.indexOf(_state.value.activeTrack)
        val next = SoundscapeTrack.fromIndex((currentIdx + 1) % SoundscapeTrack.entries.size)
        playTrack(context, next)
    }

    fun setVolume(context: Context, volume: Float) {
        init(context)
        val clamped = volume.coerceIn(0f, 1f)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_VOLUME, clamped)
            .apply()
        _state.update { it.copy(volume = clamped) }
        mediaController?.volume = clamped
    }

    fun setAutoStopWithTimer(context: Context, enabled: Boolean) {
        init(context)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_STOP_TIMER, enabled)
            .apply()
        _state.update { it.copy(autoStopWithTimer = enabled) }
    }

    fun onFocusTimerStarted(context: Context) {
        init(context)
        val current = _state.value
        if (current.autoStopWithTimer && !current.isPlaying) {
            playTrack(context, current.activeTrack)
        }
    }

    fun onFocusTimerPausedOrCompleted(context: Context) {
        init(context)
        val current = _state.value
        if (current.autoStopWithTimer && current.isPlaying) {
            pause(context)
        }
    }

    private fun persistActiveTrack(context: Context, track: SoundscapeTrack) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_TRACK, track.id)
            .apply()
    }

    private fun withController(context: Context, action: (MediaController) -> Unit) {
        val existing = mediaController
        if (existing != null) {
            action(existing)
            return
        }
        pendingAction = action
        if (controllerFuture != null) return

        val ctx = context.applicationContext
        val token = SessionToken(ctx, ComponentName(ctx, FocusSoundscapeService::class.java))
        val future = MediaController.Builder(ctx, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.volume = _state.value.volume
                    attachListener(controller)
                    syncFromPlayer(controller)
                    pendingAction?.invoke(controller)
                    pendingAction = null
                } catch (_: Exception) {
                    controllerFuture = null
                    pendingAction = null
                }
            },
            ContextCompat.getMainExecutor(ctx)
        )
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val track = SoundscapeTrack.fromId(mediaItem?.mediaId)
                appContext?.let { persistActiveTrack(it, track) }
                _state.update { it.copy(activeTrack = track) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.update { it.copy(isPlaying = controller.isPlaying) }
            }
        })
    }

    private fun syncFromPlayer(controller: MediaController) {
        val mediaId = controller.currentMediaItem?.mediaId
        val track = if (mediaId != null) SoundscapeTrack.fromId(mediaId) else _state.value.activeTrack
        _state.update {
            it.copy(
                activeTrack = track,
                isPlaying = controller.isPlaying
            )
        }
    }
}
