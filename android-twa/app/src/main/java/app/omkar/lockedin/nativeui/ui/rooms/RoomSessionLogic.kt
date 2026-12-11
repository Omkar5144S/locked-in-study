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

    const val ROOM_HEARTBEAT_INTERVAL_MS = 30_000L

    /** Ghost cutoff (R2 Step 4): a participant whose heartbeat is older than this is pruned. */
    const val PARTICIPANT_PRUNE_MS = 45_000L

    /** Parse the BuildConfig TURN url list (comma separated, blank = STUN-only build). */
    fun parseTurnUrls(raw: String): List<String> =
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /** R2 Step 1: after this many consecutive stream drops, fall back to polling (kept for a week). */
    fun shouldFallbackToPolling(consecutiveStreamFailures: Int): Boolean =
        consecutiveStreamFailures >= 2

    fun streamRetryDelayMs(consecutiveFailures: Int): Long = when {
        consecutiveFailures <= 1 -> 1_000L
        consecutiveFailures == 2 -> 3_000L
        consecutiveFailures == 3 -> 6_000L
        else -> 12_000L
    }

    data class WebChannelFrames(val frames: List<String>, val remainder: String)

    /**
     * Splits a WebChannel byte stream buffer into `<utf16-length>\n<payload>` frames.
     * Lengths count UTF-16 code units, i.e. Kotlin [String.length] units, so reading the
     * stream as chars and slicing by length is exact, emoji included. Incomplete trailing
     * data is returned as the remainder to prepend to the next chunk.
     */
    fun extractWebChannelFrames(buffer: String): WebChannelFrames {
        val frames = mutableListOf<String>()
        var rest = buffer
        while (true) {
            val trimmed = rest.trimStart('\n', '\r')
            if (trimmed.isEmpty()) return WebChannelFrames(frames, "")
            val headerEnd = trimmed.indexOf('\n')
            if (headerEnd < 0) return WebChannelFrames(frames, rest)
            val length = trimmed.substring(0, headerEnd).trim().toIntOrNull()
                ?: return WebChannelFrames(frames, rest)
            val payloadStart = headerEnd + 1
            if (trimmed.length - payloadStart < length) return WebChannelFrames(frames, rest)
            frames += trimmed.substring(payloadStart, payloadStart + length)
            rest = trimmed.substring(payloadStart + length)
        }
    }

    enum class ListenMessageKind { DOCUMENT_CHANGE, DOCUMENT_DELETE, TARGET_CURRENT, TARGET_RESET, EXISTENCE_FILTER, STREAM_ERROR, NOOP, OTHER }

    fun classifyListenMessage(messageJson: String): ListenMessageKind {
        val msg = messageJson.trim()
        return when {
            msg == "\"noop\"" || msg.startsWith("\"noop\"") -> ListenMessageKind.NOOP
            msg.startsWith("{\"error\"") -> ListenMessageKind.STREAM_ERROR
            msg.contains("\"documentChange\"") -> ListenMessageKind.DOCUMENT_CHANGE
            msg.contains("\"documentDelete\"") || msg.contains("\"documentRemove\"") -> ListenMessageKind.DOCUMENT_DELETE
            msg.contains("\"targetChangeType\"") && msg.contains("\"CURRENT\"") -> ListenMessageKind.TARGET_CURRENT
            msg.contains("\"targetChangeType\"") && msg.contains("\"RESET\"") -> ListenMessageKind.TARGET_RESET
            msg.contains("\"filter\"") -> ListenMessageKind.EXISTENCE_FILTER
            else -> ListenMessageKind.OTHER
        }
    }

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
