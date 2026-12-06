package app.omkar.lockedin.nativeui.ui.rooms

/** Small deterministic policies shared by the room UI and tests. */
internal object RoomSessionLogic {
    fun canonicalRoomId(raw: String): String = raw.trim().uppercase(java.util.Locale.US)
        .replace(Regex("[^A-Z0-9-]"), "")

    fun diagnosticError(httpCode: Int, body: String): String =
        "HTTP $httpCode${if (body.isBlank()) "" else ": ${body.trim().take(180)}"}"

    fun parseTwoPeerIds(documentIds: List<String>, localPeerId: String): Set<String> =
        documentIds.filter { it.isNotBlank() && it != localPeerId }.toSet()

    fun activeRemotePeerIds(participants: List<RoomParticipant>, localPeerId: String): Set<String> =
        participants.asSequence().map { it.peerId }.filter { it.isNotBlank() && it != localPeerId }.toSet()

    fun shouldQueueIce(remoteDescriptionSet: Boolean): Boolean = !remoteDescriptionSet

    fun applyTimerPreset(currentMinutes: Int, preset: String, customMinutes: Int = currentMinutes): Int? = when (preset) {
        "25/5" -> 25
        "50/10" -> 50
        "Custom" -> customMinutes.coerceIn(5, 180)
        else -> null
    }
    fun aggregateSessionMinutes(records: List<app.omkar.lockedin.nativeui.data.StudySessionRecord>): Int = records.sumOf { it.minutes.coerceAtLeast(0) }
    fun sessionSummaryKey(roomId: String, startMs: Long): String = "$roomId:$startMs"
    fun isValidStudyIntent(intent: String): Boolean = intent in setOf("Deep Focus", "Solving Problems", "Open for Doubts", "On Break")
    fun connectionHealth(receivedFrames: Long, decodedFrames: Long): Int = when {
        receivedFrames <= 0 -> 35
        decodedFrames <= 0 -> 55
        else -> 100
    }
    fun isVideoStalled(receivedFrames: Long, decodedFrames: Long): Boolean = receivedFrames > 0 && decodedFrames <= 0
    fun roster(participants: List<RoomParticipant>, self: RoomParticipant): List<RoomParticipant> {
        val seenPeerIds = LinkedHashSet<String>().apply {
            if (self.peerId.isNotBlank()) add(self.peerId)
        }
        val remote = participants.filter { peer ->
            val peerKey = peer.peerId.trim()
            peerKey.isNotBlank() && peerKey != self.peerId && seenPeerIds.add(peerKey)
        }
        return listOf(self.copy(isSelf = true)) + remote
    }

    fun remainingSeconds(timerEndAtMs: Long, nowMs: Long): Int =
        (((timerEndAtMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    fun iceRetryDelayMs(attempt: Int): Long = when (attempt.coerceAtLeast(0)) {
        0 -> 3_000L
        1 -> 6_000L
        else -> 12_000L
    }

    fun boundedPcmSample(sample: Float): Short =
        (sample.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()

    fun desiredAudioMode(isMicEnabled: Boolean): Int =
        if (isMicEnabled) android.media.AudioManager.MODE_IN_COMMUNICATION
        else android.media.AudioManager.MODE_NORMAL

    fun shouldUseCommunicationRouting(isMicEnabled: Boolean): Boolean = isMicEnabled

    fun preferredBluetoothDeviceType(isMicEnabled: Boolean): Int =
        if (isMicEnabled) android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        else android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP

    const val ROOM_HEARTBEAT_INTERVAL_MS = 45_000L

    data class HeartbeatSnapshot(
        val roomId: String,
        val isRunning: Boolean,
        val subject: String,
        val micEnabled: Boolean,
        val camEnabled: Boolean,
        val timerShared: Boolean,
        val studyIntent: String
    )

    fun shouldWriteHeartbeat(
        lastSnapshot: HeartbeatSnapshot?,
        current: HeartbeatSnapshot,
        lastWriteMs: Long,
        nowMs: Long
    ): Boolean {
        if (lastSnapshot == null || lastSnapshot != current) return true
        return (nowMs - lastWriteMs) >= ROOM_HEARTBEAT_INTERVAL_MS
    }
}
