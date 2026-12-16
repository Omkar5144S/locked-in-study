package app.omkar.lockedin.nativeui.audio

import android.content.ComponentName
import android.content.Context
import android.media.AudioAttributes as AndroidAudioAttributes
import android.media.MediaPlayer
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
    private const val KEY_PRIMARY_VOLUME = "soundscape_primary_volume"
    private const val KEY_SECONDARY_TRACK = "soundscape_secondary_track"
    private const val KEY_SECONDARY_ENABLED = "soundscape_secondary_enabled"
    private const val KEY_SECONDARY_VOLUME = "soundscape_secondary_volume"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(SoundscapeState())
    val state: StateFlow<SoundscapeState> = _state.asStateFlow()

    private var initialized = false
    private var appContext: Context? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingAction: ((MediaController) -> Unit)? = null
    private var secondaryPlayer: MediaPlayer? = null
    private var secondaryLoadedTrack: SoundscapeTrack? = null

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (initialized) return
        initialized = true

        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedTrack = SoundscapeTrack.fromId(prefs.getString(KEY_ACTIVE_TRACK, null))
        val savedVolume = prefs.getFloat(KEY_VOLUME, 0.75f).coerceIn(0f, 1f)
        val savedAutoStop = prefs.getBoolean(KEY_AUTO_STOP_TIMER, false)
        val savedPrimaryVol = prefs.getFloat(KEY_PRIMARY_VOLUME, 0.85f).coerceIn(0f, 1f)
        val savedSecondaryTrack = SoundscapeTrack.fromId(
            prefs.getString(KEY_SECONDARY_TRACK, SoundscapeTrack.MONSOON_RAIN.id)
        )
        val savedSecondaryEnabled = prefs.getBoolean(KEY_SECONDARY_ENABLED, false)
        val savedSecondaryVol = prefs.getFloat(KEY_SECONDARY_VOLUME, 0.45f).coerceIn(0f, 1f)

        _state.value = SoundscapeState(
            activeTrack = savedTrack,
            isPlaying = false,
            volume = savedVolume,
            autoStopWithTimer = savedAutoStop,
            primaryVolume = savedPrimaryVol,
            secondaryTrack = savedSecondaryTrack,
            secondaryEnabled = savedSecondaryEnabled,
            secondaryVolume = savedSecondaryVol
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
            controller.volume = effectivePrimaryVolume()
            controller.play()
        }
        syncSecondaryLayer(context, shouldPlay = true)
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
        syncSecondaryLayer(context, shouldPlay = false)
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
        mediaController?.volume = effectivePrimaryVolume()
        updateSecondaryVolume()
    }

    fun setPrimaryVolume(context: Context, volume: Float) {
        init(context)
        val clamped = volume.coerceIn(0f, 1f)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_PRIMARY_VOLUME, clamped)
            .apply()
        _state.update { it.copy(primaryVolume = clamped) }
        mediaController?.volume = effectivePrimaryVolume()
    }

    fun setSecondaryEnabled(context: Context, enabled: Boolean) {
        init(context)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SECONDARY_ENABLED, enabled)
            .apply()
        _state.update { it.copy(secondaryEnabled = enabled) }
        syncSecondaryLayer(context, shouldPlay = _state.value.isPlaying)
    }

    fun setSecondaryTrack(context: Context, track: SoundscapeTrack) {
        init(context)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SECONDARY_TRACK, track.id)
            .apply()
        _state.update { it.copy(secondaryTrack = track, secondaryEnabled = true) }
        syncSecondaryLayer(context, shouldPlay = _state.value.isPlaying)
    }

    fun setSecondaryVolume(context: Context, volume: Float) {
        init(context)
        val clamped = SoundscapeMixLogic.clampVolume(volume)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_SECONDARY_VOLUME, clamped)
            .apply()
        _state.update { it.copy(secondaryVolume = clamped) }
        updateSecondaryVolume()
    }

    fun setLayerBalance(context: Context, balance: Float) {
        init(context)
        val updated = SoundscapeMixLogic.applyBalance(_state.value, balance)
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_PRIMARY_VOLUME, updated.primaryVolume)
            .putFloat(KEY_SECONDARY_VOLUME, updated.secondaryVolume)
            .putBoolean(KEY_SECONDARY_ENABLED, true)
            .apply()
        _state.value = updated
        mediaController?.volume = effectivePrimaryVolume()
        updateSecondaryVolume()
        syncSecondaryLayer(context, shouldPlay = updated.isPlaying)
    }

    fun releaseSecondaryLayer() {
        runCatching {
            secondaryPlayer?.stop()
        }
        runCatching {
            secondaryPlayer?.release()
        }
        secondaryPlayer = null
        secondaryLoadedTrack = null
    }

    private fun effectivePrimaryVolume(): Float =
        SoundscapeMixLogic.effectivePrimaryGain(_state.value)

    private fun effectiveSecondaryVolume(): Float =
        SoundscapeMixLogic.effectiveSecondaryGain(_state.value)

    private fun updateSecondaryVolume() {
        val vol = effectiveSecondaryVolume()
        runCatching { secondaryPlayer?.setVolume(vol, vol) }
    }

    private fun syncSecondaryLayer(context: Context, shouldPlay: Boolean) {
        val st = _state.value
        val allowPlay = SoundscapeMixLogic.shouldSecondaryPlay(st.copy(isPlaying = shouldPlay))
        if (!allowPlay) {
            runCatching {
                if (secondaryPlayer?.isPlaying == true) secondaryPlayer?.pause()
            }
            return
        }
        val ctx = context.applicationContext
        val targetTrack = st.secondaryTrack
        scope.launch(Dispatchers.IO) {
            val file = SoundscapePcmGenerator.ensureTrackFile(ctx, targetTrack)
            scope.launch(Dispatchers.Main.immediate) {
                val latest = _state.value
                if (!SoundscapeMixLogic.shouldSecondaryPlay(latest)) return@launch
                if (secondaryPlayer == null || secondaryLoadedTrack != targetTrack) {
                    runCatching { secondaryPlayer?.release() }
                    secondaryPlayer = runCatching {
                        MediaPlayer().apply {
                            setAudioAttributes(
                                AndroidAudioAttributes.Builder()
                                    .setUsage(AndroidAudioAttributes.USAGE_MEDIA)
                                    .setContentType(AndroidAudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            setOnErrorListener { _, _, _ ->
                                releaseSecondaryLayer()
                                true
                            }
                            setDataSource(file.absolutePath)
                            isLooping = true
                            prepare()
                            val vol = effectiveSecondaryVolume()
                            setVolume(vol, vol)
                            start()
                        }
                    }.getOrNull()
                    secondaryLoadedTrack = targetTrack
                } else {
                    val vol = effectiveSecondaryVolume()
                    runCatching {
                        secondaryPlayer?.setVolume(vol, vol)
                        if (secondaryPlayer?.isPlaying != true) secondaryPlayer?.start()
                    }
                }
            }
        }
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
                    controller.volume = effectivePrimaryVolume()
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
                appContext?.let { syncSecondaryLayer(it, shouldPlay = isPlaying) }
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
