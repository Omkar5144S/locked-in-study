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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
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
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.concurrent.ConcurrentHashMap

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

    private data class PeerEntry(
        val connection: PeerConnection,
        val offerer: Boolean,
        var remoteDescriptionSet: Boolean = false,
        var appliedRemoteOffer: String? = null,
        var appliedRemoteAnswer: String? = null,
        var sentOffer: String? = null,
        var sentAnswer: String? = null,
        val localCandidates: MutableList<String> = mutableListOf(),
        val appliedCandidates: MutableSet<String> = mutableSetOf(),
        val pendingCandidates: MutableList<IceCandidate> = mutableListOf()
    )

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
    private val peerConnections = ConcurrentHashMap<String, PeerEntry>()
    private val signalingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _remoteVideoTracks = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val remoteVideoTracks: StateFlow<Map<String, VideoTrack>> = _remoteVideoTracks.asStateFlow()

    private val _mediaState = MutableStateFlow(
        RoomMediaState(
            hasAudioPermission = hasPermission(Manifest.permission.RECORD_AUDIO),
            hasCameraPermission = hasPermission(Manifest.permission.CAMERA)
        )
    )
    val mediaState: StateFlow<RoomMediaState> = _mediaState.asStateFlow()

    val eglContext: EglBase.Context?
        get() = ensureEglBase()?.eglBaseContext

    /** Reconciles native peer connections against active room members and their Firestore signals. */
    fun reconcilePeers(
        localUid: String,
        remoteUids: Set<String>,
        signals: List<RoomConnectionSignal>,
        publish: (fromUid: String, toUid: String, offer: String?, answer: String?, candidates: List<String>?, forOfferer: Boolean) -> Unit
    ) {
        activeLocalUid = localUid
        val wanted = remoteUids.filter { it.isNotBlank() && it != localUid }.toSet()
        peerConnections.keys.toList().filterNot { it in wanted }.forEach { closePeer(it) }
        val signalByPeer = signals.associateBy { signal -> if (signal.fromUid == localUid) signal.toUid else signal.fromUid }
        for (remoteUid in wanted) {
            val offerer = localUid < remoteUid
            val signal = signalByPeer[remoteUid]
            val entry = peerConnections[remoteUid]
            if (entry == null && offerer) {
                val created = createPeer(remoteUid, offerer, publish) ?: continue
                createOffer(remoteUid, created, publish)
            } else if (entry == null && signal?.offerSdp?.isNotBlank() == true) {
                val created = createPeer(remoteUid, offerer = false, publish) ?: continue
                applyRemoteDescription(remoteUid, created,
                    SessionDescription(SessionDescription.Type.OFFER, signal.offerSdp), publish)
            }
            val current = peerConnections[remoteUid] ?: continue
            if (current.offerer) {
                if (!signal?.answerSdp.isNullOrBlank() && current.appliedRemoteAnswer != signal?.answerSdp) {
                    applyRemoteDescription(remoteUid, current,
                        SessionDescription(SessionDescription.Type.ANSWER, signal!!.answerSdp), publish)
                }
                signal?.offerIceCandidates?.forEach { candidate -> addRemoteCandidate(current, candidate) }
            } else if (!signal?.offerSdp.isNullOrBlank() && current.appliedRemoteOffer != signal?.offerSdp) {
                applyRemoteDescription(remoteUid, current,
                    SessionDescription(SessionDescription.Type.OFFER, signal!!.offerSdp), publish)
            }
            signal?.answerIceCandidates?.forEach { candidate -> addRemoteCandidate(current, candidate) }
        }
        // Existing peers publish their complete local candidate list so polling never loses ICE updates.
        for ((remoteUid, entry) in peerConnections) {
            val canonicalFrom = if (localUid < remoteUid) localUid else remoteUid
            val canonicalTo = if (localUid < remoteUid) remoteUid else localUid
            val signal = signalByPeer[remoteUid]
            val candidates = localCandidateSnapshot(entry)
            when {
                entry.offerer && !entry.sentOffer.isNullOrBlank() && signal?.offerSdp != entry.sentOffer ->
                    publish(canonicalFrom, canonicalTo, entry.sentOffer, null, candidates, true)
                !entry.offerer && !entry.sentAnswer.isNullOrBlank() && signal?.answerSdp != entry.sentAnswer ->
                    publish(canonicalFrom, canonicalTo, null, entry.sentAnswer, candidates, false)
                entry.offerer && candidates.isNotEmpty() && signal?.offerIceCandidates != candidates ->
                    publish(canonicalFrom, canonicalTo, null, null, candidates, true)
                !entry.offerer && candidates.isNotEmpty() && signal?.answerIceCandidates != candidates ->
                    publish(canonicalFrom, canonicalTo, null, null, candidates, false)
            }
        }
    }

    private fun createPeer(
        remoteUid: String,
        offerer: Boolean,
        publish: (String, String, String?, String?, List<String>?, Boolean) -> Unit
    ): PeerEntry? {
        val f = ensureFactory() ?: return null
        val iceServers = arrayListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:80")
                .setUsername("openrelayproject").setPassword("openrelayproject").createIceServer(),
            PeerConnection.IceServer.builder("turn:openrelay.metered.ca:443?transport=tcp")
                .setUsername("openrelayproject").setPassword("openrelayproject").createIceServer(),
            PeerConnection.IceServer.builder("turns:openrelay.metered.ca:443")
                .setUsername("openrelayproject").setPassword("openrelayproject").createIceServer()
        )
        val config = PeerConnection.RTCConfiguration(iceServers)
        val holder = arrayOfNulls<PeerEntry>(1)
        val pc = f.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                if (state == PeerConnection.IceConnectionState.FAILED || state == PeerConnection.IceConnectionState.CLOSED) closePeer(remoteUid)
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
            override fun onIceCandidate(candidate: IceCandidate) {
                val entry = holder[0] ?: return
                val encoded = encodeCandidate(candidate)
                synchronized(entry.localCandidates) { if (encoded !in entry.localCandidates) entry.localCandidates.add(encoded) }
                val from = localUidFor(remoteUid, offerer)
                // The canonical document is offerer -> answerer; for an answerer the remote is the offerer.
                val canonicalFrom = if (offerer) from else remoteUid
                val canonicalTo = if (offerer) remoteUid else from
                signalingScope.launch {
                    publish(canonicalFrom, canonicalTo, null, null, localCandidateSnapshot(entry), offerer)
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<IceCandidate>) = Unit
            override fun onAddStream(stream: org.webrtc.MediaStream) {
                stream.audioTracks.forEach { it.setEnabled(true) }
                stream.videoTracks.firstOrNull()?.let { publishRemoteTrack(remoteUid, it) }
            }
            override fun onRemoveStream(stream: org.webrtc.MediaStream) { clearRemoteTrack(remoteUid) }
            override fun onDataChannel(channel: org.webrtc.DataChannel) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: org.webrtc.RtpReceiver, streams: Array<out org.webrtc.MediaStream>) {
                when (val track = receiver.track()) {
                    is VideoTrack -> publishRemoteTrack(remoteUid, track)
                    is AudioTrack -> {
                        track.setEnabled(true)
                        applySpeakerRouting(_mediaState.value.isSpeakerOn)
                    }
                }
            }
            override fun onTrack(transceiver: RtpTransceiver) {
                when (val track = transceiver.receiver.track()) {
                    is VideoTrack -> publishRemoteTrack(remoteUid, track)
                    is AudioTrack -> {
                        track.setEnabled(true)
                        applySpeakerRouting(_mediaState.value.isSpeakerOn)
                    }
                }
            }
            override fun onRemoveTrack(receiver: org.webrtc.RtpReceiver) {
                if (receiver.track() is VideoTrack) clearRemoteTrack(remoteUid)
            }
        }) ?: return null
        pc.addTransceiver(org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO,
            RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV))
        pc.addTransceiver(org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
            RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_RECV))
        pc.transceivers.forEach { transceiver ->
            when (transceiver.mediaType) {
                org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO -> transceiver.sender.setTrack(localAudioTrack, false)
                org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO -> transceiver.sender.setTrack(localVideoTrack, false)
                else -> Unit
            }
        }
        val entry = PeerEntry(pc, offerer)
        holder[0] = entry
        peerConnections[remoteUid] = entry
        return entry
    }

    // For an answerer the canonical offerer id is the remote peer. This helper keeps callback capture simple.
    private fun localUidFor(remoteUid: String, offerer: Boolean): String = if (offerer) {
        // The local id is captured by reconcilePeers below through the active peer's offer side.
        activeLocalUid ?: remoteUid
    } else activeLocalUid ?: remoteUid

    @Volatile private var activeLocalUid: String? = null

    private fun createOffer(remoteUid: String, entry: PeerEntry,
        publish: (String, String, String?, String?, List<String>?, Boolean) -> Unit) {
        entry.connection.createOffer(object : SdpObserver {
            override fun onCreateSuccess(description: SessionDescription) {
                entry.connection.setLocalDescription(object : SdpObserver {
                    override fun onSetSuccess() {
                        entry.sentOffer = description.description
                        val local = activeLocalUid ?: return
                        publish(local, remoteUid, description.description, null, localCandidateSnapshot(entry), true)
                    }
                    override fun onSetFailure(error: String) = Unit
                    override fun onCreateSuccess(description: SessionDescription) = Unit
                    override fun onCreateFailure(error: String) = Unit
                }, description)
            }
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(error: String) = Unit
            override fun onSetFailure(error: String) = Unit
        }, MediaConstraints())
    }

    private fun applyRemoteDescription(remoteUid: String, entry: PeerEntry, description: SessionDescription,
        publish: (String, String, String?, String?, List<String>?, Boolean) -> Unit) {
        if (description.type == SessionDescription.Type.OFFER) entry.appliedRemoteOffer = description.description
        else entry.appliedRemoteAnswer = description.description
        entry.connection.setRemoteDescription(object : SdpObserver {
            override fun onSetSuccess() {
                entry.remoteDescriptionSet = true
                synchronized(entry.pendingCandidates) {
                    entry.pendingCandidates.toList().forEach(entry.connection::addIceCandidate)
                    entry.pendingCandidates.clear()
                }
                if (description.type == SessionDescription.Type.OFFER) {
                    entry.connection.createAnswer(object : SdpObserver {
                        override fun onCreateSuccess(answer: SessionDescription) {
                            entry.connection.setLocalDescription(object : SdpObserver {
                                override fun onSetSuccess() {
                                    entry.sentAnswer = answer.description
                                    val local = activeLocalUid ?: return
                                    publish(remoteUid, local, null, answer.description, localCandidateSnapshot(entry), false)
                                }
                                override fun onSetFailure(error: String) = Unit
                                override fun onCreateSuccess(description: SessionDescription) = Unit
                                override fun onCreateFailure(error: String) = Unit
                            }, answer)
                        }
                        override fun onSetSuccess() = Unit
                        override fun onCreateFailure(error: String) = Unit
                        override fun onSetFailure(error: String) = Unit
                    }, MediaConstraints())
                }
            }
            override fun onSetFailure(error: String) = Unit
            override fun onCreateSuccess(description: SessionDescription) = Unit
            override fun onCreateFailure(error: String) = Unit
        }, description)
    }

    private fun addRemoteCandidate(entry: PeerEntry, encoded: String) {
        if (!entry.appliedCandidates.add(encoded)) return
        val candidate = decodeCandidate(encoded) ?: return
        if (entry.remoteDescriptionSet) entry.connection.addIceCandidate(candidate)
        else synchronized(entry.pendingCandidates) { entry.pendingCandidates.add(candidate) }
    }

    private fun encodeCandidate(candidate: IceCandidate) =
        "${candidate.sdpMid.orEmpty()}|${candidate.sdpMLineIndex}|${candidate.sdp}"

    private fun localCandidateSnapshot(entry: PeerEntry): List<String> =
        synchronized(entry.localCandidates) { entry.localCandidates.toList() }

    private fun decodeCandidate(encoded: String): IceCandidate? {
        val first = encoded.indexOf('|'); val second = encoded.indexOf('|', first + 1)
        if (first < 0 || second < 0) return null
        val line = encoded.substring(first + 1, second).toIntOrNull() ?: return null
        return IceCandidate(encoded.substring(0, first).ifBlank { null }, line, encoded.substring(second + 1))
    }

    private fun publishRemoteTrack(uid: String, track: VideoTrack) {
        _remoteVideoTracks.update { it + (uid to track) }
    }

    private fun clearRemoteTrack(uid: String) {
        _remoteVideoTracks.update { it - uid }
    }

    fun closePeer(remoteUid: String) {
        peerConnections.remove(remoteUid)?.connection?.let {
            try { it.close(); it.dispose() } catch (_: Throwable) { }
        }
        clearRemoteTrack(remoteUid)
    }

    private fun updatePeerLocalTracks() {
        peerConnections.values.forEach { entry ->
            try {
                entry.connection.transceivers.forEach { transceiver ->
                    when (transceiver.mediaType) {
                        org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO -> transceiver.sender.setTrack(localAudioTrack, false)
                        org.webrtc.MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO -> transceiver.sender.setTrack(localVideoTrack, false)
                        else -> Unit
                    }
                }
            } catch (_: Throwable) { }
        }
    }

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
            updatePeerLocalTracks()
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
            updatePeerLocalTracks()
            _mediaState.update {
                it.copy(
                    isCameraEnabled = false,
                    localVideoTrack = null,
                    mediaStatus = if (it.isMicEnabled) "Mic live (WebRTC)" else "Voice & video standby"
                )
            }
        }
        if (enabled) updatePeerLocalTracks()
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

    fun attachRenderer(renderer: SurfaceViewRenderer, track: VideoTrack?, mirror: Boolean = true) {
        val egl = ensureEglBase()?.eglBaseContext ?: return
        try {
            renderer.init(egl, null)
            renderer.setEnableHardwareScaler(true)
            renderer.setMirror(mirror)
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
            peerConnections.values.forEach { it.connection.close(); it.connection.dispose() }
            eglBase?.release()
        } catch (_: Throwable) {
        }
        localVideoTrack = null
        videoSource = null
        surfaceTextureHelper = null
        localAudioTrack = null
        audioSource = null
        peerConnection = null
        peerConnections.clear()
        _remoteVideoTracks.value = emptyMap()
        activeLocalUid = null
        eglBase = null
        _mediaState.update {
            RoomMediaState(
                hasAudioPermission = hasPermission(Manifest.permission.RECORD_AUDIO),
                hasCameraPermission = hasPermission(Manifest.permission.CAMERA)
            )
        }
    }
}
