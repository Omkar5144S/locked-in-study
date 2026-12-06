package app.omkar.lockedin.nativeui.ui.rooms

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer
import app.omkar.lockedin.nativeui.data.AcademicStream
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.LeaderboardPeriod
import app.omkar.lockedin.nativeui.data.LeaderboardRepository
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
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
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

data class RoomsUiState(
    val rooms: List<StudyRoom> = emptyList(),
    val isLoadingDirectory: Boolean = false,
    val joinCodeInput: String = "",
    val isEnteringRoom: Boolean = false,
    val enteringStatusText: String = "Joining room...",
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
    val batterySaver: Boolean = false
) {
    val formattedRoomTimer: String
        get() = formatRoomSeconds(roomRemainingSeconds)

    companion object {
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
    }

    private val prefs = application.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
    private val wbPrefs = application.getSharedPreferences(WB_PREFS, Context.MODE_PRIVATE)
    private val repository = FirebaseRoomsRepository(application)
    private val leaderboardRepo = LeaderboardRepository(application)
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

    private var timerTickerJob: Job? = null
    private var roomSyncJob: Job? = null
    private var directoryPollJob: Job? = null
    private var isRoomsTabVisible: Boolean = false
    private var isAppForeground: Boolean = true
    private var lastDirectoryFetchMs: Long = 0L
    private var lastLocalTimerActionMs: Long = 0L
    private var lastSyncedRemoteUpdatedAtMs: Long = 0L
    private var roomSessionStartMs: Long = 0L
    private var activeRoomSessionId: String? = null
    private val savedRoomSessions = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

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
                    } else null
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
        _uiState.update {
            it.copy(
                isEnteringRoom = true,
                enteringStatusText = "Creating room • Connecting P2P...",
                statusBanner = null
            )
        }
        viewModelScope.launch {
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
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isEnteringRoom = false,
                        statusBanner = error.message ?: "Unable to create room."
                    )
                }
            }
        }
    }

    fun joinByCode(rawCode: String = _uiState.value.joinCodeInput) {
        val state = _uiState.value
        if (state.isEnteringRoom) return
        val clean = FirebaseRoomsRepository.normalizeRoomCode(rawCode)
        if (clean.length < 3) {
            _uiState.update { it.copy(statusBanner = "Enter a valid room code (at least 3 characters).") }
            return
        }
        _uiState.update {
            it.copy(
                isEnteringRoom = true,
                enteringStatusText = "Joining room • Connecting P2P...",
                statusBanner = null
            )
        }
        viewModelScope.launch {
            try {
                val room = repository.joinRoomByCode(
                    rawCode = clean,
                    displayName = state.studentName,
                    initials = state.studentInitials,
                    subject = state.studentSubject
                )
                enterRoom(room)
            } catch (error: IllegalArgumentException) {
                _uiState.update { it.copy(isEnteringRoom = false, statusBanner = error.message) }
            } catch (error: IllegalStateException) {
                _uiState.update { it.copy(isEnteringRoom = false, statusBanner = error.message ?: "Unable to authenticate with Firebase.") }
            }
        }
    }

    fun joinPublicRoom(room: StudyRoom) {
        val state = _uiState.value
        if (state.isEnteringRoom) return
        _uiState.update {
            it.copy(
                isEnteringRoom = true,
                enteringStatusText = "Joining room • Connecting P2P...",
                statusBanner = null
            )
        }
        viewModelScope.launch {
            try {
                val joined = repository.joinPublicRoom(
                    room = room,
                    displayName = state.studentName,
                    initials = state.studentInitials,
                    subject = state.studentSubject
                )
                enterRoom(joined)
            } catch (error: IllegalArgumentException) {
                _uiState.update { it.copy(isEnteringRoom = false, statusBanner = error.message) }
            } catch (error: IllegalStateException) {
                _uiState.update { it.copy(isEnteringRoom = false, statusBanner = error.message ?: "Unable to authenticate with Firebase.") }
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
                isEnteringRoom = false,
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

        roomSyncJob = viewModelScope.launch {
            lastSyncedRemoteUpdatedAtMs = 0L
            var cycleCount = 0
            var consecutiveQuotaErrors = 0
            var lastRemoteIds: Set<String> = emptySet()
            while (true) {
                val current = _uiState.value
                val room = current.activeRoom ?: break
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
                val shouldPollSignals = !allPeersConnected || activeRemoteIds != lastRemoteIds || (cycleCount % 3 == 0)
                lastRemoteIds = activeRemoteIds

                if (shouldPollSignals) {
                    val signals = repository.fetchRoomSignals(roomId)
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

                val nextDiag = repository.connectionDiagnostics() + "\nWebRTC: " +
                    (webRtcClient.peerDiagnostics().ifBlank { "no remote peers yet" })
                if (_diagnosticsText.value != nextDiag) {
                    _diagnosticsText.value = nextDiag
                }

                var nextRemaining = _roomRemainingSeconds.value
                var nextRunning = current.roomTimerRunning
                var nextOffline = current.isOfflineMode
                var nextBanner = current.statusBanner

                if (remoteRoom != null) {
                    consecutiveQuotaErrors = 0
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
                    consecutiveQuotaErrors++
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
                    if (latest.activeRoom == nextRoom &&
                        latest.participants == nextRoster &&
                        latest.messages == mergedMessages &&
                        latest.roomTimerRunning == nextRunning &&
                        latest.isOfflineMode == nextOffline &&
                        latest.syncErrorReason == nextErr &&
                        latest.statusBanner == nextBanner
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
                            statusBanner = nextBanner
                        )
                    }
                }

                cycleCount++
                val delayMs = if (consecutiveQuotaErrors > 0) {
                    (60_000L shl (consecutiveQuotaErrors - 1).coerceAtMost(2)).coerceAtMost(300_000L)
                } else if (allPeersConnected) {
                    3500L
                } else {
                    2000L
                }
                delay(delayMs)
            }
        }
    }

    private fun isQuotaExceededError(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return raw.contains("429") || raw.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
    }

    private fun formatSyncError(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return if (isQuotaExceededError(raw)) {
            "Cloud quota paused • Using offline mode"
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

    fun cycleWhiteboardGrid() {
        _whiteboardState.update { state ->
            val next = when (state.gridMode) {
                WhiteboardGridMode.NONE -> WhiteboardGridMode.DOTS
                WhiteboardGridMode.DOTS -> WhiteboardGridMode.SQUARE
                WhiteboardGridMode.SQUARE -> WhiteboardGridMode.NONE
            }
            state.copy(gridMode = next)
        }
    }

    fun cycleWhiteboardThickness() {
        _whiteboardState.update { state ->
            val next = when {
                state.strokeThickness < 3.5f -> 5.5f
                state.strokeThickness < 7f -> 9f
                else -> 3f
            }
            state.copy(strokeThickness = next)
        }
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
        if (points.isEmpty()) return
        val wb = _whiteboardState.value
        val uid = PresenceAuth.getUid(getApplication()).ifBlank { PresenceAuth.getOrCreateGuestUid(getApplication()) }
        val isEraser = wb.tool == WhiteboardTool.ERASER
        val thickness = if (isEraser) (wb.strokeThickness * 3.5f).coerceAtLeast(12f) else wb.strokeThickness
        val shape = when (wb.tool) {
            WhiteboardTool.LINE -> "line"
            WhiteboardTool.ARROW -> "arrow"
            else -> "freehand"
        }
        val stroke = WhiteboardModel.newStroke(
            colorArgb = if (isEraser) 0xFF101722L else wb.selectedColorArgb,
            thickness = thickness,
            points = points,
            isEraser = isEraser,
            authorUid = uid,
            epoch = wb.clearEpoch,
            shape = shape
        )
        val modeAtCommit = wb.mode
        _whiteboardState.update { WhiteboardModel.addStroke(it, stroke, modeAtCommit) }
        if (modeAtCommit == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            val room = _uiState.value.activeRoom ?: return
            if (!room.isOfflineFallback) {
                pendingSharedStrokes.add(stroke)
                scheduleSharedStrokeFlush(room.id, wb.clearEpoch)
            }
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
        val uid = if (wb.mode == WhiteboardMode.SHARED) {
            PresenceAuth.getUid(getApplication()).ifBlank { null }
        } else null
        val (nextState, removed) = WhiteboardModel.undoLast(wb, uid, wb.mode)
        if (removed == null) return
        _whiteboardState.value = nextState
        if (wb.mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            pendingSharedStrokes.removeAll { it.id == removed.id }
            val room = _uiState.value.activeRoom ?: return
            if (!room.isOfflineFallback) {
                viewModelScope.launch { repository.deleteWhiteboardStroke(room.id, removed.id) }
            }
        }
    }

    fun clearActiveWhiteboard() {
        val wb = _whiteboardState.value
        val mode = wb.mode
        val nextState = WhiteboardModel.clearActive(wb, mode)
        _whiteboardState.value = nextState
        if (mode == WhiteboardMode.PERSONAL) {
            persistPersonalWhiteboard()
        } else {
            wbFlushJob?.cancel()
            val room = _uiState.value.activeRoom ?: return
            if (!room.isOfflineFallback) {
                viewModelScope.launch {
                    flushPendingSharedStrokes(room.id, wb.clearEpoch)
                    repository.clearWhiteboard(room.id, nextState.clearEpoch)
                }
            } else {
                pendingSharedStrokes.clear()
            }
        }
    }

    private fun persistPersonalWhiteboard() {
        val serialized = WhiteboardModel.serializePersonalStrokes(_whiteboardState.value.personalStrokes)
        wbPrefs.edit().putString(KEY_PERSONAL_STROKES, serialized).apply()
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
        wbFlushJob?.cancel()
        webRtcClient.release()
        noisePlayer.stop()
        _uiState.update {
            it.copy(
                activeRoom = null,
                participants = emptyList(),
                messages = emptyList(),
                roomTimerRunning = false,
                statusBanner = null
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
        directoryPollJob?.cancel()
        wbFlushJob?.cancel()
        webRtcClient.release()
        noisePlayer.stop()
        if (roomId != null) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                repository.leaveRoom(roomId)
            }
        }
    }
}
