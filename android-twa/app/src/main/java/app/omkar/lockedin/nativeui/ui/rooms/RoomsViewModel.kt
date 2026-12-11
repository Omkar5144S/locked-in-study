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
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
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
    val activeCheers: Map<String, SilentCheerPulse> = emptyMap(),
    val laserPulses: List<LaserPointerPulse> = emptyList(),
    val folders: List<String> = NotesStorage.DEFAULT_FOLDERS,
    val selectedFolder: String = "Physics",
    val decks: List<NoteDeck> = emptyList(),
    val activeDeck: NoteDeck? = null,
    val notesShelfLevel: NotesShelfLevel = NotesShelfLevel.FOLDERS,
    val folderSummaries: List<SubjectFolderSummary> = emptyList(),
    val notebookPreferences: NotebookUserPreferences = NotebookUserPreferences(),
    val pinnedFormulaText: String? = null,
    val isNotebookOpen: Boolean = false,
    val isNotebookSettingsOpen: Boolean = false,
    val inkStatusMessage: String? = null,
    val inkCrossFade: InkCrossFadeTransition? = null,
    val ocrExtractedText: String? = null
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
        private const val WB_PREFS = "lockedin_personal_whiteboard_v1"
        private const val KEY_PERSONAL_STROKES = "personal_strokes_json"
        private const val DIRECTORY_CACHE_TTL_MS = 45_000L
        private const val WHITEBOARD_DEBOUNCE_MS = 1800L
        private const val ACTIVITY_HEARTBEAT_MS = 45_000L
        private const val CHEER_COOLDOWN_MS = 3_000L
    }

    private val personalUndoSnapshots = ArrayDeque<List<SharedStroke>>()
    private val personalRedoSnapshots = ArrayDeque<List<SharedStroke>>()
    private var lastBroadcastActivityTitle: String = ""
    private var lastBroadcastActivityMs: Long = 0L
    private var lastBroadcastStartedAtMs: Long = 0L
    private val lastCheerSentMsByPeer = mutableMapOf<String, Long>()

    private val prefs = application.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
    private val wbPrefs = application.getSharedPreferences(WB_PREFS, Context.MODE_PRIVATE)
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

    private val _whiteboardState = MutableStateFlow(
        DualWhiteboardState(
            personalStrokes = WhiteboardModel.deserializePersonalStrokes(
                wbPrefs.getString(KEY_PERSONAL_STROKES, null)
            )
        )
    )
    val whiteboardState: StateFlow<DualWhiteboardState> = _whiteboardState.asStateFlow()

    private val pendingSharedStrokes = CopyOnWriteArrayList<SharedStroke>()
    private var wbFlushJob: Job? = null
    private var eraseGestureSnapshot: List<SharedStroke>? = null
    private var eraseGestureChanged: Boolean = false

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
    private var deckWriteJob: Job? = null
    private var personalWriteJob: Job? = null

    init {
        loadNotebooksState()
        webRtcClient.onDataChannelMessage = { remoteUid, message ->
            handleP2pDataChannelMessage(remoteUid, message)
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
    }

    private fun handleNetworkChange(newHandle: Long) {
        if (newHandle == lastNetworkHandle) return
        val previous = lastNetworkHandle
        lastNetworkHandle = newHandle
        if (previous == -1L) return // first registration callback for the already-active network
        val room = _uiState.value.activeRoom ?: return
        // R2 Step 4: WiFi <-> 4G switch — restart ICE immediately and reopen the stream.
        webRtcClient.restartIceForAllPeers()
        roomSyncJob?.cancel()
        startRoomLoops(room.id)
    }

    private fun handleP2pDataChannelMessage(remoteUid: String, message: String) {
        when {
            message.startsWith("wb1|") -> {
                val event = runCatching { WhiteboardModel.decode(message) }.getOrNull() ?: return
                _whiteboardState.update { wb ->
                    val nextShared = WhiteboardModel.apply(wb.sharedStrokes, event).takeLast(300)
                    wb.copy(sharedStrokes = nextShared)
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
        _uiState.update { state ->
            val now = System.currentTimeMillis()
            val fresh = state.laserPulses.filter { now - it.createdAtMs < 1500L } + pulse
            state.copy(laserPulses = fresh.takeLast(8))
        }
        viewModelScope.launch {
            delay(1550L)
            val now = System.currentTimeMillis()
            _uiState.update { state ->
                state.copy(laserPulses = state.laserPulses.filter { now - it.createdAtMs < 1500L })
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
            val (list, offline) = repository.fetchPublicRooms()
            if (!offline) {
                lastDirectoryFetchMs = System.currentTimeMillis()
            }
            val rawError = repository.lastSyncError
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
        _whiteboardState.update { it.copy(sharedStrokes = emptyList(), clearEpoch = 0) }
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
                val wb = _whiteboardState.value
                if (wb.isCollapsed && wb.mode == WhiteboardMode.PERSONAL) continue
                val (remoteStrokes, remoteEpoch) = repository.fetchWhiteboardState(roomId)
                _whiteboardState.update { current ->
                    WhiteboardModel.mergeRemoteShared(
                        state = current,
                        remoteStrokes = remoteStrokes,
                        remoteClearEpoch = remoteEpoch,
                        pendingLocalStrokes = pendingSharedStrokes.toList()
                    )
                }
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
            val wbSnapshot = _whiteboardState.value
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
            _whiteboardState.update { wb ->
                WhiteboardModel.mergeRemoteShared(
                    state = wb,
                    remoteStrokes = remoteStrokes,
                    remoteClearEpoch = remoteEpoch,
                    pendingLocalStrokes = pendingSharedStrokes.toList()
                )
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

        _uiState.update { latest ->
            if (latest.activeRoom?.id != roomId) return@update latest
            val mergedMessages = mergeMessages(latest.messages, messages)
            val nextRoom = remoteRoom ?: latest.activeRoom
            val nextRoster = mergeLocalParticipant(participants, localPeerId, latest, nextRoom!!)
            val nextErr = if (nextOffline) formatSyncError(repository.lastSyncError) else null
            val activePeerIds = nextRoster.map { it.peerId }.toSet()
            val prunedActivities = latest.peerActivities.filterKeys { it in activePeerIds }
            val prunedDetails = latest.peerActivityDetails.filterKeys { it in activePeerIds }
            if (latest.activeRoom == nextRoom &&
                latest.participants == nextRoster &&
                latest.messages == mergedMessages &&
                latest.roomTimerRunning == nextRunning &&
                latest.isOfflineMode == nextOffline &&
                latest.syncErrorReason == nextErr &&
                latest.statusBanner == nextBanner &&
                latest.peerActivities == prunedActivities &&
                latest.peerActivityDetails == prunedDetails
            ) {
                latest
            } else {
                latest.copy(
                    activeRoom = nextRoom,
                    participants = nextRoster,
                    messages = mergedMessages,
                    roomRemainingSeconds = nextRemaining,
                    roomTimerRunning = nextRunning,
                    isOfflineMode = nextOffline,
                    syncErrorReason = nextErr,
                    statusBanner = nextBanner,
                    peerActivities = prunedActivities,
                    peerActivityDetails = prunedDetails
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

    // ---- Dual-Mode Whiteboard Controls ----
    fun setWhiteboardMode(mode: WhiteboardMode) {
        _whiteboardState.update { it.copy(mode = mode) }
    }

    fun setWhiteboardTool(tool: WhiteboardTool) {
        _whiteboardState.update { it.copy(tool = tool) }
    }

    fun setWhiteboardColor(colorArgb: Long) {
        _whiteboardState.update { state ->
            val nextTool = if (state.tool == WhiteboardTool.ERASER) WhiteboardTool.PEN else state.tool
            state.copy(selectedColorArgb = colorArgb, tool = nextTool)
        }
    }

    fun setPenStyle(penStyle: PenStyle) {
        _whiteboardState.update { it.copy(penStyle = penStyle, tool = WhiteboardTool.PEN) }
    }

    fun setEraserMode(eraserMode: EraserMode) {
        _whiteboardState.update { it.copy(eraserMode = eraserMode, tool = WhiteboardTool.ERASER) }
    }

    fun setStrokeThickness(thickness: Float) {
        val clamped = thickness.coerceIn(1f, 24f)
        _whiteboardState.update { it.copy(strokeThickness = clamped) }
    }

    fun addCustomColorSwatch(colorArgb: Long) {
        val ctx = getApplication<Application>()
        val currentPrefs = _uiState.value.notebookPreferences
        val updatedSwatches = (listOf(colorArgb) + currentPrefs.customColorSwatches).distinct().take(12)
        val nextPrefs = currentPrefs.copy(customColorSwatches = updatedSwatches)
        NotesStorage.saveNotebookPreferences(ctx, nextPrefs)
        _uiState.update { it.copy(notebookPreferences = nextPrefs) }
        _whiteboardState.update { state ->
            val nextTool = if (state.tool == WhiteboardTool.ERASER) WhiteboardTool.PEN else state.tool
            state.copy(
                selectedColorArgb = colorArgb,
                customColorSwatches = updatedSwatches,
                tool = nextTool
            )
        }
    }

    fun setPaperBackgroundColor(colorArgb: Long) {
        _whiteboardState.update { it.copy(paperBackgroundArgb = colorArgb) }
        val deck = _uiState.value.activeDeck
        if (deck != null) {
            val updatedDeck = deck.copy(paperBackgroundArgb = colorArgb, updatedAtMs = System.currentTimeMillis())
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _uiState.update { it.copy(activeDeck = updatedDeck) }
        }
    }

    fun cycleWhiteboardGrid() {
        val entries = WhiteboardGridMode.entries
        val cur = _whiteboardState.value.gridMode
        val next = entries[(entries.indexOf(cur) + 1) % entries.size]
        setWhiteboardGridMode(next)
    }

    fun setWhiteboardGridMode(gridMode: WhiteboardGridMode) {
        _whiteboardState.update { it.copy(gridMode = gridMode) }
        val deck = _uiState.value.activeDeck
        if (deck != null) {
            val updatedDeck = deck.copy(defaultGridMode = gridMode, updatedAtMs = System.currentTimeMillis())
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _uiState.update { it.copy(activeDeck = updatedDeck) }
        }
    }

    fun toggleZoomWindow() {
        _whiteboardState.update { it.copy(zoomWindowEnabled = !it.zoomWindowEnabled, zoomWindowMinimized = false) }
    }

    fun toggleZoomWindowMinimized() {
        _whiteboardState.update { it.copy(zoomWindowMinimized = !it.zoomWindowMinimized) }
    }

    fun setZoomDockScale(scale: Float) {
        _whiteboardState.update { it.copy(zoomDockScale = scale.coerceIn(1.5f, 4.0f)) }
    }

    fun toggleZoomAutoAdvance() {
        _whiteboardState.update { it.copy(zoomAutoAdvance = !it.zoomAutoAdvance) }
    }

    fun updateZoomViewfinder(vf: WhiteboardModel.ZoomViewfinder) {
        val isInfinite = _uiState.value.activeDeck?.isInfiniteCanvas == true
        _whiteboardState.update {
            it.copy(zoomViewfinder = WhiteboardModel.clampZoomViewfinder(vf, unrestricted = isInfinite))
        }
    }

    fun toggleRecallView() {
        _whiteboardState.update { it.copy(recallViewEnabled = !it.recallViewEnabled) }
    }

    fun togglePalmGuard() {
        _whiteboardState.update { it.copy(palmGuardEnabled = !it.palmGuardEnabled) }
    }

    fun cycleWhiteboardThickness() {
        _whiteboardState.update { state ->
            val next = when {
                state.strokeThickness < 3.5f -> 6f
                state.strokeThickness < 7.5f -> 10f
                else -> 3f
            }
            state.copy(strokeThickness = next)
        }
    }

    fun setWhiteboardZoomPan(zoomScale: Float, panOffsetX: Float, panOffsetY: Float) {
        val isInfinite = _uiState.value.activeDeck?.isInfiniteCanvas == true
        val minZ = if (isInfinite) 0.25f else 0.5f
        val maxZ = if (isInfinite) 5.0f else 4.0f
        _whiteboardState.update { state ->
            state.copy(
                zoomScale = zoomScale.coerceIn(minZ, maxZ),
                panOffsetX = panOffsetX,
                panOffsetY = panOffsetY
            )
        }
    }

    fun resetWhiteboardZoomPan() {
        _whiteboardState.update { it.copy(zoomScale = 1f, panOffsetX = 0f, panOffsetY = 0f) }
    }

    fun toggleWhiteboardFullscreen() {
        _whiteboardState.update { it.copy(isFullscreen = !it.isFullscreen, isCollapsed = false) }
    }

    fun toggleWhiteboardCollapsed() {
        _whiteboardState.update { it.copy(isCollapsed = !it.isCollapsed) }
    }

    fun setWhiteboardHeightDp(heightDp: Int) {
        _whiteboardState.update { it.copy(panelHeightDp = heightDp.coerceIn(150, 480)) }
    }

    fun commitWhiteboardStroke(points: List<NormalizedPoint>) {
        commitWhiteboardStrokeWithWidths(points, emptyList())
    }

    fun commitWhiteboardStrokeWithWidths(
        points: List<NormalizedPoint>,
        pointWidths: List<Float> = emptyList(),
        rawInkPoints: List<InkPoint> = emptyList()
    ) {
        if (points.isEmpty()) return
        val wb = _whiteboardState.value
        if (wb.tool == WhiteboardTool.LASER || wb.tool == WhiteboardTool.LASSO) {
            if (wb.tool == WhiteboardTool.LASER) {
                val pt = points.last()
                emitLaserPointer(pt.x, pt.y)
            }
            return
        }
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val isEraser = wb.tool == WhiteboardTool.ERASER
        val isHighlighter = wb.tool == WhiteboardTool.HIGHLIGHTER
        val smartRefine = _uiState.value.activeDeck?.smartInkRefinement
            ?: _uiState.value.notebookPreferences.smartInkRefinement
        val isInfiniteCanvas = _uiState.value.activeDeck?.isInfiniteCanvas == true
        val thickness = when {
            isEraser -> (wb.strokeThickness * 3.0f).coerceIn(10f, 56f)
            isHighlighter -> (wb.strokeThickness * 2.2f).coerceIn(6f, 48f)
            else -> wb.strokeThickness.coerceIn(1f, 24f)
        }
        val shape = when (wb.tool) {
            WhiteboardTool.LINE -> "line"
            WhiteboardTool.DASHED_LINE -> "dashed_line"
            WhiteboardTool.ARROW -> "arrow"
            WhiteboardTool.RECTANGLE -> "rectangle"
            WhiteboardTool.CIRCLE -> "circle"
            WhiteboardTool.TRIANGLE -> "triangle"
            WhiteboardTool.ELLIPSE -> "ellipse"
            WhiteboardTool.TEXT -> "text"
            WhiteboardTool.PHOTO -> "photo"
            WhiteboardTool.CLOZE -> "cloze"
            else -> "freehand"
        }
        val effectiveWidths = if (shape == "freehand" && !isEraser && !isHighlighter && wb.penStyle != PenStyle.BALLPOINT) {
            pointWidths
        } else emptyList()
        val stroke = WhiteboardModel.newStroke(
            colorArgb = if (isEraser) 0xFF101722L else wb.selectedColorArgb,
            thickness = thickness,
            points = points,
            isEraser = isEraser,
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = shape,
            isDashed = wb.tool == WhiteboardTool.DASHED_LINE,
            alpha = if (isHighlighter) 0.35f else 1f,
            pointWidths = effectiveWidths,
            penStyle = wb.penStyle.id,
            smartInkRefinement = smartRefine,
            rawInkPoints = rawInkPoints.takeIf { it.isNotEmpty() },
            unrestricted = isInfiniteCanvas
        )
        applyCommittedStroke(stroke)
    }

    fun beginEraseGesture() {
        val wb = _whiteboardState.value
        eraseGestureSnapshot = if (wb.mode == WhiteboardMode.PERSONAL) wb.personalStrokes else null
        eraseGestureChanged = false
    }

    fun eraseAtPoint(pt: NormalizedPoint) {
        val wb = _whiteboardState.value
        val baseRadius = (0.014f + wb.strokeThickness * 0.0022f).coerceIn(0.016f, 0.068f)
        // The model divides hitRadius by zoomScale (radius / zoomScale) so the
        // physical eraser footprint stays constant at 0.25x and 5x zoom.
        val current = wb.activeStrokes
        val updated = when (wb.eraserMode) {
            EraserMode.WHOLE_STROKE -> WhiteboardModel.eraseWholeStrokes(
                current, pt, hitRadius = baseRadius, zoomScale = wb.zoomScale
            )
            EraserMode.PARTIAL_PIXEL -> WhiteboardModel.erasePartialStrokes(
                current, pt, hitRadius = baseRadius, zoomScale = wb.zoomScale
            )
        }
        if (updated == current) return
        if (!eraseGestureChanged && wb.mode == WhiteboardMode.PERSONAL) {
            pushPersonalUndoSnapshot(eraseGestureSnapshot ?: current)
            eraseGestureChanged = true
        }
        _whiteboardState.update { state ->
            if (state.mode == WhiteboardMode.SHARED) {
                state.copy(sharedStrokes = updated)
            } else {
                state.copy(personalStrokes = updated, personalRedoStack = emptyList())
            }
        }
    }

    fun endEraseGesture() {
        if (eraseGestureChanged) {
            if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            if (_whiteboardState.value.mode == WhiteboardMode.PERSONAL) {
                persistPersonalWhiteboard()
            }
        }
        eraseGestureSnapshot = null
        eraseGestureChanged = false
    }

    fun commitTextNote(x: Float, y: Float, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val stroke = WhiteboardModel.newStroke(
            colorArgb = wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = listOf(NormalizedPoint(x.coerceIn(0.05f, 0.9f), y.coerceIn(0.08f, 0.92f))),
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = "text",
            text = clean
        )
        applyCommittedStroke(stroke)
    }

    fun commitPhotoAttachment(x: Float, y: Float, uriString: String) {
        if (uriString.isBlank()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val stroke = WhiteboardModel.newStroke(
            colorArgb = wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = listOf(NormalizedPoint(x.coerceIn(0.1f, 0.85f), y.coerceIn(0.1f, 0.85f))),
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = "photo",
            imageUri = uriString
        )
        applyCommittedStroke(stroke)
    }

    fun commitCustomItem(
        shape: String,
        points: List<NormalizedPoint>,
        text: String = "",
        colorArgb: Long? = null,
        isDashed: Boolean = false
    ) {
        if (points.isEmpty()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val stroke = WhiteboardModel.newStroke(
            colorArgb = colorArgb ?: wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = points,
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = shape,
            isDashed = isDashed,
            text = text
        )
        applyCommittedStroke(stroke)
    }

    fun commitMindMap(hubTitle: String, branches: List<String>) {
        val cleanHub = hubTitle.trim()
        val cleanBranches = branches.map { it.trim() }.filter { it.isNotBlank() }.take(8)
        if (cleanHub.isBlank()) return
        val centerX = 0.45f
        val centerY = 0.50f
        val radiusX = 0.28f
        val radiusY = 0.28f
        val count = cleanBranches.size.coerceAtLeast(1)
        cleanBranches.forEachIndexed { idx, branch ->
            val angle = (2.0 * Math.PI * idx / count) - Math.PI / 2.0
            val bx = (centerX + radiusX * kotlin.math.cos(angle).toFloat()).coerceIn(0.08f, 0.85f)
            val by = (centerY + radiusY * kotlin.math.sin(angle).toFloat()).coerceIn(0.12f, 0.88f)
            commitCustomItem(
                shape = "line",
                points = listOf(NormalizedPoint(centerX, centerY), NormalizedPoint(bx, by)),
                colorArgb = 0xFF6366F1L
            )
            commitCustomItem(
                shape = "mindmap_branch",
                points = listOf(NormalizedPoint(bx, by)),
                text = branch,
                colorArgb = 0xFF00F5D4L
            )
        }
        commitCustomItem(
            shape = "mindmap_hub",
            points = listOf(NormalizedPoint(centerX, centerY)),
            text = cleanHub,
            colorArgb = 0xFFFACC15L
        )
    }

    fun emitLaserPointer(x: Float, y: Float) {
        val color = _whiteboardState.value.selectedColorArgb
        addLaserPulse(LaserPointerPulse(x = x.coerceIn(0f, 1f), y = y.coerceIn(0f, 1f), colorArgb = color))
        if (_whiteboardState.value.mode == WhiteboardMode.SHARED) {
            webRtcClient.sendDataChannelMessage("laser|${x.coerceIn(0f, 1f)}|${y.coerceIn(0f, 1f)}|$color")
        }
    }

    private fun pushPersonalUndoSnapshot(strokes: List<SharedStroke>) {
        if (personalUndoSnapshots.size >= 40) personalUndoSnapshots.removeFirst()
        personalUndoSnapshots.addLast(strokes)
        personalRedoSnapshots.clear()
        _whiteboardState.update { it.copy(hasPersonalRedo = false) }
    }

    /**
     * Commits a Hold-to-Snap stroke with two undo steps:
     * 1st Undo reverts the snapped shape back to the raw hand-drawn ink;
     * 2nd Undo removes the stroke completely.
     */
    fun commitSnappedStroke(
        rawPoints: List<NormalizedPoint>,
        rawWidths: List<Float>,
        snappedShape: String,
        snappedPoints: List<NormalizedPoint>
    ) {
        if (rawPoints.isEmpty() || snappedPoints.isEmpty()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication())
        val rawStroke = WhiteboardModel.newStroke(
            colorArgb = wb.selectedColorArgb,
            thickness = wb.strokeThickness,
            points = rawPoints,
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = "freehand",
            pointWidths = rawWidths
        )
        val snappedStroke = rawStroke.copy(
            shape = snappedShape,
            points = snappedPoints,
            pointWidths = emptyList()
        )
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushPersonalUndoSnapshot(wb.personalStrokes)
            val withRaw = wb.personalStrokes + rawStroke
            pushPersonalUndoSnapshot(withRaw)
            val withSnapped = wb.personalStrokes + snappedStroke
            _whiteboardState.update { it.copy(personalStrokes = withSnapped, personalRedoStack = emptyList(), hasPersonalRedo = false) }
            if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
            _uiState.update { it.copy(inkStatusMessage = "Hold-snapped to $snappedShape") }
        } else {
            applyCommittedStroke(snappedStroke)
        }
    }

    private fun applyCommittedStroke(stroke: SharedStroke) {
        val wb = _whiteboardState.value
        val modeAtCommit = wb.mode
        if (modeAtCommit == WhiteboardMode.PERSONAL) {
            pushPersonalUndoSnapshot(wb.personalStrokes)
        }
        _whiteboardState.update { WhiteboardModel.addStroke(it, stroke, modeAtCommit) }
        if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
            syncActiveDeckFromPersonalBoard()
        }
        if (modeAtCommit == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            val encoded = WhiteboardModel.encode(WhiteboardEvent.Stroke(stroke))
            val sentP2p = webRtcClient.sendDataChannelMessage(encoded)
            val room = _uiState.value.activeRoom ?: return
            if (!room.isOfflineFallback && sentP2p == 0) {
                pendingSharedStrokes.add(stroke)
                scheduleSharedStrokeFlush(room.id, wb.clearEpoch)
            }
        }
    }

    fun updateWhiteboardStroke(updated: SharedStroke) {
        val wb = _whiteboardState.value
        val modeAtUpdate = wb.mode
        if (modeAtUpdate == WhiteboardMode.PERSONAL) {
            pushPersonalUndoSnapshot(wb.personalStrokes)
        }
        _whiteboardState.update { state ->
            val next = WhiteboardModel.updateStrokeInState(state, updated, modeAtUpdate)
            if (modeAtUpdate == WhiteboardMode.PERSONAL) {
                next.copy(personalRedoStack = emptyList(), hasPersonalRedo = false)
            } else {
                next
            }
        }
        if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
            syncActiveDeckFromPersonalBoard()
        }
        if (modeAtUpdate == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        }
    }

    /**
     * Commits a lasso group move, scale, or recolor as a single atomic undo/redo transaction.
     */
    fun updateWhiteboardStrokeGroup(updatedGroup: List<SharedStroke>) {
        if (updatedGroup.isEmpty()) return
        val wb = _whiteboardState.value
        val modeAtUpdate = wb.mode
        if (modeAtUpdate == WhiteboardMode.PERSONAL) {
            pushPersonalUndoSnapshot(wb.personalStrokes)
            val nextStrokes = WhiteboardModel.replaceStrokesById(wb.personalStrokes, updatedGroup)
            _whiteboardState.update { it.copy(personalStrokes = nextStrokes, personalRedoStack = emptyList()) }
            if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
        } else {
            val nextStrokes = WhiteboardModel.replaceStrokesById(wb.sharedStrokes, updatedGroup)
            _whiteboardState.update { it.copy(sharedStrokes = nextStrokes) }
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
        }
    }

    fun undoWhiteboardStroke() {
        val wb = _whiteboardState.value
        if (wb.mode == WhiteboardMode.PERSONAL && personalUndoSnapshots.isNotEmpty()) {
            val prevSnapshot = personalUndoSnapshots.removeLast()
            if (personalRedoSnapshots.size >= 40) personalRedoSnapshots.removeFirst()
            personalRedoSnapshots.addLast(wb.personalStrokes)
            _whiteboardState.update { it.copy(personalStrokes = prevSnapshot, hasPersonalRedo = personalRedoSnapshots.isNotEmpty()) }
            if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
            return
        }
        val uid = if (wb.mode == WhiteboardMode.SHARED) {
            PresenceAuth.getUid(getApplication()).ifBlank { null }
        } else null
        val (nextState, removed) = WhiteboardModel.undoLast(wb, uid, wb.mode)
        if (removed == null) return
        _whiteboardState.value = nextState
        if (_uiState.value.isNotebookOpen) {
            syncActiveDeckFromPersonalBoard()
        }
        if (wb.mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            pendingSharedStrokes.removeAll { it.id == removed.id }
            val sentP2p = webRtcClient.sendDataChannelMessage(WhiteboardModel.encode(WhiteboardEvent.Undo(removed.id)))
            val room = _uiState.value.activeRoom ?: return
            if (!room.isOfflineFallback && sentP2p == 0) {
                viewModelScope.launch { repository.deleteWhiteboardStroke(room.id, removed.id) }
            }
        }
    }

    fun redoWhiteboardStroke() {
        val wb = _whiteboardState.value
        if (wb.mode == WhiteboardMode.PERSONAL && personalRedoSnapshots.isNotEmpty()) {
            val nextSnapshot = personalRedoSnapshots.removeLast()
            if (personalUndoSnapshots.size >= 40) personalUndoSnapshots.removeFirst()
            personalUndoSnapshots.addLast(wb.personalStrokes)
            _whiteboardState.update { it.copy(personalStrokes = nextSnapshot, hasPersonalRedo = personalRedoSnapshots.isNotEmpty()) }
            if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
                syncActiveDeckFromPersonalBoard()
            }
            persistPersonalWhiteboard()
            return
        }
        val (nextState, restored) = WhiteboardModel.redoLast(wb, wb.mode)
        if (restored == null) return
        _whiteboardState.value = nextState
        if (_uiState.value.isNotebookOpen) {
            syncActiveDeckFromPersonalBoard()
        }
        if (wb.mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            val sentP2p = webRtcClient.sendDataChannelMessage(WhiteboardModel.encode(WhiteboardEvent.Stroke(restored)))
            val room = _uiState.value.activeRoom ?: return
            if (!room.isOfflineFallback && sentP2p == 0) {
                pendingSharedStrokes.add(restored)
                scheduleSharedStrokeFlush(room.id, wb.clearEpoch)
            }
        }
    }

    fun clearActiveWhiteboard() {
        val wb = _whiteboardState.value
        val mode = wb.mode
        if (mode == WhiteboardMode.PERSONAL) {
            // Clearing is undoable: snapshot the non-empty personal board exactly
            // like erase/stroke gestures, and discard stale snapshot redo history.
            if (wb.personalStrokes.isNotEmpty()) {
                pushPersonalUndoSnapshot(wb.personalStrokes)
            }
            personalRedoSnapshots.clear()
            _whiteboardState.update { it.copy(hasPersonalRedo = false) }
        }
        val nextState = WhiteboardModel.clearActive(wb, mode).let { cleared ->
            if (mode == WhiteboardMode.PERSONAL) {
                cleared.copy(personalRedoStack = emptyList(), hasPersonalRedo = false)
            } else {
                cleared
            }
        }
        _whiteboardState.value = nextState
        if (_uiState.value.isNotebookOpen) {
            syncActiveDeckFromPersonalBoard()
        }
        if (mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            wbFlushJob?.cancel()
            val sentP2p = webRtcClient.sendDataChannelMessage(WhiteboardModel.encode(WhiteboardEvent.Clear))
            val room = _uiState.value.activeRoom ?: return
            if (!room.isOfflineFallback && sentP2p == 0) {
                viewModelScope.launch {
                    flushPendingSharedStrokes(room.id, wb.clearEpoch)
                    repository.clearWhiteboard(room.id, nextState.clearEpoch)
                }
            } else {
                pendingSharedStrokes.clear()
            }
        }
    }

    // ---- Native Notes & Pro Whiteboard Studio (Subject Folders, Multi-Page Decks, ML Kit) ----
    private fun loadNotebooksState() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val folders = NotesStorage.loadFolders(ctx)
            val summaries = NotesStorage.loadFolderSummaries(ctx)
            val prefs = NotesStorage.loadNotebookPreferences(ctx)
            val folder = _uiState.value.selectedFolder.takeIf { it in folders } ?: folders.firstOrNull() ?: "Physics"
            val decks = NotesStorage.loadDecksForFolder(ctx, folder)
            val deck = decks.firstOrNull()?.let { NotesStorage.hydrateDeckPage(it, it.safePageIndex) }
            _uiState.update {
                it.copy(
                    folders = folders,
                    folderSummaries = summaries,
                    notebookPreferences = prefs,
                    selectedFolder = folder,
                    decks = decks,
                    activeDeck = deck
                )
            }
            _whiteboardState.update {
                it.copy(
                    gridMode = deck?.defaultGridMode ?: prefs.defaultGridMode,
                    paperBackgroundArgb = deck?.paperBackgroundArgb ?: prefs.defaultPaperBackgroundArgb,
                    strokeThickness = prefs.defaultStrokeThickness.coerceIn(1f, 24f),
                    palmGuardEnabled = prefs.defaultPalmGuard,
                    customColorSwatches = prefs.customColorSwatches
                )
            }
        }
    }

    fun setNotebookSettingsOpen(open: Boolean) {
        _uiState.update { it.copy(isNotebookSettingsOpen = open) }
    }

    fun openNotebookSettings() = setNotebookSettingsOpen(true)

    fun closeNotebookSettings() = setNotebookSettingsOpen(false)

    fun toggleNotebookSettings() {
        _uiState.update { it.copy(isNotebookSettingsOpen = !it.isNotebookSettingsOpen) }
    }

    fun clearOcrExtractedText() {
        _uiState.update { it.copy(ocrExtractedText = null) }
    }

    fun clearInkStatusMessage() {
        _uiState.update { it.copy(inkStatusMessage = null) }
    }

    fun ensureNotebookLoaded() {
        if (_uiState.value.activeDeck == null || _uiState.value.folderSummaries.isEmpty()) {
            loadNotebooksState()
        }
        val deck = _uiState.value.activeDeck ?: return
        _whiteboardState.update {
            it.copy(
                mode = WhiteboardMode.PERSONAL,
                personalStrokes = deck.activePage.strokes,
                personalRedoStack = deck.activePage.redoStack
            )
        }
    }

    fun openFolderInShelf(folder: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val decks = NotesStorage.loadDecksForFolder(ctx, folder)
            val summaries = NotesStorage.loadFolderSummaries(ctx)
            val deck = decks.firstOrNull()?.let { NotesStorage.hydrateDeckPage(it, it.safePageIndex) }
            _uiState.update {
                it.copy(
                    selectedFolder = folder,
                    decks = decks,
                    activeDeck = deck,
                    folderSummaries = summaries,
                    notesShelfLevel = NotesShelfLevel.NOTEBOOKS
                )
            }
        }
    }

    fun openNotebookDeck(deck: NoteDeck) {
        personalUndoSnapshots.clear()
        personalRedoSnapshots.clear()
        val applyOpenedDeck: (NoteDeck) -> Unit = { hydrated ->
            _uiState.update {
                it.copy(
                    selectedFolder = hydrated.folderName,
                    activeDeck = hydrated,
                    notesShelfLevel = NotesShelfLevel.CANVAS,
                    inkStatusMessage = null
                )
            }
            _whiteboardState.update {
                it.copy(
                    mode = WhiteboardMode.PERSONAL,
                    personalStrokes = hydrated.activePage.strokes,
                    personalRedoStack = hydrated.activePage.redoStack,
                    hasPersonalRedo = false,
                    gridMode = hydrated.defaultGridMode,
                    paperBackgroundArgb = hydrated.paperBackgroundArgb,
                    zoomScale = 1f,
                    panOffsetX = 0f,
                    panOffsetY = 0f
                )
            }
        }
        if (deck.activePage.isHydrated) {
            applyOpenedDeck(deck)
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                val hydrated = NotesStorage.hydrateDeckPage(deck, deck.safePageIndex)
                applyOpenedDeck(hydrated)
            }
        }
    }

    fun navigateBackInShelf() {
        val current = _uiState.value.notesShelfLevel
        if (current == NotesShelfLevel.CANVAS) {
            syncActiveDeckFromPersonalBoard()
            val ctx = getApplication<Application>()
            val folder = _uiState.value.selectedFolder
            viewModelScope.launch(Dispatchers.IO) {
                val decks = NotesStorage.loadDecksForFolder(ctx, folder)
                val summaries = NotesStorage.loadFolderSummaries(ctx)
                _uiState.update {
                    it.copy(
                        decks = decks,
                        folderSummaries = summaries,
                        notesShelfLevel = NotesShelfLevel.NOTEBOOKS,
                        inkStatusMessage = null
                    )
                }
            }
        } else if (current == NotesShelfLevel.NOTEBOOKS) {
            val ctx = getApplication<Application>()
            viewModelScope.launch(Dispatchers.IO) {
                val summaries = NotesStorage.loadFolderSummaries(ctx)
                _uiState.update {
                    it.copy(
                        folderSummaries = summaries,
                        notesShelfLevel = NotesShelfLevel.FOLDERS,
                        inkStatusMessage = null
                    )
                }
            }
        }
    }

    fun createCustomNotebook(
        folderName: String,
        title: String,
        coverAccentArgb: Long,
        canvasFormat: NotebookCanvasFormat,
        gridMode: WhiteboardGridMode,
        smartInkRefinement: Boolean
    ) {
        createCustomNotebook(
            folderName = folderName,
            title = title,
            coverAccentArgb = coverAccentArgb,
            canvasFormat = canvasFormat,
            gridMode = gridMode,
            paperBackgroundArgb = _uiState.value.notebookPreferences.defaultPaperBackgroundArgb,
            smartInkRefinement = smartInkRefinement
        )
    }

    fun createCustomNotebook(
        folderName: String,
        title: String,
        coverAccentArgb: Long,
        canvasFormat: NotebookCanvasFormat,
        gridMode: WhiteboardGridMode,
        paperBackgroundArgb: Long,
        smartInkRefinement: Boolean
    ) {
        val ctx = getApplication<Application>()
        val created = NotesStorage.createDeck(
            context = ctx,
            folderName = folderName,
            title = title,
            coverAccentArgb = coverAccentArgb,
            canvasFormat = canvasFormat,
            defaultGridMode = gridMode,
            paperBackgroundArgb = paperBackgroundArgb,
            smartInkRefinement = smartInkRefinement
        )
        val decks = NotesStorage.loadDecksForFolder(ctx, folderName)
        val summaries = NotesStorage.loadFolderSummaries(ctx)
        _uiState.update {
            it.copy(
                selectedFolder = folderName,
                decks = decks,
                folderSummaries = summaries
            )
        }
        openNotebookDeck(created)
    }

    fun updateNotebookPreferences(prefs: NotebookUserPreferences) {
        val ctx = getApplication<Application>()
        NotesStorage.saveNotebookPreferences(ctx, prefs)
        _uiState.update { it.copy(notebookPreferences = prefs) }
        _whiteboardState.update {
            it.copy(
                gridMode = prefs.defaultGridMode,
                paperBackgroundArgb = if (it.paperBackgroundArgb == 0L) prefs.defaultPaperBackgroundArgb else it.paperBackgroundArgb,
                strokeThickness = prefs.defaultStrokeThickness.coerceIn(1f, 24f),
                palmGuardEnabled = prefs.defaultPalmGuard,
                customColorSwatches = prefs.customColorSwatches
            )
        }
    }

    fun setPinnedFormula(formulaText: String?) {
        _uiState.update { it.copy(pinnedFormulaText = formulaText?.trim()?.takeIf(String::isNotBlank)) }
    }

    fun openNotebookMode() {
        loadNotebooksState()
        val deck = _uiState.value.activeDeck
        if (deck != null) {
            _whiteboardState.update {
                it.copy(
                    mode = WhiteboardMode.PERSONAL,
                    personalStrokes = deck.activePage.strokes,
                    personalRedoStack = deck.activePage.redoStack,
                    isFullscreen = true,
                    isCollapsed = false
                )
            }
        }
        _uiState.update { it.copy(isNotebookOpen = true) }
    }

    fun closeNotebookMode() {
        syncActiveDeckFromPersonalBoard()
        _whiteboardState.update { it.copy(isFullscreen = false) }
        _uiState.update { it.copy(isNotebookOpen = false, inkStatusMessage = null) }
    }

    fun selectNoteFolder(folder: String) {
        val ctx = getApplication<Application>()
        val decks = NotesStorage.loadDecksForFolder(ctx, folder)
        val deck = decks.firstOrNull()
        _uiState.update { it.copy(selectedFolder = folder, decks = decks, activeDeck = deck) }
        if (deck != null) {
            _whiteboardState.update {
                it.copy(
                    mode = WhiteboardMode.PERSONAL,
                    personalStrokes = deck.activePage.strokes,
                    personalRedoStack = deck.activePage.redoStack
                )
            }
        }
    }

    fun createNoteFolder(folderName: String) {
        val clean = folderName.trim()
        if (clean.isBlank()) return
        val ctx = getApplication<Application>()
        val folders = NotesStorage.addFolder(ctx, clean)
        val summaries = NotesStorage.loadFolderSummaries(ctx)
        _uiState.update { it.copy(folders = folders, folderSummaries = summaries) }
        selectNoteFolder(clean)
    }

    fun prevNotePage() {
        val deck = _uiState.value.activeDeck ?: return
        if (deck.safePageIndex <= 0) return
        switchToDeckPage(deck, deck.safePageIndex - 1)
    }

    fun nextNotePage() {
        val deck = _uiState.value.activeDeck ?: return
        if (deck.safePageIndex >= deck.pages.lastIndex) return
        switchToDeckPage(deck, deck.safePageIndex + 1)
    }

    fun addNotePage() {
        val deck = _uiState.value.activeDeck ?: return
        val updatedPages = deck.pages + NotePage()
        val updatedDeck = deck.copy(pages = updatedPages, currentPageIndex = updatedPages.lastIndex)
        _uiState.update { it.copy(activeDeck = updatedDeck) }
        scheduleDeckWrite(updatedDeck)
        personalUndoSnapshots.clear()
        personalRedoSnapshots.clear()
        _whiteboardState.update { it.copy(personalStrokes = emptyList(), personalRedoStack = emptyList(), hasPersonalRedo = false) }
    }

    fun jumpToNotePage(targetIdx: Int) {
        val deck = _uiState.value.activeDeck ?: return
        if (targetIdx !in deck.pages.indices) return
        switchToDeckPage(deck, targetIdx)
    }

    fun duplicateNotePage(index: Int) {
        val deck = _uiState.value.activeDeck ?: return
        if (index !in deck.pages.indices) return
        viewModelScope.launch(Dispatchers.IO) {
            val hydratedDeck = NotesStorage.hydrateDeckPage(deck, index)
            val source = hydratedDeck.pages[index]
            val cloned = source.copy(
                pageId = java.util.UUID.randomUUID().toString(),
                strokes = source.strokes.map { it.copy(id = java.util.UUID.randomUUID().toString()) },
                redoStack = emptyList(),
                isHydrated = true,
                rawJson = null
            )
            val mutable = hydratedDeck.pages.toMutableList()
            mutable.add(index + 1, cloned)
            val updatedDeck = hydratedDeck.copy(pages = mutable, currentPageIndex = index + 1)
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _uiState.update { it.copy(activeDeck = updatedDeck, inkStatusMessage = "Duplicated Page ${index + 1}") }
            personalUndoSnapshots.clear()
            personalRedoSnapshots.clear()
            _whiteboardState.update { it.copy(personalStrokes = cloned.strokes, personalRedoStack = emptyList(), hasPersonalRedo = false) }
        }
    }

    fun insertNotePageAfter(index: Int) {
        val deck = _uiState.value.activeDeck ?: return
        val insertAt = (index + 1).coerceIn(0, deck.pages.size)
        val newPage = NotePage()
        val mutable = deck.pages.toMutableList()
        mutable.add(insertAt, newPage)
        val updatedDeck = deck.copy(pages = mutable, currentPageIndex = insertAt)
        _uiState.update { it.copy(activeDeck = updatedDeck, inkStatusMessage = "Inserted Page ${insertAt + 1}") }
        personalUndoSnapshots.clear()
        personalRedoSnapshots.clear()
        _whiteboardState.update { it.copy(personalStrokes = emptyList(), personalRedoStack = emptyList(), hasPersonalRedo = false) }
        scheduleDeckWrite(updatedDeck)
    }

    fun deleteNotePage(index: Int) {
        val deck = _uiState.value.activeDeck ?: return
        if (deck.pages.size <= 1 || index !in deck.pages.indices) return
        viewModelScope.launch(Dispatchers.IO) {
            val mutable = deck.pages.toMutableList()
            mutable.removeAt(index)
            val nextIdx = index.coerceAtMost(mutable.lastIndex)
            val updatedDeck = NotesStorage.hydrateDeckPage(
                deck.copy(pages = mutable, currentPageIndex = nextIdx),
                nextIdx
            )
            NotesStorage.saveDeck(getApplication(), updatedDeck)
            _uiState.update { it.copy(activeDeck = updatedDeck, inkStatusMessage = "Deleted Page ${index + 1}") }
            personalUndoSnapshots.clear()
            personalRedoSnapshots.clear()
            _whiteboardState.update {
                it.copy(
                    personalStrokes = updatedDeck.activePage.strokes,
                    personalRedoStack = updatedDeck.activePage.redoStack,
                    hasPersonalRedo = false
                )
            }
        }
    }

    fun flagLassoSelectionAsMistake(
        errorClass: MistakeErrorClass,
        selectedStrokes: List<SharedStroke>
    ) {
        if (selectedStrokes.isEmpty()) return
        val folder = _uiState.value.selectedFolder.ifBlank { "General" }
        val pageNum = (_uiState.value.activeDeck?.safePageIndex ?: 0) + 1
        val textSnippet = selectedStrokes
            .mapNotNull { it.text.trim().takeIf(String::isNotBlank) }
            .joinToString(" | ")
            .take(80)
        val note = if (textSnippet.isNotBlank()) {
            "$textSnippet ($folder P$pageNum)"
        } else {
            "Lasso derivation (${selectedStrokes.size} strokes) • $folder P$pageNum"
        }
        val ctx = getApplication<Application>()
        StudyHistoryStore.logNotebookMistake(ctx, folder, errorClass, note)
        val deck = RevisionDeckStore.syncMistakeRevisionDeck(ctx)
        _uiState.update {
            it.copy(inkStatusMessage = "Flagged ${errorClass.label} mistake → ${deck.cards.size} revision cards")
        }
    }

    private fun switchToDeckPage(deck: NoteDeck, targetIdx: Int) {
        val safeTarget = targetIdx.coerceIn(0, deck.pages.lastIndex)
        val applySwitch: (NoteDeck) -> Unit = { hydrated ->
            _uiState.update { it.copy(activeDeck = hydrated) }
            personalUndoSnapshots.clear()
            personalRedoSnapshots.clear()
            _whiteboardState.update {
                it.copy(
                    personalStrokes = hydrated.activePage.strokes,
                    personalRedoStack = hydrated.activePage.redoStack,
                    hasPersonalRedo = false
                )
            }
            scheduleDeckWrite(hydrated)
        }
        val targetPage = deck.pages[safeTarget]
        if (targetPage.isHydrated) {
            applySwitch(deck.copy(currentPageIndex = safeTarget))
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                val hydrated = NotesStorage.hydrateDeckPage(deck.copy(currentPageIndex = safeTarget), safeTarget)
                applySwitch(hydrated)
            }
        }
    }

    private fun snapshotActiveDeckFromPersonalBoard(): NoteDeck? {
        val deck = _uiState.value.activeDeck ?: return null
        val wb = _whiteboardState.value
        val idx = deck.safePageIndex
        val nextPages = deck.pages.mapIndexed { i, page ->
            if (i == idx) page.copy(strokes = wb.personalStrokes, redoStack = wb.personalRedoStack) else page
        }
        val updatedDeck = deck.copy(pages = nextPages, updatedAtMs = System.currentTimeMillis())
        _uiState.update { it.copy(activeDeck = updatedDeck) }
        return updatedDeck
    }

    private fun syncActiveDeckFromPersonalBoard() {
        val updatedDeck = snapshotActiveDeckFromPersonalBoard() ?: return
        scheduleDeckWrite(updatedDeck)
    }

    /**
     * Cancels pending debounced notebooks writes and persists the personal board and
     * active deck immediately. Called when the host activity pauses so backgrounding
     * or process death cannot drop the last strokes of a session.
     */
    fun flushPendingNotebookWrites() {
        deckWriteJob?.cancel()
        deckWriteJob = null
        personalWriteJob?.cancel()
        personalWriteJob = null
        val deckToWrite = snapshotActiveDeckFromPersonalBoard()
        val strokesJson = WhiteboardModel.serializePersonalStrokes(_whiteboardState.value.personalStrokes)
        viewModelScope.launch(Dispatchers.IO) {
            wbPrefs.edit().putString(KEY_PERSONAL_STROKES, strokesJson).commit()
            if (deckToWrite != null) {
                NotesStorage.saveDeck(getApplication(), deckToWrite)
            }
        }
    }

    /**
     * Flushes the current notebook, then opens [target] without waiting for the
     * debounce window. Prevents rapid deck switches from losing the previous page.
     */
    fun flushAndOpenNotebookDeck(target: NoteDeck) {
        deckWriteJob?.cancel()
        deckWriteJob = null
        personalWriteJob?.cancel()
        personalWriteJob = null
        val deckToWrite = snapshotActiveDeckFromPersonalBoard()
        val strokesJson = WhiteboardModel.serializePersonalStrokes(_whiteboardState.value.personalStrokes)
        viewModelScope.launch(Dispatchers.IO) {
            wbPrefs.edit().putString(KEY_PERSONAL_STROKES, strokesJson).commit()
            if (deckToWrite != null) {
                NotesStorage.saveDeck(getApplication(), deckToWrite)
            }
        }
        openNotebookDeck(target)
    }

    private fun scheduleDeckWrite(fallback: NoteDeck) {
        deckWriteJob?.cancel()
        deckWriteJob = viewModelScope.launch(Dispatchers.IO) {
            delay(450L)
            NotesStorage.saveDeck(getApplication(), _uiState.value.activeDeck ?: fallback)
        }
    }

    fun snapLastStrokeGeometry() {
        val wb = _whiteboardState.value
        val list = wb.activeStrokes
        val last = list.lastOrNull() ?: return
        val snapped = DigitalInkAndShapeHelper.snapRoughShape(last)
        if (snapped == null) {
            _uiState.update { it.copy(inkStatusMessage = "Draw a circle, triangle, rectangle, or straight arrow to snap.") }
            return
        }
        if (wb.mode == WhiteboardMode.PERSONAL) {
            pushPersonalUndoSnapshot(wb.personalStrokes)
        }
        val nextList = list.dropLast(1) + snapped
        _whiteboardState.update { state ->
            if (state.mode == WhiteboardMode.SHARED) state.copy(sharedStrokes = nextList)
            else state.copy(personalStrokes = nextList, personalRedoStack = emptyList())
        }
        if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) syncActiveDeckFromPersonalBoard()
        if (wb.mode == WhiteboardMode.PERSONAL) persistPersonalWhiteboard()
        _uiState.update { it.copy(inkStatusMessage = "Snapped to ${snapped.shape}!") }
    }

    fun recognizeInkToText(canvasWidthPx: Float, canvasHeightPx: Float) {
        recognizeInkToText(canvasWidthPx, canvasHeightPx, emptySet())
    }

    fun recognizeInkToText(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        targetStrokeIds: Set<String>
    ) {
        val wb = _whiteboardState.value
        val allStrokes = wb.activeStrokes
        val candidateStrokes = if (targetStrokeIds.isNotEmpty()) {
            allStrokes.filter { it.id in targetStrokeIds }
        } else {
            allStrokes
        }
        DigitalInkAndShapeHelper.recognizeInkWithMetadata(
            strokes = candidateStrokes,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            onStatus = { msg -> _uiState.update { it.copy(inkStatusMessage = msg) } },
            onRecognized = { recognized, convertedIds, bounds ->
                val latestWb = _whiteboardState.value
                val idSet = convertedIds.toSet()
                val sourceInk = candidateStrokes.filter { it.id in idSet }
                val textStyle = WhiteboardModel.deriveInkTextStyle(sourceInk, bounds, canvasHeightPx)
                val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
                val textStroke = WhiteboardModel.newStroke(
                    colorArgb = textStyle?.colorArgb ?: latestWb.selectedColorArgb,
                    thickness = textStyle?.fontSizePx ?: latestWb.strokeThickness.coerceIn(16f, 72f),
                    points = listOf(
                        NormalizedPoint(
                            (textStyle?.leftX ?: bounds.left).coerceIn(0.04f, 0.92f),
                            (textStyle?.baselineY ?: bounds.bottom).coerceIn(0.08f, 0.96f)
                        )
                    ),
                    authorUid = uid,
                    epoch = latestWb.clearEpoch,
                    shape = "text",
                    text = recognized
                )
                if (latestWb.mode == WhiteboardMode.PERSONAL) {
                    val removedStrokes = latestWb.personalStrokes.filter { it.id in idSet }
                    pushPersonalUndoSnapshot(latestWb.personalStrokes)
                    val replaced = (latestWb.personalStrokes.filterNot { it.id in idSet } + textStroke).takeLast(300)
                    _whiteboardState.update {
                        it.copy(personalStrokes = replaced, personalRedoStack = emptyList())
                    }
                    if (_uiState.value.isNotebookOpen || _uiState.value.activeDeck != null) {
                        syncActiveDeckFromPersonalBoard()
                    }
                    persistPersonalWhiteboard()
                    val transition = InkCrossFadeTransition(
                        fadedOutStrokes = removedStrokes,
                        createdTextId = textStroke.id
                    )
                    _uiState.update {
                        it.copy(
                            inkStatusMessage = "Converted ink → \"$recognized\"",
                            inkCrossFade = transition
                        )
                    }
                    viewModelScope.launch {
                        delay(480L)
                        _uiState.update { cur ->
                            if (cur.inkCrossFade?.createdTextId == textStroke.id) {
                                cur.copy(inkCrossFade = null)
                            } else cur
                        }
                    }
                } else {
                    applyCommittedStroke(textStroke)
                    _uiState.update { it.copy(inkStatusMessage = "Converted ink → \"$recognized\"") }
                }
            }
        )
    }

    fun recognizeDppImageOcr(imagePathOrUri: String) {
        val ctx = getApplication<Application>()
        DigitalInkAndShapeHelper.recognizeTextFromImageFile(
            context = ctx,
            imagePathOrUri = imagePathOrUri,
            onStatus = { msg -> _uiState.update { it.copy(inkStatusMessage = msg) } },
            onRecognized = { extracted ->
                _uiState.update {
                    it.copy(
                        ocrExtractedText = extracted,
                        inkStatusMessage = "OCR extracted ${extracted.lines().size} lines"
                    )
                }
            }
        )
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

    private fun persistPersonalWhiteboard() {
        personalWriteJob?.cancel()
        personalWriteJob = viewModelScope.launch(Dispatchers.IO) {
            delay(350L)
            val latest = WhiteboardModel.serializePersonalStrokes(_whiteboardState.value.personalStrokes)
            wbPrefs.edit().putString(KEY_PERSONAL_STROKES, latest).apply()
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
        val (_, streak) = StudyHistoryStore.recordSession(
            getApplication(), minutes = durationMinutes, subject = cleanSubj, mode = intent
        )
        EconomyAndPetStore.awardFocusCoins(getApplication(), durationMinutes, streak)
        leaderboardRepo.recordFocusSession(durationMinutes, 0, cleanSubj, streak)
        viewModelScope.launch { runCatching { leaderboardRepo.syncAndFetch(LeaderboardPeriod.DAILY) } }
        _uiState.update { it.copy(studyIntent = intent, statusBanner = "Session saved • $durationMinutes min") }
        refreshIdentity()
        refreshDirectory()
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
        val next = !mediaState.value.isMicEnabled
        val changed = webRtcClient.setMicEnabled(next)
        if (changed) syncMediaPresence()
        return changed
    }

    fun toggleCamera(): Boolean {
        val next = !mediaState.value.isCameraEnabled
        val changed = webRtcClient.setCameraEnabled(next)
        if (changed) syncMediaPresence()
        return changed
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
        val wbEpoch = _whiteboardState.value.clearEpoch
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
