package app.omkar.lockedin.nativeui.ui.rooms

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer
import app.omkar.lockedin.nativeui.data.AcademicStream
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.LeaderboardPeriod
import app.omkar.lockedin.nativeui.data.LeaderboardRepository
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.sync.HybridLogicalClock
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.notebook.NotebookViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import androidx.compose.runtime.Immutable
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

data class PeerActivityEntry(
    val intent: String,
    val startedAtMs: Long
)

data class SilentCheerPulse(
    val emoji: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class NotesShelfLevel { FOLDERS, NOTEBOOKS, CANVAS }

/** R2 Step 3: the four explicit join-flow states (Directory is joinPhase==IDLE in the lobby). */
enum class JoinPhase { IDLE, FINDING_ROOM, CONNECTING_PEERS, CONNECTED, FAILED }

data class InkCrossFadeTransition(
    val fadedOutStrokes: List<SharedStroke>,
    val createdTextId: String,
    val startedAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class RoomsUiState(
    val rooms: List<StudyRoom> = emptyList(),
    val isLoadingDirectory: Boolean = false,
    val joinCodeInput: String = "",
    val isEnteringRoom: Boolean = false,
    val enteringStatusText: String = "Joining room...",
    val joinPhase: JoinPhase = JoinPhase.IDLE,
    val joinFailureReason: String? = null,
    val statusBanner: String? = null,
    val isOfflineMode: Boolean = false,
    val connectionState: RoomConnectionState = RoomConnectionState.CONNECTING,
    val pendingStrokeCount: Int = 0,
    val isPermissionDenied: Boolean = false,
    val syncErrorReason: String? = null,
    val connectionDiagnostics: String = "Waiting for room sync…",
    val activeRoom: StudyRoom? = null,
    val participants: List<RoomParticipant> = emptyList(),
    val messages: List<RoomMessage> = emptyList(),
    val roomRemainingSeconds: Int = 25 * 60,
    val roomTimerRunning: Boolean = false,
    val chatInput: String = "",
    val studentName: String = "Scholar",
    val studentInitials: String = "OM",
    val studentSubject: String = "General",
    val selectedStreamId: String = "",
    val availableStreams: List<AcademicStream> = emptyList(),
    val streamSubjects: List<String> = emptyList(),
    val studyIntent: String = "Deep Focus",
    val selectedTimerPreset: String = "25/5",
    val deskDimEnabled: Boolean = false,
    val noiseEnabled: Boolean = false,
    val noiseVolume: Float = 0.18f,
    val noiseColor: ProceduralNoisePlayer.Color = ProceduralNoisePlayer.Color.BROWN,
    val batterySaver: Boolean = false,
    val shareLiveActivity: Boolean = false,
    val peerActivities: Map<String, String> = emptyMap(),
    val peerActivityDetails: Map<String, PeerActivityEntry> = emptyMap(),
    val activeEditors: Map<String, Long> = emptyMap(),
    val activeCheers: Map<String, SilentCheerPulse> = emptyMap(),
    val laserPulses: List<LaserPointerPulse> = emptyList(),
    // R4 Study Pods 2.0
    val savedPods: List<StudyPod> = emptyList(),
    val podCheckIns: List<PodCheckIn> = emptyList(),
    val blockedUids: Set<String> = emptySet(),
    val lowBandwidthMode: Boolean = false,
    val podStatusMessage: String? = null
) {
    val formattedRoomTimer: String
        get() = formatRoomSeconds(roomRemainingSeconds)

    companion object {
        fun formatPresencePill(intent: String, startedAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
            val clean = intent.trim().take(42)
            if (clean.isBlank()) return ""
            val elapsedMin = ((nowMs - startedAtMs).coerceAtLeast(0L) / 60_000L)
            return "$clean • ${elapsedMin}m"
        }

        fun formatRoomSeconds(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            val h = s / 3600
            val m = (s % 3600) / 60
            val sec = s % 60
            return if (h > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
            } else {
                String.format(Locale.US, "%02d:%02d", m, sec)
            }
        }
    }
}

class RoomsViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val DIRECTORY_CACHE_TTL_MS = 45_000L
        private const val WHITEBOARD_DEBOUNCE_MS = 1800L
        private const val ACTIVITY_HEARTBEAT_MS = 45_000L
        private const val CHEER_COOLDOWN_MS = 3_000L
    }

    private var lastBroadcastActivityTitle: String = ""
    private var lastBroadcastActivityMs: Long = 0L
    private var lastBroadcastStartedAtMs: Long = 0L
    private val lastCheerSentMsByPeer = mutableMapOf<String, Long>()

    private val prefs = application.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
    private val repository = FirebaseRoomsRepository(application)
    private val leaderboardRepo = LeaderboardRepository(application)
    private val listenClient = FirestoreListenClient(application)
    val webRtcClient = WebRtcRoomClient(application)
    val mediaState: StateFlow<RoomMediaState> = webRtcClient.mediaState
    private val noisePlayer = ProceduralNoisePlayer()

    private val _uiState = MutableStateFlow(loadIdentity(RoomsUiState()))
    val uiState: StateFlow<RoomsUiState> = _uiState.asStateFlow()

    // Isolated hot-ticking flows so timer ticks & diagnostics never recompose the entire room LazyColumn
    private val _roomRemainingSeconds = MutableStateFlow(25 * 60)
    val roomRemainingSeconds: StateFlow<Int> = _roomRemainingSeconds.asStateFlow()

    private val _diagnosticsText = MutableStateFlow("Waiting for room sync…")
    val diagnosticsText: StateFlow<String> = _diagnosticsText.asStateFlow()

    // R2 Step 4: laser pulses on their own flow so room directory/roster changes
    // never recompose the notebook (and vice versa). RoomsUiState.laserPulses is
    // kept in sync for the rooms UI.
    private val _laserPulses = MutableStateFlow<List<LaserPointerPulse>>(emptyList())
    val laserPulsesState: StateFlow<List<LaserPointerPulse>> = _laserPulses.asStateFlow()

    // R2 Step 0: ink canvas (DualWhiteboardState) is owned by NotebookViewModel.
    // Bound once by the host activity via bindNotebook(); room sync only reads
    // shared strokes and calls NotebookViewModel.mergeRemoteSharedStrokes etc.
    private var notebookVm: NotebookViewModel? = null

    private val roomHlc: HybridLogicalClock = HybridLogicalClock(
        rawNodeId = runCatching { repository.getSelfPeerId() }.getOrDefault("local000")
    )
    private val deletedSharedStrokeIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun bindNotebook(notebook: NotebookViewModel) {
        notebookVm = notebook
        notebook.sharedHooks = NotebookViewModel.SharedHooks(
            onStrokeCommitted = { stroke, epoch ->
                val stamped = if (stroke.hlcTimestamp.isBlank() || stroke.epoch < epoch) {
                    stroke.copy(
                        authorUid = stroke.authorUid.ifBlank { repository.getSelfPeerId() },
                        epoch = maxOf(stroke.epoch, epoch),
                        createdAtMs = if (stroke.createdAtMs > 0L) stroke.createdAtMs else System.currentTimeMillis(),
                        hlcTimestamp = roomHlc.now().toHlcString()
                    )
                } else {
                    stroke
                }
                deletedSharedStrokeIds.remove(stamped.id)
                val encoded = WhiteboardModel.encode(WhiteboardEvent.Stroke(stamped))
                val sentP2p = webRtcClient.sendDataChannelMessage(encoded)
                webRtcClient.sendDataChannelMessage("editing|1")
                val room = _uiState.value.activeRoom
                if (room != null) {
                    // Always enqueue for durable Firestore/reconnect flush even when sentP2p > 0
                    // so late joiners, offline peers, and network handoffs never drop strokes.
                    pendingSharedStrokes.removeAll { it.id == stamped.id }
                    pendingSharedStrokes.add(stamped)
                    syncPendingStrokeCount()
                    if (!room.isOfflineFallback) {
                        scheduleSharedStrokeFlush(room.id, epoch)
                    } else {
                        _uiState.update {
                            it.copy(
                                isOfflineMode = true,
                                connectionState = RoomConnectionState.OFFLINE,
                                pendingStrokeCount = pendingSharedStrokes.size,
                                statusBanner = "Single-user offline mode — ${pendingSharedStrokes.size} stroke(s) queued to sync"
                            )
                        }
                    }
                    if (sentP2p == 0 && !room.isOfflineFallback && _uiState.value.participants.size > 1) {
                        _uiState.update {
                            it.copy(
                                connectionState = RoomConnectionState.RECONNECTING,
                                statusBanner = it.statusBanner ?: "Syncing strokes via cloud relay (P2P reconnecting)"
                            )
                        }
                    }
                }
            },
            onStrokeUndone = { removed ->
                pendingSharedStrokes.removeAll { it.id == removed.id }
                syncPendingStrokeCount()
                deletedSharedStrokeIds.add(removed.id)
                webRtcClient.sendDataChannelMessage(
                    WhiteboardModel.encode(WhiteboardEvent.Undo(removed.id))
                )
                val room = _uiState.value.activeRoom
                if (room != null && !room.isOfflineFallback) {
                    viewModelScope.launch { repository.deleteWhiteboardStroke(room.id, removed.id) }
                }
            },
            onStrokeRestored = { restored, epoch ->
                val stamped = restored.copy(
                    authorUid = restored.authorUid.ifBlank { repository.getSelfPeerId() },
                    epoch = maxOf(restored.epoch, epoch),
                    hlcTimestamp = roomHlc.now().toHlcString()
                )
                deletedSharedStrokeIds.remove(stamped.id)
                webRtcClient.sendDataChannelMessage(
                    WhiteboardModel.encode(WhiteboardEvent.Stroke(stamped))
                )
                val room = _uiState.value.activeRoom
                if (room != null) {
                    pendingSharedStrokes.removeAll { it.id == stamped.id }
                    pendingSharedStrokes.add(stamped)
                    syncPendingStrokeCount()
                    if (!room.isOfflineFallback) {
                        scheduleSharedStrokeFlush(room.id, epoch)
                    }
                }
            },
            onWhiteboardCleared = { oldEpoch, newEpoch ->
                wbFlushJob?.cancel()
                deletedSharedStrokeIds.clear()
                webRtcClient.sendDataChannelMessage(
                    WhiteboardModel.encode(WhiteboardEvent.Clear)
                )
                val room = _uiState.value.activeRoom
                if (room != null && !room.isOfflineFallback) {
                    viewModelScope.launch {
                        flushPendingSharedStrokes(room.id, oldEpoch)
                        repository.clearWhiteboard(room.id, newEpoch)
                    }
                } else {
                    pendingSharedStrokes.clear()
                    syncPendingStrokeCount()
                }
            },
            onLaserPulse = { pulse -> addLaserPulse(pulse) },
            onSharedLaser = { pulse ->
                webRtcClient.sendDataChannelMessage("laser|${pulse.x}|${pulse.y}|${pulse.colorArgb}")
            }
        )
    }

    /** v3.6.9 G3: Broadcasts active-editing presence state to peers in the room. */
    fun notifyLocalEditing(isEditing: Boolean) {
        if (_uiState.value.activeRoom == null) return
        webRtcClient.sendDataChannelMessage("editing|${if (isEditing) 1 else 0}")
    }

    private val pendingSharedStrokes = CopyOnWriteArrayList<SharedStroke>()
    private var wbFlushJob: Job? = null

    private var timerTickerJob: Job? = null
    private var roomSyncJob: Job? = null
    private var heartbeatJob: Job? = null
    private var wbPollJob: Job? = null
    private var joinJob: Job? = null
    private var lastJoinRetry: (() -> Unit)? = null
    private var directoryPollJob: Job? = null

    // R2 Step 1: WebChannel listen document cache (only touched by the room-sync collector).
    private var cachedRoomDoc: JSONObject? = null
    private val cachedParticipants = linkedMapOf<String, JSONObject>()
    private val cachedMessages = linkedMapOf<String, JSONObject>()
    private val cachedSignals = linkedMapOf<String, JSONObject>()
    private val cachedWhiteboard = linkedMapOf<String, JSONObject>()
    private val listenCurrentTargets = mutableSetOf<Int>()
    private val prunedGhostPeerIds = mutableSetOf<String>()
    private var useStreaming: Boolean = false

    // Polling-fallback cycle state (extracted from the old while-loop locals).
    private var pollCycleCount: Int = 0
    private var pollConsecutiveQuotaErrors: Int = 0
    private var pollLastRemoteIds: Set<String> = emptySet()

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var lastNetworkHandle: Long = -1L
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = handleNetworkChange(network.networkHandle)
        override fun onLost(network: Network) = handleNetworkChange(-1L)
    }
    private var isRoomsTabVisible: Boolean = false
    private var isAppForeground: Boolean = true
    private var lastDirectoryFetchMs: Long = 0L
    private var lastLocalTimerActionMs: Long = 0L
    private var lastSyncedRemoteUpdatedAtMs: Long = 0L
    private var roomSessionStartMs: Long = 0L
    private var activeRoomSessionId: String? = null
    private val savedRoomSessions = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    init {
        webRtcClient.onDataChannelMessage = { remoteUid, message ->
            handleP2pDataChannelMessage(remoteUid, message)
        }
        // v3.6.11 G1: Replay queued strokes deterministically when a peer DataChannel opens,
        // and explicitly surface RECONNECTING state when channels close.
        webRtcClient.onDataChannelStateChanged = { _, isOpen ->
            val room = _uiState.value.activeRoom
            if (room != null) {
                if (isOpen) {
                    replayPendingStrokesOverP2p()
                    _uiState.update {
                        it.copy(
                            connectionState = if (it.isOfflineMode) RoomConnectionState.RECONNECTING else RoomConnectionState.CONNECTED,
                            pendingStrokeCount = pendingSharedStrokes.size
                        )
                    }
                    if (!room.isOfflineFallback && pendingSharedStrokes.isNotEmpty()) {
                        scheduleSharedStrokeFlush(room.id, notebookVm?.whiteboardState?.value?.clearEpoch ?: 0)
                    }
                } else if (!webRtcClient.hasOpenDataChannel() && _uiState.value.participants.size > 1) {
                    _uiState.update {
                        it.copy(
                            connectionState = if (it.isOfflineMode) RoomConnectionState.OFFLINE else RoomConnectionState.RECONNECTING,
                            statusBanner = it.statusBanner ?: "Peer channel interrupted — strokes queued to replay"
                        )
                    }
                }
            }
        }
        // R2 Step 4: ICE-exhausted peers leave the roster and Firestore, not just local state.
        webRtcClient.onPeerFailed = { peerId ->
            val room = _uiState.value.activeRoom
            if (room != null) {
                cachedParticipants.remove(peerId)
                _uiState.update { st -> st.copy(participants = st.participants.filterNot { it.peerId == peerId }) }
                viewModelScope.launch { repository.deleteParticipantAndSignals(room.id, peerId) }
            }
        }
        lastNetworkHandle = connectivityManager?.activeNetwork?.networkHandle ?: -1L
        runCatching { connectivityManager?.registerDefaultNetworkCallback(networkCallback) }
        refreshPodsState()
    }

    private fun syncPendingStrokeCount() {
        val count = pendingSharedStrokes.size
        _uiState.update { if (it.pendingStrokeCount == count) it else it.copy(pendingStrokeCount = count) }
    }

    private fun replayPendingStrokesOverP2p() {
        if (!webRtcClient.hasOpenDataChannel()) return
        for (stroke in pendingSharedStrokes.toList()) {
            webRtcClient.sendDataChannelMessage(WhiteboardModel.encode(WhiteboardEvent.Stroke(stroke)))
        }
    }

    private fun handleNetworkChange(newHandle: Long) {
        if (newHandle == lastNetworkHandle) return
        val previous = lastNetworkHandle
        lastNetworkHandle = newHandle
        val room = _uiState.value.activeRoom ?: return
        if (newHandle == -1L) {
            _uiState.update {
                it.copy(
                    isOfflineMode = true,
                    connectionState = RoomConnectionState.OFFLINE,
                    pendingStrokeCount = pendingSharedStrokes.size,
                    statusBanner = if (pendingSharedStrokes.isNotEmpty()) {
                        "Offline fallback — ${pendingSharedStrokes.size} stroke(s) queued to sync"
                    } else {
                        "Single-user offline mode — changes will sync on reconnect"
                    }
                )
            }
            return
        }
        if (previous == -1L) return // first registration callback for the already-active network
        // R2 Step 4 / v3.6.11 G1: WiFi <-> 4G switch — surface RECONNECTING, restart ICE,
        // replay queued strokes, and reopen the stream.
        _uiState.update {
            it.copy(
                connectionState = RoomConnectionState.RECONNECTING,
                statusBanner = if (pendingSharedStrokes.isNotEmpty()) {
                    "Reconnecting — replaying ${pendingSharedStrokes.size} queued stroke(s)…"
                } else {
                    "Reconnecting room sync…"
                }
            )
        }
        webRtcClient.restartIceForAllPeers()
        replayPendingStrokesOverP2p()
        roomSyncJob?.cancel()
        startRoomLoops(room.id)
    }

    private fun handleP2pDataChannelMessage(remoteUid: String, message: String) {
        when {
            message.startsWith("wb1|") -> {
                val event = runCatching { WhiteboardModel.decode(message) }.getOrNull() ?: return
                when (event) {
                    is WhiteboardEvent.Stroke -> {
                        if (event.value.hlcTimestamp.isNotBlank()) {
                            roomHlc.receive(event.value.hlcTimestamp)
                        }
                        deletedSharedStrokeIds.remove(event.value.id)
                        val nowMs = System.currentTimeMillis()
                        _uiState.update { state ->
                            state.copy(activeEditors = state.activeEditors + (remoteUid to nowMs))
                        }
                    }
                    is WhiteboardEvent.Undo -> deletedSharedStrokeIds.add(event.strokeId)
                    WhiteboardEvent.Clear -> deletedSharedStrokeIds.clear()
                }
                notebookVm?.applyRemoteStrokeEvent(event)
            }
            message.startsWith("editing|") -> {
                val active = message.removePrefix("editing|").trim() == "1"
                val nowMs = System.currentTimeMillis()
                _uiState.update { state ->
                    val nextEditors = if (active) {
                        state.activeEditors + (remoteUid to nowMs)
                    } else {
                        state.activeEditors - remoteUid
                    }
                    state.copy(activeEditors = nextEditors)
                }
            }
            message.startsWith("laser|") -> {
                val parts = message.split('|')
                val x = parts.getOrNull(1)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: return
                val y = parts.getOrNull(2)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: return
                val color = parts.getOrNull(3)?.toLongOrNull() ?: 0xFFFF2A85
                addLaserPulse(LaserPointerPulse(x = x, y = y, colorArgb = color))
            }
            message.startsWith("timer|") -> {
                val parts = message.split('|')
                val running = parts.getOrNull(1) == "1"
                val remaining = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 86400) ?: return
                _roomRemainingSeconds.value = remaining
                _uiState.update { it.copy(roomTimerRunning = running, roomRemainingSeconds = remaining) }
            }
            message.startsWith("activity|") -> {
                val payload = message.removePrefix("activity|")
                val parts = payload.split('|')
                val title = parts.getOrNull(0)?.trim().orEmpty()
                val startedAtMs = parts.getOrNull(1)?.toLongOrNull() ?: System.currentTimeMillis()
                _uiState.update { state ->
                    val next = if (title.isBlank()) {
                        state.peerActivities - remoteUid
                    } else {
                        state.peerActivities + (remoteUid to title.take(64))
                    }
                    val nextDetails = if (title.isBlank()) {
                        state.peerActivityDetails - remoteUid
                    } else {
                        state.peerActivityDetails + (remoteUid to PeerActivityEntry(title.take(48), startedAtMs))
                    }
                    state.copy(peerActivities = next, peerActivityDetails = nextDetails)
                }
            }
            message.startsWith("cheer|") -> {
                val parts = message.split('|')
                val targetPeerId = parts.getOrNull(1)?.trim().orEmpty()
                val emoji = parts.getOrNull(2)?.trim().orEmpty()
                if (targetPeerId.isNotBlank() && emoji in setOf("🔥", "⚡", "🎯")) {
                    triggerCheerPulse(targetPeerId, emoji)
                }
            }
        }
    }

    private fun addLaserPulse(pulse: LaserPointerPulse) {
        val now = System.currentTimeMillis()
        val fresh = (_laserPulses.value.filter { now - it.createdAtMs < 1500L } + pulse).takeLast(8)
        _laserPulses.value = fresh
        _uiState.update { state -> state.copy(laserPulses = fresh) }
        viewModelScope.launch {
            delay(1550L)
            val now2 = System.currentTimeMillis()
            val pruned = _laserPulses.value.filter { now2 - it.createdAtMs < 1500L }
            if (pruned.size != _laserPulses.value.size) {
                _laserPulses.value = pruned
                _uiState.update { state -> state.copy(laserPulses = pruned) }
            }
        }
    }

    private fun loadIdentity(base: RoomsUiState): RoomsUiState {
        val name = prefs.getString(FocusViewModel.KEY_STUDENT_NAME, "Scholar")?.ifBlank { "Scholar" } ?: "Scholar"
        val initials = prefs.getString(FocusViewModel.KEY_STUDENT_INITIALS, "OM")?.ifBlank { "OM" } ?: "OM"
        val subject = prefs.getString(FocusViewModel.KEY_SUBJECT_TAG, "General")?.ifBlank { "General" } ?: "General"
        val selectedStream = AcademicStreams.getSelectedStream(prefs)
        val streams = AcademicStreams.getAllStreams(prefs)
        return base.copy(
            studentName = name,
            studentInitials = initials,
            studentSubject = subject,
            selectedStreamId = selectedStream.id,
            availableStreams = streams,
            streamSubjects = selectedStream.subjects
        )
    }

    fun refreshIdentity() {
        _uiState.update { loadIdentity(it) }
    }

    fun setRoomsTabVisible(visible: Boolean) {
        if (isRoomsTabVisible == visible) return
        isRoomsTabVisible = visible
        updateDirectoryPolling()
    }

    fun setAppForeground(foreground: Boolean) {
        if (isAppForeground == foreground) return
        isAppForeground = foreground
        updateDirectoryPolling()
        if (foreground) {
            // R2 Step 4: on return to foreground, re-negotiate instead of assuming
            // the pre-background peer connections and listen stream are still alive.
            val room = _uiState.value.activeRoom
            if (room != null) {
                webRtcClient.restartIceForAllPeers()
                roomSyncJob?.cancel()
                startRoomLoops(room.id)
            }
        }
    }

    private fun updateDirectoryPolling() {
        val shouldPoll = isRoomsTabVisible && isAppForeground && _uiState.value.activeRoom == null
        if (!shouldPoll) {
            directoryPollJob?.cancel()
            directoryPollJob = null
            return
        }
        if (directoryPollJob?.isActive == true) return
        directoryPollJob = viewModelScope.launch {
            while (isRoomsTabVisible && isAppForeground && _uiState.value.activeRoom == null) {
                refreshDirectory(force = false)
                delay(DIRECTORY_CACHE_TTL_MS)
            }
        }
    }

    fun refreshDirectory(force: Boolean = false) {
        val nowMs = System.currentTimeMillis()
        if (!force &&
            _uiState.value.rooms.isNotEmpty() &&
            (nowMs - lastDirectoryFetchMs) < DIRECTORY_CACHE_TTL_MS
        ) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDirectory = true) }
            val fetched = kotlinx.coroutines.withTimeoutOrNull(5_000L) {
                repository.fetchPublicRooms()
            }
            val (list, offline) = fetched ?: (_uiState.value.rooms to true)
            if (!offline) {
                lastDirectoryFetchMs = System.currentTimeMillis()
            }
            val rawError = if (fetched == null) "Connection timed out" else repository.lastSyncError
            val errorReason = if (offline) formatSyncError(rawError) ?: "Sync unavailable" else null
            _uiState.update {
                it.copy(
                    rooms = list,
                    isLoadingDirectory = false,
                    isOfflineMode = offline,
                    isPermissionDenied = offline && repository.isPermissionDenied,
                    syncErrorReason = errorReason,
                    statusBanner = if (offline) {
                        if (isQuotaExceededError(rawError)) errorReason else "Offline / local sync mode: $errorReason"
                    } else if (!rawError.isNullOrBlank() && !isQuotaExceededError(rawError)) {
                        // Genuine cloud failure only: a tripped daily cloud budget is an
                        // auto-handled safety brake (P2P + Offline fallback), not a retry alarm.
                        "Cloud sync retrying: ${formatSyncError(rawError)}"
                    } else {
                        null
                    }
                )
            }
        }
    }

    fun syncActiveRoomNow() {
        val room = _uiState.value.activeRoom ?: return
        roomSyncJob?.cancel()
        startRoomLoops(room.id)
    }

    fun updateJoinCode(raw: String) {
        val normalized = FirebaseRoomsRepository.normalizeRoomCode(raw).take(16)
        _uiState.update { it.copy(joinCodeInput = normalized, statusBanner = null) }
    }

    fun createRoom(
        name: String,
        subject: String,
        isPrivate: Boolean,
        focusMinutes: Int = 25
    ) {
        val state = _uiState.value
        if (state.isEnteringRoom) return
        lastJoinRetry = { createRoom(name, subject, isPrivate, focusMinutes) }
        beginJoinFinding("Finding room…")
        joinJob = viewModelScope.launch {
            try {
                val room = repository.createRoom(
                    name = name,
                    subject = subject,
                    isPrivate = isPrivate,
                    hostName = state.studentName,
                    hostInitials = state.studentInitials,
                    focusMinutes = focusMinutes
                )
                enterRoom(room)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failJoin(error.message?.takeIf { it.isNotBlank() } ?: "Couldn't create the room. Check your connection and try again.")
            }
        }
    }

    private fun beginJoinFinding(statusText: String) {
        _uiState.update {
            it.copy(
                isEnteringRoom = true,
                joinPhase = JoinPhase.FINDING_ROOM,
                joinFailureReason = null,
                enteringStatusText = statusText,
                statusBanner = null
            )
        }
    }

    private fun failJoin(reason: String) {
        _uiState.update {
            it.copy(
                isEnteringRoom = false,
                joinPhase = JoinPhase.FAILED,
                joinFailureReason = reason,
                statusBanner = null
            )
        }
    }

    fun cancelJoin() {
        when (_uiState.value.joinPhase) {
            JoinPhase.FINDING_ROOM -> {
                joinJob?.cancel()
                joinJob = null
                _uiState.update {
                    it.copy(
                        isEnteringRoom = false,
                        joinPhase = JoinPhase.IDLE,
                        joinFailureReason = null,
                        statusBanner = null
                    )
                }
            }
            JoinPhase.CONNECTING_PEERS -> leaveActiveRoom()
            else -> Unit
        }
    }

    fun retryJoin() {
        lastJoinRetry?.invoke()
    }

    fun dismissJoinFailure() {
        lastJoinRetry = null
        _uiState.update { it.copy(joinPhase = JoinPhase.IDLE, joinFailureReason = null) }
    }

    private fun markRoomConnected() {
        _uiState.update { state ->
            if (state.joinPhase == JoinPhase.CONNECTING_PEERS) {
                state.copy(
                    joinPhase = JoinPhase.CONNECTED,
                    isEnteringRoom = false,
                    enteringStatusText = "Connected"
                )
            } else state
        }
    }

    fun joinByCode(rawCode: String = _uiState.value.joinCodeInput) {
        val state = _uiState.value
        if (state.isEnteringRoom) return
        val clean = FirebaseRoomsRepository.normalizeRoomCode(rawCode)
        lastJoinRetry = { joinByCode() }
        if (clean.length < 3) {
            failJoin("Enter a valid room code (at least 3 characters).")
            return
        }
        beginJoinFinding("Finding room…")
        joinJob = viewModelScope.launch {
            try {
                val room = repository.joinRoomByCode(
                    rawCode = clean,
                    displayName = state.studentName,
                    initials = state.studentInitials,
                    subject = state.studentSubject
                )
                enterRoom(room)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IllegalArgumentException) {
                failJoin(error.message ?: "That room doesn't exist. Check the code and try again.")
            } catch (error: IllegalStateException) {
                failJoin(error.message ?: "Unable to authenticate with Firebase.")
            } catch (error: Exception) {
                failJoin(error.message?.takeIf { it.isNotBlank() } ?: "Couldn't join the room. Check your connection and try again.")
            }
        }
    }

    fun joinPublicRoom(room: StudyRoom) {
        val state = _uiState.value
        if (state.isEnteringRoom) return
        lastJoinRetry = { joinPublicRoom(room) }
        beginJoinFinding("Finding room…")
        joinJob = viewModelScope.launch {
            try {
                val joined = repository.joinPublicRoom(
                    room = room,
                    displayName = state.studentName,
                    initials = state.studentInitials,
                    subject = state.studentSubject
                )
                enterRoom(joined)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IllegalArgumentException) {
                failJoin(error.message ?: "That room is no longer active. Pick another room or try again.")
            } catch (error: IllegalStateException) {
                failJoin(error.message ?: "Unable to authenticate with Firebase.")
            } catch (error: Exception) {
                failJoin(error.message?.takeIf { it.isNotBlank() } ?: "Couldn't join the room. Check your connection and try again.")
            }
        }
    }

    private fun enterRoom(room: StudyRoom) {
        val state = _uiState.value
        val initialSeconds = computeInitialSeconds(room)
        _roomRemainingSeconds.value = initialSeconds
        pendingSharedStrokes.clear()
        deletedSharedStrokeIds.clear()
        _uiState.update {
            it.copy(
                activeEditors = emptyMap(),
                pendingStrokeCount = 0,
                connectionState = if (room.isOfflineFallback) RoomConnectionState.OFFLINE else RoomConnectionState.CONNECTING
            )
        }
        notebookVm?.resetSharedStrokes()
        val ctx = getApplication<Application>()
        if (room.isPod) {
            PodStore.savePod(
                ctx,
                StudyPod(
                    podId = room.code,
                    name = room.name,
                    examGoal = room.podGoal.ifBlank { room.subject },
                    weeklyTargetMinutes = room.podWeeklyTargetMinutes,
                    scheduleText = room.podScheduleText.ifBlank { "Daily 7:00 PM • 50/10" },
                    isPrivate = room.isPrivate,
                    lowBandwidthMode = room.podLowBandwidth || state.lowBandwidthMode,
                    memberCount = room.activeCount.coerceAtLeast(1),
                    hostUid = room.hostUid,
                    createdAtMs = room.updatedAtMs
                )
            )
        }
        val cachedCheckIns = PodLogic.filterVisibleCheckIns(
            PodStore.getCheckIns(ctx, room.id),
            state.blockedUids
        )
        val savedPods = PodStore.getSavedPods(ctx)
        _uiState.update {
            it.copy(
                // R2 Step 3: room found; stay on the Joining screen until the first
                // successful sync marks the room CONNECTED (see markRoomConnected).
                isEnteringRoom = true,
                joinPhase = JoinPhase.CONNECTING_PEERS,
                joinFailureReason = null,
                enteringStatusText = "Connecting to peers…",
                activeRoom = room,
                participants = listOf(localParticipant(state, room)),
                messages = emptyList(),
                savedPods = savedPods,
                podCheckIns = cachedCheckIns,
                roomRemainingSeconds = initialSeconds,
                roomTimerRunning = room.isRunning,
                isOfflineMode = room.isOfflineFallback,
                syncErrorReason = if (room.isOfflineFallback) formatSyncError(repository.lastSyncError) else null,
                joinCodeInput = "",
                statusBanner = if (room.isOfflineFallback) {
                    val raw = repository.lastSyncError
                    val reason = formatSyncError(raw)
                    when {
                        isQuotaExceededError(raw) -> reason
                        !reason.isNullOrBlank() -> "Offline room mode ($reason)"
                        else -> "Offline room mode (syncs when online)"
                    }
                } else null
            )
        }
        roomSessionStartMs = System.currentTimeMillis()
        activeRoomSessionId = room.id
        savedRoomSessions.remove(room.id)
        directoryPollJob?.cancel()
        directoryPollJob = null
        startRoomLoops(room.id)
    }

    private fun computeInitialSeconds(room: StudyRoom): Int {
        if (room.isRunning && room.timerEndAtMs > System.currentTimeMillis()) {
            val diffSec = ((room.timerEndAtMs - System.currentTimeMillis()) / 1000L).toInt()
            if (diffSec > 0) return diffSec
        }
        return room.timerDurationSec.coerceIn(60, 86400)
    }

    private fun startRoomLoops(roomId: String) {
        timerTickerJob?.cancel()
        roomSyncJob?.cancel()
        heartbeatJob?.cancel()
        wbPollJob?.cancel()
        lastSyncedRemoteUpdatedAtMs = 0L
        pollCycleCount = 0
        pollConsecutiveQuotaErrors = 0
        pollLastRemoteIds = emptySet()
        clearListenCache()

        timerTickerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _uiState.value
                if (current.activeRoom == null) break
                val curSec = _roomRemainingSeconds.value
                if (current.roomTimerRunning && curSec > 0) {
                    val next = curSec - 1
                    _roomRemainingSeconds.value = next
                    if (next == 0) {
                        _uiState.update { it.copy(roomRemainingSeconds = 0, roomTimerRunning = false) }
                    }
                }
            }
        }

        // R2 Step 1: presence still needs periodic writes — one heartbeat every 30 s.
        // Reads no longer poll: the listen stream below pushes every change.
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                delay(RoomSessionLogic.ROOM_HEARTBEAT_INTERVAL_MS)
                val state = _uiState.value
                val room = state.activeRoom ?: break
                if (room.id != roomId) break
                val media = mediaState.value
                repository.updateLocalMediaState(
                    roomId = roomId,
                    displayName = state.studentName,
                    initials = state.studentInitials,
                    subject = room.subject,
                    status = if (state.roomTimerRunning) "FOCUSING" else "LOCKED_IN",
                    micEnabled = media.isMicEnabled,
                    camEnabled = media.isCameraEnabled,
                    timerShared = media.isTimerShared,
                    studyIntent = state.studyIntent
                )
            }
        }

        // Whiteboard is not a listen target (deployed rules REMOVE-deny whiteboard
        // listen queries — verified by live probe). Live strokes arrive over the
        // WebRTC DataChannel; this REST loop only backfills missed/shared state
        // while streaming (the polling fallback already fetches it every cycle).
        wbPollJob = viewModelScope.launch {
            while (isActive) {
                delay(4_000L)
                val state = _uiState.value
                val room = state.activeRoom ?: break
                if (room.id != roomId) break
                if (!useStreaming || room.isOfflineFallback) continue
                val wb = notebookVm?.whiteboardState?.value ?: DualWhiteboardState()
                if (wb.isCollapsed && wb.mode == WhiteboardMode.PERSONAL) continue
                val (remoteStrokes, remoteEpoch) = repository.fetchWhiteboardState(roomId)
                notebookVm?.mergeRemoteSharedStrokes(remoteStrokes, remoteEpoch, pendingSharedStrokes.toList())
            }
        }

        roomSyncJob = viewModelScope.launch { runRoomSync(roomId) }

        // Never trap the user on the Joining screen when sync is slow or offline.
        viewModelScope.launch {
            delay(10_000L)
            val state = _uiState.value
            if (state.joinPhase == JoinPhase.CONNECTING_PEERS && state.activeRoom?.id == roomId) {
                markRoomConnected()
            }
        }
    }

    /**
     * R2 Step 1: streaming-first room sync. One WebChannel listen session pushes
     * room/participants/messages/connections/whiteboard changes as they happen.
     * After two consecutive stream failures the previous REST polling cycle runs
     * for 60 s — the fallback stays until streaming is verified on both devices
     * for a week (plan guardrail) — then streaming is retried from scratch.
     */
    private suspend fun runRoomSync(roomId: String) {
        pollOnceSafely(roomId) // seed timer/roster/signals before the stream snapshot lands
        var consecutiveStreamFailures = 0
        while (true) {
            if (_uiState.value.activeRoom?.id != roomId) return
            try {
                useStreaming = true
                collectListenSession(roomId) { consecutiveStreamFailures = 0 }
                consecutiveStreamFailures++
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                consecutiveStreamFailures++
            }
            useStreaming = false
            if (_uiState.value.activeRoom?.id != roomId) return
            if (RoomSessionLogic.shouldFallbackToPolling(consecutiveStreamFailures)) {
                val untilMs = System.currentTimeMillis() + 60_000L
                while (System.currentTimeMillis() < untilMs && _uiState.value.activeRoom?.id == roomId) {
                    delay(pollOnceSafely(roomId))
                }
                consecutiveStreamFailures = 0
                continue
            }
            delay(RoomSessionLogic.streamRetryDelayMs(consecutiveStreamFailures))
        }
    }

    private suspend fun collectListenSession(roomId: String, onHealthyStream: () -> Unit) {
        clearListenCache()
        pollOnceSafely(roomId) // instant seed; the stream snapshot replaces it within a second
        var healthySignalled = false
        listenClient.roomEvents(roomId) { PresenceAuth.getIdToken(getApplication()) }.collect { event ->
            if (_uiState.value.activeRoom?.id != roomId) throw CancellationException("room changed")
            when (event) {
                is RoomListenEvent.DocumentUpsert -> cacheListenDocument(roomId, event.path, event.document)
                is RoomListenEvent.DocumentDeleted -> removeListenDocument(roomId, event.path)
                is RoomListenEvent.TargetCurrent -> {
                    if (event.targetId < 0) listenCurrentTargets.addAll(1..4) else listenCurrentTargets.add(event.targetId)
                    if (listenCurrentTargets.size >= 4 && !healthySignalled) {
                        healthySignalled = true
                        onHealthyStream()
                    }
                }
                RoomListenEvent.ResyncRequired -> {
                    clearListenCache()
                    pollOnceSafely(roomId)
                    return@collect
                }
            }
            applyListenSnapshot(roomId)
        }
    }

    private fun clearListenCache() {
        cachedRoomDoc = null
        cachedParticipants.clear()
        cachedMessages.clear()
        cachedSignals.clear()
        cachedWhiteboard.clear()
        listenCurrentTargets.clear()
        prunedGhostPeerIds.clear()
    }

    private fun roomDocumentPath(roomId: String): String =
        "projects/${FirebaseRoomsRepository.PROJECT_ID}/databases/(default)/documents/rooms/$roomId"

    private fun cacheListenDocument(roomId: String, path: String, document: JSONObject) {
        val docId = path.substringAfterLast('/')
        when {
            path == roomDocumentPath(roomId) -> cachedRoomDoc = document
            path.contains("/participants/") -> cachedParticipants[docId] = document
            path.contains("/messages/") -> cachedMessages[docId] = document
            path.contains("/connections/") -> cachedSignals[docId] = document
            path.contains("/whiteboard/") -> cachedWhiteboard[docId] = document
        }
    }

    private fun removeListenDocument(roomId: String, path: String) {
        val docId = path.substringAfterLast('/')
        when {
            path == roomDocumentPath(roomId) -> cachedRoomDoc = null
            path.contains("/participants/") -> cachedParticipants.remove(docId)
            path.contains("/messages/") -> cachedMessages.remove(docId)
            path.contains("/connections/") -> cachedSignals.remove(docId)
            path.contains("/whiteboard/") -> cachedWhiteboard.remove(docId)
        }
    }

    private suspend fun applyListenSnapshot(roomId: String) {
        val current = _uiState.value
        val room = current.activeRoom ?: return
        if (room.id != roomId) return
        val selfPeerId = repository.getSelfPeerId()
        pruneGhostParticipants(roomId, selfPeerId)
        val remoteRoom = cachedRoomDoc?.let { repository.parseRoomDoc(it) }
        val participants = cachedParticipants.values.mapNotNull { repository.parseParticipantDoc(it, selfPeerId) }
        val selfUid = PresenceAuth.getUid(getApplication())
        val messages = cachedMessages.values.mapNotNull { repository.parseMessageDoc(it, selfUid) }.sortedBy { it.timestampMs }
        val signals = cachedSignals.values.mapNotNull { repository.parseConnectionDoc(it) }
        // Whiteboard state is merged by the dedicated 4 s REST loop (see startRoomLoops),
        // not by listen snapshots — whiteboard is not a listen target.
        applyRemoteState(roomId, remoteRoom, participants, messages, null, signals, reconcileSignals = true)
    }

    /** R2 Step 4: heartbeat older than the 45 s prune window = ghost; delete its Firestore doc once. */
    private fun pruneGhostParticipants(roomId: String, selfPeerId: String) {
        val nowMs = System.currentTimeMillis()
        for ((docId, doc) in cachedParticipants.entries.toList()) {
            val fields = doc.optJSONObject("fields") ?: continue
            val peerId = fields.optJSONObject("peerId")?.optString("stringValue").orEmpty().ifBlank { docId }
            if (peerId == selfPeerId) continue
            val heartbeatMs = FirebaseRoomsRepository.parseParticipantTimestamp(fields)
            if (FirebaseRoomsRepository.isParticipantHeartbeatActive(heartbeatMs, nowMs)) continue
            if (!prunedGhostPeerIds.add(peerId)) continue
            cachedParticipants.remove(docId)
            viewModelScope.launch { repository.deleteParticipant(roomId, peerId) }
        }
    }

    /**
     * One poll cycle that never kills the room-sync job. Authentication or parsing failures
     * return the normal retry delay; cancellation still propagates.
     */
    private suspend fun pollOnceSafely(roomId: String): Long = try {
        pollOnce(roomId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        3500L
    }

    /** One legacy REST polling cycle (stream seed + fallback). Returns the adaptive delay. */
    private suspend fun pollOnce(roomId: String): Long {
        val current = _uiState.value
        val room = current.activeRoom ?: return 3500L
        if (room.id != roomId) return 3500L
        val status = if (current.roomTimerRunning) "FOCUSING" else "LOCKED_IN"

        val (syncTriple, wbPair) = coroutineScope {
            val roomSyncDeferred = async {
                val media = mediaState.value
                repository.syncRoomState(
                    roomId = roomId,
                    displayName = current.studentName,
                    initials = current.studentInitials,
                    subject = room.subject,
                    status = status,
                    micEnabled = media.isMicEnabled,
                    camEnabled = media.isCameraEnabled,
                    timerShared = media.isTimerShared,
                    studyIntent = current.studyIntent
                )
            }
            val wbSnapshot = notebookVm?.whiteboardState?.value ?: DualWhiteboardState()
            val shouldPollWhiteboard = !room.isOfflineFallback &&
                !(wbSnapshot.isCollapsed && wbSnapshot.mode == WhiteboardMode.PERSONAL)
            val wbDeferred = async {
                if (shouldPollWhiteboard) repository.fetchWhiteboardState(roomId) else null
            }
            roomSyncDeferred.await() to wbDeferred.await()
        }

        val (remoteRoom, participants, messages) = syncTriple
        val localPeerId = repository.getSelfPeerId()
        val roster = mergeLocalParticipant(participants, localPeerId, current, room)
        val activeRemoteIds = RoomSessionLogic.activeRemotePeerIds(roster, localPeerId)

        // Poll WebRTC signals every cycle during peer negotiation, and every 3rd cycle once settled
        val peerStates = mediaState.value.peerConnectionStates
        val allPeersConnected = activeRemoteIds.isNotEmpty() && activeRemoteIds.all {
            peerStates[it]?.startsWith("Connected") == true
        }
        val shouldPollSignals = !allPeersConnected || activeRemoteIds != pollLastRemoteIds || (pollCycleCount % 3 == 0)
        pollLastRemoteIds = activeRemoteIds
        val signals = if (shouldPollSignals) repository.fetchRoomSignals(roomId) else emptyList()

        applyRemoteState(roomId, remoteRoom, participants, messages, wbPair, signals, reconcileSignals = shouldPollSignals)
        pollCycleCount++
        return if (pollConsecutiveQuotaErrors > 0) {
            (60_000L shl (pollConsecutiveQuotaErrors - 1).coerceAtMost(2)).coerceAtMost(300_000L)
        } else if (allPeersConnected) {
            3500L
        } else {
            500L // negotiating (offer/answer/ICE not yet complete): poll fast to cut join time
        }
    }

    /** Shared merge of one remote snapshot (streamed or polled) into UI state. */
    private suspend fun applyRemoteState(
        roomId: String,
        remoteRoom: StudyRoom?,
        participants: List<RoomParticipant>,
        messages: List<RoomMessage>,
        wbPair: Pair<List<SharedStroke>, Int>?,
        signals: List<RoomConnectionSignal>,
        reconcileSignals: Boolean
    ) {
        val current = _uiState.value
        val room = current.activeRoom ?: return
        val localPeerId = repository.getSelfPeerId()
        val roster = mergeLocalParticipant(participants, localPeerId, current, room)
        val activeRemoteIds = RoomSessionLogic.activeRemotePeerIds(roster, localPeerId)

        if (reconcileSignals) {
            webRtcClient.reconcilePeers(localPeerId, activeRemoteIds, signals) { from, to, offer, answer, candidates, forOfferer ->
                viewModelScope.launch {
                    repository.upsertConnectionSignal(roomId, from, to, offer, answer, candidates, forOfferer)
                }
            }
            signals.filter { signal ->
                signal.fromUid == localPeerId || signal.toUid == localPeerId
            }.filter { signal ->
                val remoteId = if (signal.fromUid == localPeerId) signal.toUid else signal.fromUid
                remoteId !in activeRemoteIds
            }.forEach { signal ->
                repository.deleteConnectionSignal(roomId, signal.id)
            }
        }

        if (wbPair != null) {
            val (remoteStrokes, remoteEpoch) = wbPair
            remoteStrokes.forEach { if (it.hlcTimestamp.isNotBlank()) roomHlc.receive(it.hlcTimestamp) }
            notebookVm?.mergeRemoteSharedStrokes(
                remoteStrokes = remoteStrokes,
                remoteClearEpoch = remoteEpoch,
                pendingLocalStrokes = pendingSharedStrokes.toList(),
                deletedStrokeIds = deletedSharedStrokeIds.toSet()
            )
            if (remoteRoom != null && pendingSharedStrokes.isNotEmpty()) {
                scheduleSharedStrokeFlush(roomId, maxOf(remoteEpoch, notebookVm?.whiteboardState?.value?.clearEpoch ?: 0))
            }
        }

        val nextDiag = repository.connectionDiagnostics() +
            "\nSignal: ${if (useStreaming) "WebChannel streaming" else "REST polling fallback"}" +
            "\nWebRTC: " + (webRtcClient.peerDiagnostics().ifBlank { "no remote peers yet" })
        if (_diagnosticsText.value != nextDiag) {
            _diagnosticsText.value = nextDiag
        }

        var nextRemaining = _roomRemainingSeconds.value
        var nextRunning = current.roomTimerRunning
        var nextOffline = current.isOfflineMode
        var nextBanner = current.statusBanner

        if (remoteRoom != null) {
            pollConsecutiveQuotaErrors = 0
            nextOffline = false
            nextBanner = null
            val remoteNewerThanLocal = remoteRoom.updatedAtMs > lastLocalTimerActionMs ||
                lastLocalTimerActionMs == 0L
            val remoteChanged = remoteRoom.updatedAtMs == 0L ||
                remoteRoom.updatedAtMs != lastSyncedRemoteUpdatedAtMs
            if (remoteNewerThanLocal && remoteChanged) {
                if (remoteRoom.isRunning && remoteRoom.timerEndAtMs > System.currentTimeMillis()) {
                    nextRemaining = ((remoteRoom.timerEndAtMs - System.currentTimeMillis()) / 1000L)
                        .toInt()
                        .coerceAtLeast(1)
                    nextRunning = true
                } else if (!remoteRoom.isRunning) {
                    nextRemaining = remoteRoom.timerDurationSec.coerceIn(0, 86400)
                    nextRunning = false
                }
                if (remoteRoom.updatedAtMs > 0L) {
                    lastSyncedRemoteUpdatedAtMs = remoteRoom.updatedAtMs
                }
            }
        } else if (isQuotaExceededError(repository.lastSyncError)) {
            pollConsecutiveQuotaErrors++
            nextOffline = true
            nextBanner = formatSyncError(repository.lastSyncError)
        }
        if (_roomRemainingSeconds.value != nextRemaining) {
            _roomRemainingSeconds.value = nextRemaining
        }

        val nextPendingCount = pendingSharedStrokes.size
        val peerReconnecting = webRtcClient.mediaState.value.peerConnectionStates.values.any {
            it.startsWith("Reconnecting", ignoreCase = true)
        }
        val nextConnectionState = when {
            nextOffline || (room.isOfflineFallback && remoteRoom == null) -> RoomConnectionState.OFFLINE
            peerReconnecting -> RoomConnectionState.RECONNECTING
            webRtcClient.hasOpenDataChannel() || (remoteRoom != null && roster.size > 1) -> RoomConnectionState.CONNECTED
            remoteRoom != null -> RoomConnectionState.CONNECTING
            else -> current.connectionState
        }

        _uiState.update { latest ->
            if (latest.activeRoom?.id != roomId) return@update latest
            val blocked = latest.blockedUids
            val mergedMessages = PodLogic.filterVisibleMessages(mergeMessages(latest.messages, messages), blocked)
            val decodedCheckIns = mergedMessages.mapNotNull { PodLogic.decodeCheckIn(it) }
            val mergedCheckIns = if (decodedCheckIns.isNotEmpty()) {
                PodLogic.filterVisibleCheckIns(PodStore.mergeCheckIns(getApplication(), roomId, decodedCheckIns), blocked)
            } else {
                PodLogic.filterVisibleCheckIns(latest.podCheckIns, blocked)
            }
            val nextRoom = remoteRoom ?: latest.activeRoom ?: return@update latest
            val nextRoster = mergeLocalParticipant(participants, localPeerId, latest, nextRoom)
            val nextErr = if (nextOffline) formatSyncError(repository.lastSyncError) else null
            val activePeerIds = nextRoster.map { it.peerId }.toSet()
            val nowMs = System.currentTimeMillis()
            val prunedActivities = latest.peerActivities.filterKeys { it in activePeerIds }
            val prunedDetails = latest.peerActivityDetails.filterKeys { it in activePeerIds }
            val prunedEditors = latest.activeEditors.filter { (id, ts) -> id in activePeerIds && (nowMs - ts) < 6_000L }
            if (latest.activeRoom == nextRoom &&
                latest.participants == nextRoster &&
                latest.messages == mergedMessages &&
                latest.podCheckIns == mergedCheckIns &&
                latest.roomTimerRunning == nextRunning &&
                latest.isOfflineMode == nextOffline &&
                latest.connectionState == nextConnectionState &&
                latest.pendingStrokeCount == nextPendingCount &&
                latest.syncErrorReason == nextErr &&
                latest.statusBanner == nextBanner &&
                latest.peerActivities == prunedActivities &&
                latest.peerActivityDetails == prunedDetails &&
                latest.activeEditors == prunedEditors
            ) {
                latest
            } else {
                latest.copy(
                    activeRoom = nextRoom,
                    participants = nextRoster,
                    messages = mergedMessages,
                    podCheckIns = mergedCheckIns,
                    roomRemainingSeconds = nextRemaining,
                    roomTimerRunning = nextRunning,
                    isOfflineMode = nextOffline,
                    connectionState = nextConnectionState,
                    pendingStrokeCount = nextPendingCount,
                    syncErrorReason = nextErr,
                    statusBanner = nextBanner,
                    peerActivities = prunedActivities,
                    peerActivityDetails = prunedDetails,
                    activeEditors = prunedEditors
                )
            }
        }

        if (remoteRoom != null || room.isOfflineFallback) markRoomConnected()
    }

    private fun isQuotaExceededError(raw: String?): Boolean {
        if (repository.lastHttpCode == 429) return true
        if (raw.isNullOrBlank()) return false
        return raw.contains("429") ||
            raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
            raw.contains("budget saved", ignoreCase = true)
    }

    private fun formatSyncError(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return if (isQuotaExceededError(raw)) {
            FirestoreQuotaGuard.SAVED_MESSAGE
        } else {
            raw
        }
    }

    private fun scheduleSharedStrokeFlush(roomId: String, epoch: Int) {
        wbFlushJob?.cancel()
        wbFlushJob = viewModelScope.launch {
            delay(WHITEBOARD_DEBOUNCE_MS)
            flushPendingSharedStrokes(roomId, epoch)
        }
    }

    private suspend fun flushPendingSharedStrokes(roomId: String, epoch: Int) {
        val batch = pendingSharedStrokes.toList()
        if (batch.isEmpty()) return
        val ok = repository.upsertWhiteboardStrokesBatch(roomId, batch, epoch)
        if (ok) {
            pendingSharedStrokes.removeAll(batch.toSet())
            syncPendingStrokeCount()
        }
    }

    fun setShareLiveActivity(enabled: Boolean, currentTitle: String = "") {
        _uiState.update { it.copy(shareLiveActivity = enabled) }
        val now = System.currentTimeMillis()
        if (!enabled) {
            lastBroadcastActivityTitle = ""
            lastBroadcastActivityMs = 0L
            lastBroadcastStartedAtMs = 0L
            if (_uiState.value.activeRoom != null) {
                webRtcClient.sendDataChannelMessage("activity|")
            }
            return
        }
        if (currentTitle.isNotBlank()) {
            lastBroadcastStartedAtMs = now
            lastBroadcastActivityTitle = currentTitle.trim().take(48)
            lastBroadcastActivityMs = now
            if (_uiState.value.activeRoom != null) {
                webRtcClient.sendDataChannelMessage("activity|$lastBroadcastActivityTitle|$lastBroadcastStartedAtMs")
            }
        }
    }

    fun broadcastLiveStudyActivity(title: String) {
        if (!_uiState.value.shareLiveActivity || _uiState.value.activeRoom == null) return
        val clean = title.trim().take(48)
        if (clean.isBlank()) return
        val now = System.currentTimeMillis()
        val changed = clean != lastBroadcastActivityTitle
        if (!changed && (now - lastBroadcastActivityMs) < ACTIVITY_HEARTBEAT_MS) return
        if (changed || lastBroadcastStartedAtMs == 0L) {
            lastBroadcastStartedAtMs = now
        }
        lastBroadcastActivityTitle = clean
        lastBroadcastActivityMs = now
        webRtcClient.sendDataChannelMessage("activity|$clean|$lastBroadcastStartedAtMs")
    }

    fun sendSilentCheer(targetPeerId: String, emoji: String) {
        if (targetPeerId.isBlank() || emoji !in setOf("🔥", "⚡", "🎯")) return
        if (_uiState.value.activeRoom == null) return
        val now = System.currentTimeMillis()
        val lastSent = lastCheerSentMsByPeer[targetPeerId] ?: 0L
        if (now - lastSent < CHEER_COOLDOWN_MS) return
        lastCheerSentMsByPeer[targetPeerId] = now
        webRtcClient.sendDataChannelMessage("cheer|$targetPeerId|$emoji")
        triggerCheerPulse(targetPeerId, emoji)
    }

    private fun triggerCheerPulse(targetPeerId: String, emoji: String) {
        val pulse = SilentCheerPulse(emoji = emoji, createdAtMs = System.currentTimeMillis())
        _uiState.update { it.copy(activeCheers = it.activeCheers + (targetPeerId to pulse)) }
        viewModelScope.launch {
            delay(1800L)
            val now = System.currentTimeMillis()
            _uiState.update { state ->
                val cur = state.activeCheers[targetPeerId]
                if (cur != null && now - cur.createdAtMs >= 1750L) {
                    state.copy(activeCheers = state.activeCheers - targetPeerId)
                } else state
            }
        }
    }

    private fun mergeMessages(local: List<RoomMessage>, remote: List<RoomMessage>): List<RoomMessage> {
        if (remote.isEmpty()) return local
        val byId = linkedMapOf<String, RoomMessage>()
        for (m in remote) byId[m.id] = m
        for (m in local) {
            if (m.id.startsWith("local_") && remote.none { it.text == m.text && kotlin.math.abs(it.timestampMs - m.timestampMs) < 10_000L }) {
                byId[m.id] = m
            }
        }
        return byId.values.sortedBy { it.timestampMs }
    }

    private fun localParticipant(state: RoomsUiState, room: StudyRoom): RoomParticipant = RoomParticipant(
        peerId = repository.getSelfPeerId(),
        displayName = state.studentName,
        initials = state.studentInitials,
        subject = room.subject,
        status = if (state.roomTimerRunning) "FOCUSING" else "LOCKED_IN",
        isSelf = true,
        micEnabled = mediaState.value.isMicEnabled,
        camEnabled = mediaState.value.isCameraEnabled,
        timerShared = mediaState.value.isTimerShared,
        studyIntent = state.studyIntent
    )

    private fun mergeLocalParticipant(
        participants: List<RoomParticipant>,
        localPeerId: String,
        state: RoomsUiState,
        room: StudyRoom
    ): List<RoomParticipant> {
        val local = participants.firstOrNull { it.peerId == localPeerId }
            ?.copy(isSelf = true, studyIntent = state.studyIntent)
            ?: localParticipant(state, room)
        return RoomSessionLogic.roster(participants, local)
    }

    fun toggleRoomTimer() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        val nextRunning = !state.roomTimerRunning
        if (nextRunning) roomSessionStartMs = System.currentTimeMillis()
        val curSecs = _roomRemainingSeconds.value
        val secs = if (curSecs <= 0) 25 * 60 else curSecs
        val endAt = if (nextRunning) System.currentTimeMillis() + secs * 1000L else 0L
        lastLocalTimerActionMs = System.currentTimeMillis()
        _roomRemainingSeconds.value = secs
        _uiState.update {
            it.copy(
                roomTimerRunning = nextRunning,
                roomRemainingSeconds = secs
            )
        }
        webRtcClient.sendDataChannelMessage("timer|${if (nextRunning) 1 else 0}|$secs|${state.selectedTimerPreset}")
        viewModelScope.launch {
            repository.updateRoomTimer(room.id, room.timerDurationSec.coerceAtLeast(secs), secs, nextRunning, endAt)
        }
    }

    fun saveRoomSession(minutes: Int, subject: String, intent: String) {
        val roomId = _uiState.value.activeRoom?.id ?: return
        val sessionKey = RoomSessionLogic.sessionSummaryKey(roomId, roomSessionStartMs)
        if (!savedRoomSessions.add(sessionKey)) return
        val durationMinutes = if (minutes > 0) minutes else
            ((System.currentTimeMillis() - roomSessionStartMs).coerceAtLeast(0L) / 60_000L).toInt()
        if (durationMinutes <= 0) { savedRoomSessions.remove(sessionKey); return }
        val cleanSubj = subject.ifBlank { _uiState.value.activeRoom?.subject ?: "General" }
        val appCtx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val (_, streak) = StudyHistoryStore.recordSession(
                appCtx, minutes = durationMinutes, subject = cleanSubj, mode = intent
            )
            EconomyAndPetStore.awardFocusCoins(appCtx, durationMinutes, streak)
            leaderboardRepo.recordFocusSession(durationMinutes, 0, cleanSubj, streak)
            runCatching { leaderboardRepo.syncAndFetch(LeaderboardPeriod.DAILY) }
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                _uiState.update { it.copy(studyIntent = intent, statusBanner = "Session saved • $durationMinutes min") }
                refreshIdentity()
                refreshDirectory()
            }
        }
        roomSessionStartMs = System.currentTimeMillis()
    }

    fun setStudyIntent(intent: String) {
        if (!RoomSessionLogic.isValidStudyIntent(intent)) return
        _uiState.update { it.copy(studyIntent = intent) }
        val room = _uiState.value.activeRoom ?: return
        val state = _uiState.value
        viewModelScope.launch {
            repository.updateLocalMediaState(room.id, state.studentName, state.studentInitials, room.subject,
                if (state.roomTimerRunning) "FOCUSING" else "LOCKED_IN", mediaState.value.isMicEnabled,
                mediaState.value.isCameraEnabled, mediaState.value.isTimerShared, intent)
        }
        syncMediaPresence()
    }

    fun setTimerPreset(preset: String) {
        val minutes = RoomSessionLogic.applyTimerPreset(_roomRemainingSeconds.value / 60, preset) ?: return
        _uiState.update { it.copy(selectedTimerPreset = preset) }
        resetRoomTimer(minutes)
    }

    fun setDeskDimEnabled(enabled: Boolean) { _uiState.update { it.copy(deskDimEnabled = enabled) } }
    fun setNoiseEnabled(enabled: Boolean) {
        _uiState.update { it.copy(noiseEnabled = enabled) }
        if (enabled) { noisePlayer.start(); noisePlayer.setVolume(_uiState.value.noiseVolume) } else noisePlayer.stop()
    }
    fun setNoiseVolume(volume: Float) {
        _uiState.update { it.copy(noiseVolume = volume.coerceIn(0f, 1f)) }
        noisePlayer.setVolume(_uiState.value.noiseVolume)
    }
    fun setNoiseColor(color: ProceduralNoisePlayer.Color) {
        _uiState.update { it.copy(noiseColor = color) }
        noisePlayer.setColor(color)
    }
    fun setBatterySaver(enabled: Boolean) {
        _uiState.update { it.copy(batterySaver = enabled) }
        webRtcClient.setBatterySaver(enabled)
    }

    fun resetRoomTimer(minutes: Int = 25) {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        val secs = minutes.coerceIn(5, 180) * 60
        lastLocalTimerActionMs = System.currentTimeMillis()
        _roomRemainingSeconds.value = secs
        _uiState.update {
            it.copy(
                roomTimerRunning = false,
                roomRemainingSeconds = secs
            )
        }
        webRtcClient.sendDataChannelMessage("timer|0|$secs|${state.selectedTimerPreset}")
        viewModelScope.launch {
            repository.updateRoomTimer(room.id, secs, secs, false, 0L)
        }
    }

    fun updateChatInput(text: String) {
        _uiState.update { it.copy(chatInput = text.take(200)) }
    }

    fun sendChatMessage() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        val text = state.chatInput.trim()
        if (text.isEmpty()) return

        val optimistic = RoomMessage(
            id = "local_${System.currentTimeMillis()}",
            senderName = state.studentName,
            text = text,
            timestampMs = System.currentTimeMillis(),
            isSelf = true
        )
        _uiState.update {
            it.copy(
                chatInput = "",
                messages = it.messages + optimistic
            )
        }
        viewModelScope.launch {
            val saved = repository.sendMessage(room.id, state.studentName, text)
            _uiState.update { latest ->
                val replaced = latest.messages.map { if (it.id == optimistic.id) saved else it }
                latest.copy(messages = replaced)
            }
        }
    }

    fun toggleMic(): Boolean {
        if (_uiState.value.lowBandwidthMode) {
            _uiState.update { it.copy(podStatusMessage = "Low-bandwidth text mode is on — turn it off to enable mic.") }
            return false
        }
        val next = !mediaState.value.isMicEnabled
        val changed = webRtcClient.setMicEnabled(next)
        if (changed) syncMediaPresence()
        return changed
    }

    fun toggleCamera(): Boolean {
        if (_uiState.value.lowBandwidthMode) {
            _uiState.update { it.copy(podStatusMessage = "Low-bandwidth text mode is on — turn it off to enable camera.") }
            return false
        }
        val next = !mediaState.value.isCameraEnabled
        val changed = webRtcClient.setCameraEnabled(next)
        if (changed) syncMediaPresence()
        return changed
    }

    // --- R4: Study Pods 2.0 ---

    fun refreshPodsState() {
        val ctx = getApplication<Application>()
        val pods = PodStore.getSavedPods(ctx)
        val blocked = PodStore.getBlockedUids(ctx)
        val lowBw = PodStore.isLowBandwidthMode(ctx)
        val activePodId = _uiState.value.activeRoom?.id
        val checkIns = if (activePodId != null) {
            PodLogic.filterVisibleCheckIns(PodStore.getCheckIns(ctx, activePodId), blocked)
        } else emptyList()
        _uiState.update {
            it.copy(
                savedPods = pods,
                blockedUids = blocked,
                lowBandwidthMode = lowBw,
                batterySaver = lowBw || it.batterySaver,
                podCheckIns = checkIns
            )
        }
    }

    fun createPod(
        name: String,
        examGoal: String,
        weeklyTargetMinutes: Int,
        scheduleText: String,
        isPrivate: Boolean = true,
        lowBandwidth: Boolean = _uiState.value.lowBandwidthMode
    ) {
        val state = _uiState.value
        if (state.isEnteringRoom) return
        if (lowBandwidth) setLowBandwidthMode(true)
        lastJoinRetry = { createPod(name, examGoal, weeklyTargetMinutes, scheduleText, isPrivate, lowBandwidth) }
        beginJoinFinding("Creating Study Pod…")
        joinJob = viewModelScope.launch {
            try {
                val room = repository.createPod(
                    name = name,
                    examGoal = examGoal,
                    weeklyTargetMinutes = weeklyTargetMinutes,
                    scheduleText = scheduleText,
                    hostName = state.studentName,
                    hostInitials = state.studentInitials,
                    isPrivate = isPrivate,
                    lowBandwidthMode = lowBandwidth
                )
                val pod = StudyPod(
                    podId = room.code,
                    name = room.name,
                    examGoal = examGoal.trim().ifBlank { "JEE Main" },
                    weeklyTargetMinutes = weeklyTargetMinutes.coerceIn(60, 10080),
                    scheduleText = scheduleText.trim().ifBlank { "Daily 7:00 PM • 50/10" },
                    isPrivate = isPrivate,
                    lowBandwidthMode = lowBandwidth,
                    memberCount = room.activeCount.coerceAtLeast(1),
                    hostUid = room.hostUid,
                    createdAtMs = System.currentTimeMillis()
                )
                PodStore.savePod(getApplication(), pod)
                refreshPodsState()
                enterRoom(room)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failJoin(error.message?.takeIf { it.isNotBlank() } ?: "Couldn't create pod. Check connection and retry.")
            }
        }
    }

    fun openPod(pod: StudyPod) {
        if (pod.lowBandwidthMode) setLowBandwidthMode(true)
        joinByCode(pod.podId)
    }

    fun postPodCheckIn(podId: String, minutesStudied: Int, note: String) {
        val ctx = getApplication<Application>()
        val state = _uiState.value
        val today = app.omkar.lockedin.nativeui.data.StudyHistoryStore.todayKey()
        val encoded = PodLogic.encodeCheckIn(minutesStudied, today, note)
        val localCheckIn = PodCheckIn(
            id = "local_ci_${System.currentTimeMillis()}",
            senderUid = repository.getSelfPeerId(),
            senderName = state.studentName,
            minutesStudied = minutesStudied.coerceIn(1, 1440),
            note = note.trim().take(300),
            dayKey = today,
            timestampMs = System.currentTimeMillis()
        )
        val merged = PodLogic.filterVisibleCheckIns(
            PodStore.mergeCheckIns(ctx, podId, listOf(localCheckIn)),
            state.blockedUids
        )
        _uiState.update { it.copy(podCheckIns = merged, podStatusMessage = "Check-in logged (+${localCheckIn.minutesStudied}m)") }
        app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playSuccess(ctx)
        viewModelScope.launch {
            repository.sendMessage(podId, state.studentName, encoded)
        }
    }

    fun setLowBandwidthMode(enabled: Boolean) {
        val ctx = getApplication<Application>()
        PodStore.setLowBandwidthMode(ctx, enabled)
        if (enabled) {
            webRtcClient.setMicEnabled(false)
            webRtcClient.setCameraEnabled(false)
        }
        _uiState.update {
            it.copy(
                lowBandwidthMode = enabled,
                batterySaver = enabled,
                podStatusMessage = if (enabled) "Low-bandwidth text mode on (mic & cam off)" else "Standard media mode restored"
            )
        }
    }

    fun blockPeer(uidOrName: String) {
        val ctx = getApplication<Application>()
        PodStore.blockUid(ctx, uidOrName)
        val blocked = PodStore.getBlockedUids(ctx)
        _uiState.update { latest ->
            latest.copy(
                blockedUids = blocked,
                messages = PodLogic.filterVisibleMessages(latest.messages, blocked),
                podCheckIns = PodLogic.filterVisibleCheckIns(latest.podCheckIns, blocked),
                podStatusMessage = "User blocked locally"
            )
        }
    }

    fun reportPeerOrPod(roomId: String, targetId: String, reason: String) {
        val ctx = getApplication<Application>()
        val state = _uiState.value
        PodStore.recordReportedId(ctx, targetId)
        viewModelScope.launch {
            val sent = repository.reportPeerOrPod(roomId, targetId, reason, state.studentName)
            _uiState.update {
                it.copy(
                    podStatusMessage = if (sent) "Report submitted. Thanks for keeping pods safe." else "Report saved locally (offline)."
                )
            }
        }
    }

    fun clearPodStatusMessage() {
        _uiState.update { it.copy(podStatusMessage = null) }
    }

    fun toggleSpeaker() {
        webRtcClient.toggleSpeaker()
        syncMediaPresence()
    }

    fun toggleTimerShare() {
        webRtcClient.toggleTimerShare()
        syncMediaPresence()
    }

    private fun syncMediaPresence() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        val media = mediaState.value
        viewModelScope.launch {
            repository.updateLocalMediaState(room.id, state.studentName, state.studentInitials, room.subject,
                if (state.roomTimerRunning) "FOCUSING" else "LOCKED_IN", media.isMicEnabled, media.isCameraEnabled, media.isTimerShared, state.studyIntent)
        }
    }

    fun refreshMediaPermissions() {
        webRtcClient.refreshPermissions()
    }

    fun leaveActiveRoom() {
        val room = _uiState.value.activeRoom ?: return
        val wbEpoch = notebookVm?.whiteboardState?.value?.clearEpoch ?: 0
        if (activeRoomSessionId == room.id) saveRoomSession(0, room.subject, _uiState.value.studyIntent)
        timerTickerJob?.cancel()
        roomSyncJob?.cancel()
        heartbeatJob?.cancel()
        wbPollJob?.cancel()
        wbFlushJob?.cancel()
        joinJob?.cancel()
        joinJob = null
        useStreaming = false
        clearListenCache()
        webRtcClient.release()
        noisePlayer.stop()
        _uiState.update {
            it.copy(
                isEnteringRoom = false,
                joinPhase = JoinPhase.IDLE,
                joinFailureReason = null,
                activeRoom = null,
                participants = emptyList(),
                messages = emptyList(),
                roomTimerRunning = false,
                statusBanner = null,
                peerActivities = emptyMap(),
                peerActivityDetails = emptyMap(),
                activeCheers = emptyMap()
            )
        }
        viewModelScope.launch {
            if (!room.isOfflineFallback && pendingSharedStrokes.isNotEmpty()) {
                flushPendingSharedStrokes(room.id, wbEpoch)
            } else {
                pendingSharedStrokes.clear()
                syncPendingStrokeCount()
            }
            repository.leaveRoom(room.id)
            activeRoomSessionId = null
            updateDirectoryPolling()
        }
    }

    override fun onCleared() {
        val roomId = _uiState.value.activeRoom?.id
        super.onCleared()
        timerTickerJob?.cancel()
        roomSyncJob?.cancel()
        heartbeatJob?.cancel()
        wbPollJob?.cancel()
        joinJob?.cancel()
        directoryPollJob?.cancel()
        wbFlushJob?.cancel()
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        webRtcClient.release()
        noisePlayer.stop()
        if (roomId != null) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                repository.leaveRoom(roomId)
            }
        }
    }
}
