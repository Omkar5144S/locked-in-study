package app.omkar.lockedin.nativeui.ui.rooms

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.omkar.lockedin.nativeui.data.AcademicStream
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.audio.ProceduralNoisePlayer
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class RoomsUiState(
    val rooms: List<StudyRoom> = emptyList(),
    val isLoadingDirectory: Boolean = false,
    val joinCodeInput: String = "",
    val isEnteringRoom: Boolean = false,
    val statusBanner: String? = null,
    val isOfflineMode: Boolean = false,
    val isPermissionDenied: Boolean = false,
    val syncErrorReason: String? = null,
    val connectionDiagnostics: String = "Waiting for room sync…",
    val activeRoom: StudyRoom? = null,
    val participants: List<RoomParticipant> = emptyList(),
    val messages: List<RoomMessage> = emptyList(),
    val chatInput: String = "",
    val roomRemainingSeconds: Int = 25 * 60,
    val roomTimerRunning: Boolean = false,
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
        get() {
            val s = roomRemainingSeconds.coerceAtLeast(0)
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

class RoomsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
    private val repository = FirebaseRoomsRepository(application)
    val webRtcClient = WebRtcRoomClient(application)
    val mediaState: StateFlow<RoomMediaState> = webRtcClient.mediaState
    private val noisePlayer = ProceduralNoisePlayer()

    private val _uiState = MutableStateFlow(loadIdentity(RoomsUiState()))
    val uiState: StateFlow<RoomsUiState> = _uiState.asStateFlow()

    private var timerTickerJob: Job? = null
    private var roomSyncJob: Job? = null
    private var lastLocalTimerActionMs: Long = 0L
    private var lastSyncedRemoteUpdatedAtMs: Long = 0L
    private var roomSessionStartMs: Long = 0L
    private var activeRoomSessionId: String? = null
    private val savedRoomSessions = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    init {
        refreshDirectory()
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

    fun refreshDirectory() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDirectory = true) }
            val (list, offline) = repository.fetchPublicRooms()
            val errorReason = if (offline) repository.lastSyncError ?: "Sync unavailable" else null
            _uiState.update {
                it.copy(
                    rooms = list,
                    isLoadingDirectory = false,
                    isOfflineMode = offline,
                    isPermissionDenied = offline && repository.isPermissionDenied,
                    syncErrorReason = errorReason,
                    statusBanner = if (offline) "Offline / local sync mode: $errorReason" else null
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
        viewModelScope.launch {
            _uiState.update { it.copy(isEnteringRoom = true, statusBanner = null) }
            val room = repository.createRoom(
                name = name,
                subject = subject,
                isPrivate = isPrivate,
                hostName = state.studentName,
                hostInitials = state.studentInitials,
                focusMinutes = focusMinutes
            )
            enterRoom(room)
        }
    }

    fun joinByCode(rawCode: String = _uiState.value.joinCodeInput) {
        val clean = FirebaseRoomsRepository.normalizeRoomCode(rawCode)
        if (clean.length < 3) {
            _uiState.update { it.copy(statusBanner = "Enter a valid room code (at least 3 characters).") }
            return
        }
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isEnteringRoom = true, statusBanner = null) }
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
        viewModelScope.launch {
            _uiState.update { it.copy(isEnteringRoom = true, statusBanner = null) }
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
        _uiState.update {
            it.copy(
                isEnteringRoom = false,
                activeRoom = room,
                participants = listOf(localParticipant(state, room)),
                messages = emptyList(),
                roomRemainingSeconds = initialSeconds,
                roomTimerRunning = room.isRunning,
                isOfflineMode = room.isOfflineFallback,
                syncErrorReason = if (room.isOfflineFallback) repository.lastSyncError else null,
                joinCodeInput = "",
                statusBanner = if (room.isOfflineFallback) {
                    val reason = repository.lastSyncError
                    if (!reason.isNullOrBlank()) "Offline room mode ($reason)" else "Offline room mode (syncs when online)"
                } else null
            )
        }
        roomSessionStartMs = System.currentTimeMillis()
        activeRoomSessionId = room.id
        savedRoomSessions.remove(room.id)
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
                if (current.roomTimerRunning && current.roomRemainingSeconds > 0) {
                    val next = current.roomRemainingSeconds - 1
                    _uiState.update {
                        it.copy(
                            roomRemainingSeconds = next,
                            roomTimerRunning = next > 0
                        )
                    }
                }
            }
        }

        roomSyncJob = viewModelScope.launch {
            lastSyncedRemoteUpdatedAtMs = 0L
            while (true) {
                val current = _uiState.value
                val room = current.activeRoom ?: break
                val status = if (current.roomTimerRunning) "FOCUSING" else "LOCKED_IN"
                val (remoteRoom, participants, messages) = repository.syncRoomState(
                    roomId = roomId,
                    displayName = current.studentName,
                    initials = current.studentInitials,
                    subject = room.subject,
                    status = status
                )
                val localPeerId = repository.getSelfPeerId()
                val roster = mergeLocalParticipant(participants, localPeerId, current, room)
                val activeRemoteIds = RoomSessionLogic.activeRemotePeerIds(roster, localPeerId)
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
                _uiState.update { latest ->
                    if (latest.activeRoom?.id != roomId) return@update latest
                    val mergedMessages = mergeMessages(latest.messages, messages)
                    var nextRemaining = latest.roomRemainingSeconds
                    var nextRunning = latest.roomTimerRunning
                    var nextOffline = latest.isOfflineMode
                    var nextBanner = latest.statusBanner

                    if (remoteRoom != null) {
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
                    }

                    latest.copy(
                        connectionDiagnostics = repository.connectionDiagnostics() + "\nWebRTC: " +
                            (webRtcClient.peerDiagnostics().ifBlank { "no remote peers yet" }),
                        activeRoom = remoteRoom ?: latest.activeRoom,
                        participants = mergeLocalParticipant(participants, repository.getSelfPeerId(), latest, remoteRoom ?: latest.activeRoom!!),
                        messages = mergedMessages,
                        roomRemainingSeconds = nextRemaining,
                        roomTimerRunning = nextRunning,
                        isOfflineMode = nextOffline,
                        syncErrorReason = if (nextOffline) repository.lastSyncError else null,
                        statusBanner = nextBanner
                    )
                }
                delay(2000L)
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
        val secs = if (state.roomRemainingSeconds <= 0) 25 * 60 else state.roomRemainingSeconds
        val endAt = if (nextRunning) System.currentTimeMillis() + secs * 1000L else 0L
        lastLocalTimerActionMs = System.currentTimeMillis()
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
        val (todayMinutes, streak) = StudyHistoryStore.recordSession(
            getApplication(), minutes = durationMinutes, subject = subject.ifBlank { _uiState.value.activeRoom?.subject ?: "General" }, mode = intent
        )
        EconomyAndPetStore.awardFocusCoins(getApplication(), durationMinutes, streak)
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
        val minutes = RoomSessionLogic.applyTimerPreset(_uiState.value.roomRemainingSeconds / 60, preset) ?: return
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
        if (activeRoomSessionId == room.id) saveRoomSession(0, room.subject, _uiState.value.studyIntent)
        timerTickerJob?.cancel()
        roomSyncJob?.cancel()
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
            repository.leaveRoom(room.id)
            activeRoomSessionId = null
            refreshDirectory()
        }
    }

    override fun onCleared() {
        val roomId = _uiState.value.activeRoom?.id
        super.onCleared()
        timerTickerJob?.cancel()
        roomSyncJob?.cancel()
        webRtcClient.release()
        noisePlayer.stop()
        if (roomId != null) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                repository.leaveRoom(roomId)
            }
        }
    }
}
