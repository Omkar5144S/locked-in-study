package app.omkar.lockedin.nativeui.data

/**
 * Pure helper for Lecture Checkpoint "2x Resume" bookmarks (v3.3.0.9).
 * Reuses the existing `lecture_checkpoints` model — NO embedded video player.
 */
object LectureCheckpointBookmarkLogic {
    private const val DOUBT_SEPARATOR = " | Doubt: "

    fun formatTimestamp(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /** Formats e.g. `1:12:40 — Angular momentum conservation`. */
    fun formatBookmarkLabel(elapsedLabel: String, topic: String): String {
        val cleanTime = elapsedLabel.trim().ifBlank { "0:00" }
        val cleanTopic = topic.trim()
        return if (cleanTopic.isEmpty()) cleanTime else "$cleanTime — $cleanTopic"
    }

    /** Builds the stored checkpoint note with an optional single-line pending-doubt note. */
    fun buildCheckpointNote(
        elapsedLabel: String,
        topic: String,
        pendingDoubt: String? = null
    ): String {
        val base = formatBookmarkLabel(elapsedLabel, topic)
        val doubt = pendingDoubt?.replace('\n', ' ')?.trim().orEmpty()
        return if (doubt.isEmpty()) base else "$base$DOUBT_SEPARATOR$doubt"
    }

    /** Returns the most recent checkpoint by `timestampMs`. */
    fun latestCheckpoint(checkpoints: List<LectureCheckpoint>): LectureCheckpoint? =
        checkpoints.maxByOrNull { it.timestampMs }

    /** Splits a stored prompt back into `(label, optionalDoubt)` for display. */
    fun parsePrompt(rawPrompt: String): Pair<String, String?> {
        val idx = rawPrompt.indexOf(DOUBT_SEPARATOR)
        return if (idx < 0) {
            rawPrompt.trim() to null
        } else {
            val label = rawPrompt.substring(0, idx).trim()
            val doubt = rawPrompt.substring(idx + DOUBT_SEPARATOR.length).trim().ifBlank { null }
            label to doubt
        }
    }
}
