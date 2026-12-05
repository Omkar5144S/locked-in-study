package app.omkar.lockedin.nativeui.ui.rooms

/** Small deterministic policies shared by the room UI and tests. */
internal object RoomSessionLogic {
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
        val remote = participants.filterNot { it.peerId == self.peerId }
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
}
