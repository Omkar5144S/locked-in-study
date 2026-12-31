package app.omkar.lockedin.nativeui.ui.rooms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.AudioFocusRequest
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import app.omkar.lockedin.BuildConfig
import org.webrtc.IceCandidate
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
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
import org.webrtc.audio.JavaAudioDeviceModule
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

data class RoomMediaState(
    val isMicEnabled: Boolean = false,
    val isCameraEnabled: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val isTimerShared: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val localVideoTrack: VideoTrack? = null,
    val mediaStatus: String = "Voice & video standby",
    val batterySaver: Boolean = false,
    val audioRoute: String = "Speaker",
    val peerHealth: Map<String, Int> = emptyMap(),
    val peerConnectionStates: Map<String, String> = emptyMap(),
    val videoStalled: Set<String> = emptySet()
)

/**
 * v3.6.11 G1: Pure-JVM bounded outbound queue for WebRTC DataChannel whiteboard packets (`wb1|`).
 * Ensures strokes drawn while a peer channel is CONNECTING or temporarily disconnected are
 * queued, deduplicated by stroke ID (latest edit wins), and replayed in causal order on OPEN.
 */
class RoomDataChannelQueue(private val maxEntries: Int = 256) {
    private val queue = ArrayDeque<String>()

    @Synchronized
    fun enqueue(packet: String): Boolean {
        if (!packet.startsWith("wb1|")) return false
        when {
            packet.startsWith("wb1|c") -> queue.clear()
            packet.startsWith("wb1|s|") -> {
                val id = packet.split('|').getOrNull(2).orEmpty()
                if (id.isNotBlank()) queue.removeAll { it.startsWith("wb1|s|$id|") }
            }
            packet.startsWith("wb1|u|") -> {
                val id = packet.split('|').getOrNull(2).orEmpty()
                if (id.isNotBlank()) queue.removeAll { it.startsWith("wb1|s|$id|") || it == packet }
            }
        }
        while (queue.size >= maxEntries) {
            queue.removeFirst()
        }
        queue.addLast(packet)
        return true
    }

    @Synchronized
    fun drain(): List<String> {
        if (queue.isEmpty()) return emptyList()
        val items = queue.toList()
        queue.clear()
        return items
    }

    @Synchronized
    fun size(): Int = queue.size

    @Synchronized
    fun clear() {
        queue.clear()
    }
}

class WebRtcRoomClient(context: Context) {

    private data class PeerEntry(
        val connection: PeerConnection,
        val offerer: Boolean,
        var remoteDescriptionSet: Boolean = false,
        var appliedRemoteOffer: String? = null,
        var appliedRemoteAnswer: String? = null,
        var sentOffer: String? = null,
        var sentAnswer: String? = null,
        var disconnectAttempts: Int = 0,
        var disconnectJob: kotlinx.coroutines.Job? = null,
        var statsJob: kotlinx.coroutines.Job? = null,
        var previousReceivedFrames: Long = 0L,
        var previousDecodedFrames: Long = 0L,
        val localCandidates: MutableList<String> = mutableListOf(),
        val appliedCandidates: MutableSet<String> = mutableSetOf(),
        val pendingCandidates: MutableList<IceCandidate> = mutableListOf(),
        var dataChannel: DataChannel? = null,
        var dataChannelObserver: DataChannel.Observer? = null
    )

    private val appContext = context.applicationContext
    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var isFrontCamera = true
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var peerConnection: PeerConnection? = null
    private val peerConnections = ConcurrentHashMap<String, PeerEntry>()
    private val peerConnectedSinceMs = ConcurrentHashMap<String, Long>()
    private val rendererMirrors = ConcurrentHashMap<SurfaceViewRenderer, Boolean>()
    private val signalingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _remoteVideoTracks = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val remoteVideoTracks: StateFlow<Map<String, VideoTrack>> = _remoteVideoTracks.asStateFlow()
    var onDataChannelMessage: ((remoteUid: String, message: String) -> Unit)? = null
    /** v3.6.11 G1: invoked when a peer DataChannel transitions OPEN (true) or CLOSED/CLOSING (false). */
    var onDataChannelStateChanged: ((remoteUid: String, isOpen: Boolean) -> Unit)? = null
    private val outboundQueue = RoomDataChannelQueue()
    /** R2 Step 4: invoked when a peer exhausts ICE retries; the owner removes it remotely too. */
    var onPeerFailed: ((remoteUid: String) -> Unit)? = null
    private val activeSpeakers = MutableStateFlow<Map<String, Float>>(emptyMap())
    val speakerLevels: StateFlow<Map<String, Float>> = activeSpeakers.asStateFlow()
    private val audioManager get() = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val audioFocusRequest: AudioFocusRequest? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        ).build() else null
    }

    fun peerDiagnostics(): String = peerConnections.entries.sortedBy { it.key }.joinToString("; ") { (uid, entry) ->
        "${uid.take(10)} sig=${entry.connection.signalingState()} ice=${entry.connection.iceConnectionState()} localIce=${localCandidateSnapshot(entry).size} queuedRemoteIce=${synchronized(entry.pendingCandidates) { entry.pendingCandidates.size }}"
    } + " turnServers=${RoomSessionLogic.parseTurnUrls(BuildConfig.TURN_URLS).size}"

    /** R2 Step 4: foreground/network-change renegotiation — restart ICE on every live peer now. */
    fun restartIceForAllPeers() {
        peerConnections.forEach { (remoteUid, entry) ->
            entry.disconnectAttempts = 0
            runCatching { entry.connection.restartIce() }
            _mediaState.update { old ->
                old.copy(peerConnectionStates = old.peerConnectionStates + (remoteUid to "Reconnecting…"))
            }
        }
    }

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
                    val answerSdp = signal?.answerSdp ?: continue
                    applyRemoteDescription(remoteUid, current,
                        SessionDescription(SessionDescription.Type.ANSWER, answerSdp), publish)
                }
                signal?.offerIceCandidates?.forEach { candidate -> addRemoteCandidate(current, candidate) }
            } else if (!signal?.offerSdp.isNullOrBlank() && current.appliedRemoteOffer != signal?.offerSdp) {
                val offerSdp = signal?.offerSdp ?: continue
                applyRemoteDescription(remoteUid, current,
                    SessionDescription(SessionDescription.Type.OFFER, offerSdp), publish)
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
        // R2 Step 2: real TURN only, from BuildConfig (CI secrets / local.properties) —
        // never hardcoded, never public demo-relay credentials. An empty
        // TURN_URLS build is STUN-only: host/symmetric-NAT peers may then fail to
        // connect (surfaced in peerDiagnostics as turnServers=0).
        val iceServers = arrayListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer()
        )
        for (turnUrl in RoomSessionLogic.parseTurnUrls(BuildConfig.TURN_URLS)) {
            val builder = PeerConnection.IceServer.builder(turnUrl)
            if (BuildConfig.TURN_USERNAME.isNotBlank()) {
                builder.setUsername(BuildConfig.TURN_USERNAME).setPassword(BuildConfig.TURN_PASSWORD)
            }
            iceServers += builder.createIceServer()
        }
        val config = PeerConnection.RTCConfiguration(iceServers)
        val holder = arrayOfNulls<PeerEntry>(1)
        val pc = f.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                val entry = holder[0]
                val label = when (state) {
                    PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> "Connected"
                    PeerConnection.IceConnectionState.DISCONNECTED, PeerConnection.IceConnectionState.FAILED -> "Reconnecting…"
                    PeerConnection.IceConnectionState.CHECKING -> "Negotiating P2P…"
                    else -> "Joining…"
                }
                if (state == PeerConnection.IceConnectionState.CONNECTED || state == PeerConnection.IceConnectionState.COMPLETED) peerConnectedSinceMs.putIfAbsent(remoteUid, System.currentTimeMillis())
                else peerConnectedSinceMs.remove(remoteUid)
                val renderedStatus = if (label == "Connected") "Connected • ${(_mediaState.value.peerHealth[remoteUid] ?: 0)}%" else label
                _mediaState.update { old -> old.copy(peerConnectionStates = old.peerConnectionStates + (remoteUid to renderedStatus)) }
                if ((state == PeerConnection.IceConnectionState.DISCONNECTED || state == PeerConnection.IceConnectionState.FAILED) && entry != null) {
                    if (state == PeerConnection.IceConnectionState.FAILED && entry.disconnectAttempts >= 2) {
                        onPeerFailed?.invoke(remoteUid)
                        closePeer(remoteUid)
                    } else {
                        entry.disconnectJob?.cancel()
                        val waitMs = RoomSessionLogic.iceRetryDelayMs(entry.disconnectAttempts)
                        entry.disconnectAttempts = (entry.disconnectAttempts + 1).coerceAtMost(3)
                        entry.disconnectJob = signalingScope.launch {
                            delay(waitMs)
                            val curState = entry.connection.iceConnectionState()
                            if (curState == PeerConnection.IceConnectionState.DISCONNECTED || curState == PeerConnection.IceConnectionState.FAILED) {
                                entry.connection.restartIce()
                            }
                        }
                    }
                } else if (state == PeerConnection.IceConnectionState.CONNECTED || state == PeerConnection.IceConnectionState.COMPLETED) {
                    entry?.disconnectJob?.cancel()
                    if (entry != null) entry.disconnectAttempts = 0
                }
                if (state == PeerConnection.IceConnectionState.CLOSED) closePeer(remoteUid)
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
            override fun onDataChannel(channel: DataChannel) {
                val entry = holder[0] ?: return
                entry.dataChannel = channel
                attachDataChannelObserver(remoteUid, channel)
            }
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
        if (offerer) {
            runCatching {
                val init = DataChannel.Init().apply { ordered = true }
                val dc = pc.createDataChannel("lockedin-sync", init)
                entry.dataChannel = dc
                attachDataChannelObserver(remoteUid, dc)
            }
        }
        peerConnections[remoteUid] = entry
        entry.statsJob = signalingScope.launch {
            while (true) {
                delay(3_000L)
                pc.getStats { report ->
                    var audio = 0.0
                    var receivedFrames = 0L
                    var decodedFrames = 0L
                    report.statsMap.values.filter { it.type == "inbound-rtp" }.forEach { stat ->
                        audio = maxOf(audio, (stat.members["audioLevel"] as? Number)?.toDouble() ?: 0.0)
                        receivedFrames = maxOf(receivedFrames, (stat.members["framesReceived"] as? Number)?.toLong() ?: 0L)
                        decodedFrames = maxOf(decodedFrames, (stat.members["framesDecoded"] as? Number)?.toLong() ?: 0L)
                    }
                    _mediaState.update { old ->
                        val receivedDelta = (receivedFrames - entry.previousReceivedFrames).coerceAtLeast(0L)
                        val decodedDelta = (decodedFrames - entry.previousDecodedFrames).coerceAtLeast(0L)
                        entry.previousReceivedFrames = receivedFrames
                        entry.previousDecodedFrames = decodedFrames
                        val health = RoomSessionLogic.connectionHealth(receivedDelta, decodedDelta)
                        val isStalled = RoomSessionLogic.isVideoStalled(receivedDelta, decodedDelta)
                        val prevHealth = old.peerHealth[remoteUid]
                        val wasStalled = remoteUid in old.videoStalled
                        if (prevHealth == health && wasStalled == isStalled) {
                            old
                        } else {
                            val stalled = if (isStalled) old.videoStalled + remoteUid else old.videoStalled - remoteUid
                            old.copy(peerHealth = old.peerHealth + (remoteUid to health), videoStalled = stalled)
                        }
                    }
                    val level = audio.toFloat()
                    activeSpeakers.update { prevMap ->
                        val prevLevel = prevMap[remoteUid] ?: 0f
                        if (kotlin.math.abs(prevLevel - level) < 0.05f && (prevLevel > 0.12f) == (level > 0.12f)) {
                            prevMap
                        } else {
                            prevMap + (remoteUid to level)
                        }
                    }
                }
            }
        }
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
        else if (RoomSessionLogic.shouldQueueIce(entry.remoteDescriptionSet)) synchronized(entry.pendingCandidates) {
            entry.pendingCandidates.add(candidate)
        }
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

    companion object {
        private const val MAX_DATA_CHANNEL_PAYLOAD_BYTES = 64 * 1024
        private const val MAX_DATA_CHANNEL_BUFFERED_BYTES = 256 * 1024L
    }

    fun sendDataChannelMessage(message: String): Int {
        val bytes = message.toByteArray(Charsets.UTF_8)
        if (bytes.size > MAX_DATA_CHANNEL_PAYLOAD_BYTES) return 0
        var sent = 0
        for (entry in peerConnections.values) {
            val ch = entry.dataChannel ?: continue
            if (ch.state() == DataChannel.State.OPEN && ch.bufferedAmount() < MAX_DATA_CHANNEL_BUFFERED_BYTES) {
                val ok = runCatching {
                    ch.send(DataChannel.Buffer(ByteBuffer.wrap(bytes), false))
                }.getOrDefault(false)
                if (ok) sent++
            }
        }
        if (sent == 0 && message.startsWith("wb1|")) {
            outboundQueue.enqueue(message)
        }
        return sent
    }

    fun pendingDataChannelQueueSize(): Int = outboundQueue.size()

    fun replayDataChannelQueue(): Int {
        if (!hasOpenDataChannel()) return 0
        val packets = outboundQueue.drain()
        var replayed = 0
        for (pkt in packets) {
            val sent = sendDataChannelMessage(pkt)
            if (sent > 0) replayed++
        }
        return replayed
    }

    fun hasOpenDataChannel(): Boolean =
        peerConnections.values.any { it.dataChannel?.state() == DataChannel.State.OPEN }

    private fun attachDataChannelObserver(remoteUid: String, channel: DataChannel) {
        val observer = object : DataChannel.Observer {
            override fun onBufferedAmountChange(previousAmount: Long) = Unit
            override fun onStateChange() {
                when (channel.state()) {
                    DataChannel.State.OPEN -> {
                        replayDataChannelQueue()
                        onDataChannelStateChanged?.invoke(remoteUid, true)
                    }
                    DataChannel.State.CLOSING, DataChannel.State.CLOSED -> {
                        onDataChannelStateChanged?.invoke(remoteUid, false)
                    }
                    else -> Unit
                }
            }
            override fun onMessage(buffer: DataChannel.Buffer) {
                if (buffer.binary) return
                val data = buffer.data
                val bytes = ByteArray(data.remaining())
                data.get(bytes)
                val msg = String(bytes, Charsets.UTF_8)
                onDataChannelMessage?.invoke(remoteUid, msg)
            }
        }
        peerConnections[remoteUid]?.dataChannelObserver?.let {
            runCatching { channel.unregisterObserver() }
        }
        peerConnections[remoteUid]?.dataChannelObserver = observer
        channel.registerObserver(observer)
    }

    fun closePeer(remoteUid: String) {
        peerConnections.remove(remoteUid)?.let { entry ->
            entry.disconnectJob?.cancel()
            entry.statsJob?.cancel()
            runCatching { entry.dataChannel?.unregisterObserver() }
            runCatching { entry.dataChannel?.close() }
            runCatching { entry.dataChannel?.dispose() }
            entry.dataChannelObserver = null
            activeSpeakers.update { it - remoteUid }
            peerConnectedSinceMs.remove(remoteUid)
            _mediaState.update { old ->
                old.copy(
                    peerConnectionStates = old.peerConnectionStates - remoteUid,
                    peerHealth = old.peerHealth - remoteUid,
                    videoStalled = old.videoStalled - remoteUid
                )
            }
            entry.connection.let {
            try { it.close(); it.dispose() } catch (_: Throwable) { /* best-effort PeerConnection teardown */ }
            }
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
            } catch (_: Throwable) { /* best-effort WebRTC cleanup */ }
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
            val playbackAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val adm = JavaAudioDeviceModule.builder(appContext)
                .setAudioAttributes(playbackAttributes)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            adm.setMicrophoneMute(!_mediaState.value.isMicEnabled)
            audioDeviceModule = adm
            factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl, true, true))
                .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl))
                .createPeerConnectionFactory()
            factory
        } catch (_: Throwable) {
            null
        }
    }

    private fun createVoiceAudioConstraints(): MediaConstraints = MediaConstraints().apply {
        mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
        mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
        mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "false"))
        mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
    }

    fun setMicEnabled(enabled: Boolean): Boolean {
        refreshPermissions()
        if (enabled && !_mediaState.value.hasAudioPermission) {
            _mediaState.update { it.copy(mediaStatus = "Microphone permission required") }
            return false
        }
        if (enabled) {
            val f = ensureFactory()
            audioDeviceModule?.setMicrophoneMute(false)
            if (f != null && localAudioTrack == null) {
                try {
                    audioSource = f.createAudioSource(createVoiceAudioConstraints())
                    localAudioTrack = f.createAudioTrack("LOCKEDIN_AUDIO_0", audioSource)
                } catch (_: Throwable) {
                    _mediaState.update { it.copy(mediaStatus = "Audio hardware unavailable") }
                    return false
                }
            }
            localAudioTrack?.setEnabled(true)
            updatePeerLocalTracks()
            applyAudioRouting(isMicEnabled = true, route = _mediaState.value.audioRoute)
            _mediaState.update {
                it.copy(
                    isMicEnabled = true,
                    mediaStatus = if (it.isCameraEnabled) "Mic & Camera live" else "Mic live (WebRTC)"
                )
            }
        } else {
            audioDeviceModule?.setMicrophoneMute(true)
            localAudioTrack?.setEnabled(false)
            val trackToDispose = localAudioTrack
            val sourceToDispose = audioSource
            localAudioTrack = null
            audioSource = null
            updatePeerLocalTracks()
            try { trackToDispose?.dispose() } catch (_: Throwable) { /* best-effort track disposal */ }
            try { sourceToDispose?.dispose() } catch (_: Throwable) { /* best-effort source disposal */ }
            applyAudioRouting(isMicEnabled = false, route = _mediaState.value.audioRoute)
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
                    isFrontCamera = enumerator.isFrontFacing(frontCam)
                    videoCapturer = enumerator.createCapturer(frontCam, null)
                    val capturer = videoCapturer ?: run {
                        _mediaState.update { it.copy(mediaStatus = "Camera capturer unavailable") }
                        return false
                    }
                    surfaceTextureHelper = SurfaceTextureHelper.create("LockedInCamThread", egl)
                    val newVideoSource = f.createVideoSource(capturer.isScreencast)
                    videoSource = newVideoSource
                    capturer.initialize(surfaceTextureHelper, appContext, newVideoSource.capturerObserver)
                    capturer.startCapture(if (_mediaState.value.batterySaver) 640 else 1280, if (_mediaState.value.batterySaver) 360 else 720, if (_mediaState.value.batterySaver) 15 else 24)
                    localVideoTrack = f.createVideoTrack("LOCKEDIN_VIDEO_0", newVideoSource)
                } else {
                    videoCapturer?.startCapture(if (_mediaState.value.batterySaver) 640 else 1280, if (_mediaState.value.batterySaver) 360 else 720, if (_mediaState.value.batterySaver) 15 else 24)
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
                // Intentional: best-effort camera stop before disabling track.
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

    fun switchCamera() {
        val capturer = videoCapturer ?: return
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontFacing: Boolean) {
                isFrontCamera = isFrontFacing
                rendererMirrors.forEach { (renderer, isLocalSelfPreview) ->
                    runCatching { renderer.setMirror(isLocalSelfPreview && isFrontFacing) }
                }
            }
            override fun onCameraSwitchError(errorDescription: String?) { }
        })
    }

    fun toggleSpeaker(): Boolean {
        val next = !_mediaState.value.isSpeakerOn
        val nextRoute = if (next) "Speaker" else "Earpiece"
        applyAudioRouting(isMicEnabled = _mediaState.value.isMicEnabled, route = nextRoute)
        _mediaState.update { it.copy(isSpeakerOn = next, audioRoute = nextRoute) }
        return next
    }

    fun setBatterySaver(enabled: Boolean) {
        _mediaState.update { it.copy(batterySaver = enabled) }
        if (_mediaState.value.isCameraEnabled) {
            try { videoCapturer?.stopCapture() } catch (_: Throwable) { /* best-effort capturer stop */ }
            try { videoCapturer?.startCapture(if (enabled) 640 else 1280, if (enabled) 360 else 720, if (enabled) 15 else 24) } catch (_: Throwable) { /* best-effort capturer restart */ }
        }
    }

    fun setAudioRoute(route: String) {
        if (route !in setOf("Bluetooth", "Wired", "Speaker", "Earpiece")) return
        applyAudioRouting(isMicEnabled = _mediaState.value.isMicEnabled, route = route)
        _mediaState.update { it.copy(audioRoute = route, isSpeakerOn = route == "Speaker") }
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
        val route = if (speakerOn) "Speaker" else _mediaState.value.audioRoute.takeIf { it != "Speaker" } ?: "Earpiece"
        applyAudioRouting(isMicEnabled = _mediaState.value.isMicEnabled, route = route)
    }

    private fun applyAudioRouting(isMicEnabled: Boolean, route: String) {
        try {
            val am = audioManager ?: return
            am.mode = RoomSessionLogic.desiredAudioMode(isMicEnabled)
            if (!RoomSessionLogic.shouldUseCommunicationRouting(isMicEnabled)) {
                // Keep media/A2DP/speaker playback at full crisp bandwidth while muted
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                }
                @Suppress("DEPRECATION")
                run { am.isSpeakerphoneOn = false }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    audioFocusRequest?.let(am::abandonAudioFocusRequest)
                }
                return
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val target = when (route) {
                    "Bluetooth" -> devices.firstOrNull { it.type == RoomSessionLogic.preferredBluetoothDeviceType(true) }
                        ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
                    "Wired" -> devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                    }
                    "Speaker" -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    else -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                }
                target?.let(am::setCommunicationDevice)
            } else {
                @Suppress("DEPRECATION")
                run { am.isSpeakerphoneOn = route == "Speaker" }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let(am::requestAudioFocus)
            }
        } catch (_: Throwable) {
            // Intentional: best-effort WebRTC resource teardown.
        }
    }

    fun attachRenderer(renderer: SurfaceViewRenderer, track: VideoTrack?, mirror: Boolean = true) {
        val egl = ensureEglBase()?.eglBaseContext ?: return
        try {
            renderer.init(egl, null)
            renderer.setEnableHardwareScaler(true)
            renderer.setMirror(mirror && isFrontCamera)
            rendererMirrors[renderer] = mirror
            track?.addSink(renderer)
        } catch (_: Throwable) {
            // Intentional: best-effort WebRTC resource teardown.
        }
    }

    fun detachRenderer(renderer: SurfaceViewRenderer, track: VideoTrack?) {
        try {
            track?.removeSink(renderer)
            rendererMirrors.remove(renderer)
            renderer.release()
        } catch (_: Throwable) {
            // Intentional: best-effort WebRTC resource teardown.
        }
    }

    fun release() {
        try {
            videoCapturer?.stopCapture()
        } catch (_: Throwable) {
            // Intentional: best-effort WebRTC resource teardown.
        }
        try {
            videoCapturer?.dispose()
        } catch (_: Throwable) {
            // Intentional: best-effort WebRTC resource teardown.
        }
        videoCapturer = null
        try {
            localVideoTrack?.dispose()
            videoSource?.dispose()
            surfaceTextureHelper?.dispose()
            localAudioTrack?.dispose()
            audioSource?.dispose()
            audioDeviceModule?.release()
            peerConnection?.dispose()
            peerConnections.values.forEach { entry ->
                entry.disconnectJob?.cancel()
                entry.statsJob?.cancel()
                runCatching { entry.dataChannel?.unregisterObserver() }
                runCatching { entry.dataChannel?.close() }
                runCatching { entry.dataChannel?.dispose() }
                entry.dataChannelObserver = null
                entry.connection.close()
                entry.connection.dispose()
            }
            eglBase?.release()
            audioManager?.let { am ->
                am.mode = AudioManager.MODE_NORMAL
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) audioFocusRequest?.let(am::abandonAudioFocusRequest)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.clearCommunicationDevice()
            }
        } catch (_: Throwable) {
            // Intentional: best-effort WebRTC resource teardown.
        }
        localVideoTrack = null
        videoSource = null
        surfaceTextureHelper = null
        localAudioTrack = null
        audioSource = null
        audioDeviceModule = null
        peerConnection = null
        peerConnections.clear()
        rendererMirrors.clear()
        outboundQueue.clear()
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
