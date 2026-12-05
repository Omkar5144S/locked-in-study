package app.omkar.lockedin.nativeui.ui.rooms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

data class RoomMediaState(
    val isMicEnabled: Boolean = false,
    val isCameraEnabled: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val isTimerShared: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val localVideoTrack: VideoTrack? = null,
    val mediaStatus: String = "Voice & video standby"
)

class WebRtcRoomClient(context: Context) {

    private val appContext = context.applicationContext
    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var peerConnection: PeerConnection? = null

    private val _mediaState = MutableStateFlow(
        RoomMediaState(
            hasAudioPermission = hasPermission(Manifest.permission.RECORD_AUDIO),
            hasCameraPermission = hasPermission(Manifest.permission.CAMERA)
        )
    )
    val mediaState: StateFlow<RoomMediaState> = _mediaState.asStateFlow()

    val eglContext: EglBase.Context?
        get() = ensureEglBase()?.eglBaseContext

    fun refreshPermissions() {
        _mediaState.update {
            it.copy(
                hasAudioPermission = hasPermission(Manifest.permission.RECORD_AUDIO),
                hasCameraPermission = hasPermission(Manifest.permission.CAMERA)
            )
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureEglBase(): EglBase? {
        if (eglBase == null) {
            eglBase = try {
                EglBase.create()
            } catch (_: Throwable) {
                null
            }
        }
        return eglBase
    }

    private fun ensureFactory(): PeerConnectionFactory? {
        if (factory != null) return factory
        return try {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val egl = ensureEglBase()?.eglBaseContext
            factory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl))
                .createPeerConnectionFactory()
            factory
        } catch (_: Throwable) {
            null
        }
    }

    fun setMicEnabled(enabled: Boolean): Boolean {
        refreshPermissions()
        if (enabled && !_mediaState.value.hasAudioPermission) {
            _mediaState.update { it.copy(mediaStatus = "Microphone permission required") }
            return false
        }
        if (enabled) {
            val f = ensureFactory()
            if (f != null && localAudioTrack == null) {
                try {
                    audioSource = f.createAudioSource(MediaConstraints())
                    localAudioTrack = f.createAudioTrack("LOCKEDIN_AUDIO_0", audioSource)
                } catch (_: Throwable) {
                    _mediaState.update { it.copy(mediaStatus = "Audio hardware unavailable") }
                    return false
                }
            }
            localAudioTrack?.setEnabled(true)
            applySpeakerRouting(_mediaState.value.isSpeakerOn)
            _mediaState.update {
                it.copy(
                    isMicEnabled = true,
                    mediaStatus = if (it.isCameraEnabled) "Mic & Camera live" else "Mic live (WebRTC)"
                )
            }
        } else {
            localAudioTrack?.setEnabled(false)
            _mediaState.update {
                it.copy(
                    isMicEnabled = false,
                    mediaStatus = if (it.isCameraEnabled) "Camera live (Mic muted)" else "Voice & video standby"
                )
            }
        }
        return true
    }

    fun setCameraEnabled(enabled: Boolean): Boolean {
        refreshPermissions()
        if (enabled && !_mediaState.value.hasCameraPermission) {
            _mediaState.update { it.copy(mediaStatus = "Camera permission required") }
            return false
        }
        if (enabled) {
            val f = ensureFactory()
            val egl = ensureEglBase()?.eglBaseContext
            if (f == null || egl == null) {
                _mediaState.update { it.copy(mediaStatus = "Video engine unavailable") }
                return false
            }
            try {
                if (videoCapturer == null) {
                    val enumerator = Camera2Enumerator(appContext)
                    val deviceNames = enumerator.deviceNames
                    val frontCam = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
                        ?: deviceNames.firstOrNull()
                    if (frontCam == null) {
                        _mediaState.update { it.copy(mediaStatus = "No camera found on device") }
                        return false
                    }
                    videoCapturer = enumerator.createCapturer(frontCam, null)
                    surfaceTextureHelper = SurfaceTextureHelper.create("LockedInCamThread", egl)
                    videoSource = f.createVideoSource(videoCapturer!!.isScreencast)
                    videoCapturer!!.initialize(surfaceTextureHelper, appContext, videoSource!!.capturerObserver)
                    videoCapturer!!.startCapture(640, 480, 24)
                    localVideoTrack = f.createVideoTrack("LOCKEDIN_VIDEO_0", videoSource)
                } else {
                    videoCapturer?.startCapture(640, 480, 24)
                }
                localVideoTrack?.setEnabled(true)
                _mediaState.update {
                    it.copy(
                        isCameraEnabled = true,
                        localVideoTrack = localVideoTrack,
                        mediaStatus = if (it.isMicEnabled) "Mic & Camera live" else "Camera live (Mic muted)"
                    )
                }
            } catch (_: Throwable) {
                _mediaState.update { it.copy(mediaStatus = "Unable to start camera") }
                return false
            }
        } else {
            try {
                videoCapturer?.stopCapture()
            } catch (_: Throwable) {
            }
            localVideoTrack?.setEnabled(false)
            _mediaState.update {
                it.copy(
                    isCameraEnabled = false,
                    localVideoTrack = null,
                    mediaStatus = if (it.isMicEnabled) "Mic live (WebRTC)" else "Voice & video standby"
                )
            }
        }
        return true
    }

    fun toggleSpeaker(): Boolean {
        val next = !_mediaState.value.isSpeakerOn
        applySpeakerRouting(next)
        _mediaState.update { it.copy(isSpeakerOn = next) }
        return next
    }

    fun toggleTimerShare(): Boolean {
        val next = !_mediaState.value.isTimerShared
        _mediaState.update {
            it.copy(
                isTimerShared = next,
                mediaStatus = if (next) "Sharing live timer to room" else "Voice & video standby"
            )
        }
        return next
    }

    private fun applySpeakerRouting(speakerOn: Boolean) {
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = speakerOn
        } catch (_: Throwable) {
        }
    }

    fun attachRenderer(renderer: SurfaceViewRenderer, track: VideoTrack?) {
        val egl = ensureEglBase()?.eglBaseContext ?: return
        try {
            renderer.init(egl, null)
            renderer.setEnableHardwareScaler(true)
            renderer.setMirror(true)
            track?.addSink(renderer)
        } catch (_: Throwable) {
        }
    }

    fun detachRenderer(renderer: SurfaceViewRenderer, track: VideoTrack?) {
        try {
            track?.removeSink(renderer)
            renderer.release()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        try {
            videoCapturer?.stopCapture()
        } catch (_: Throwable) {
        }
        try {
            videoCapturer?.dispose()
        } catch (_: Throwable) {
        }
        videoCapturer = null
        try {
            localVideoTrack?.dispose()
            videoSource?.dispose()
            surfaceTextureHelper?.dispose()
            localAudioTrack?.dispose()
            audioSource?.dispose()
            peerConnection?.dispose()
            eglBase?.release()
        } catch (_: Throwable) {
        }
        localVideoTrack = null
        videoSource = null
        surfaceTextureHelper = null
        localAudioTrack = null
        audioSource = null
        peerConnection = null
        eglBase = null
        _mediaState.update {
            RoomMediaState(
                hasAudioPermission = hasPermission(Manifest.permission.RECORD_AUDIO),
                hasCameraPermission = hasPermission(Manifest.permission.CAMERA)
            )
        }
    }
}
