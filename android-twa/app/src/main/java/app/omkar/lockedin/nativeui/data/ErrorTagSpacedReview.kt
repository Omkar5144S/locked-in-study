package app.omkar.lockedin.nativeui.data

/**
 * Optional error-reason tags when logging a wrong question/card (v3.3.0.9).
 * Backward-compatible: null/absent tags are safe for legacy cards.
 */
enum class ErrorReasonTag(val wire: String) {
    CONCEPT_GAP("CONCEPT_GAP"),
    SILLY_ERROR("SILLY_ERROR"),
    TIME_PRESSURE("TIME_PRESSURE"),
    FORGOT_FORMULA("FORGOT_FORMULA");

    companion object {
        fun fromWire(raw: String?): ErrorReasonTag? {
            if (raw.isNullOrBlank()) return null
            val clean = raw.trim()
            return entries.firstOrNull { it.wire.equals(clean, ignoreCase = true) }
        }
    }
}

/**
 * Fixed spaced-retry ladder for wrong/tagged cards: 3d -> 7d -> 21d.
 * Resurfaces due items without requiring any Room schema migration.
 */
object ErrorTagSpacedReview {
    val RETRY_INTERVALS_DAYS = intArrayOf(3, 7, 21)
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val DAY_MINUTES = 24L * 60L

    /**
     * Given the current completed retry stage (0 = never retried on ladder),
     * returns the next interval in days: 0 -> 3, 1 -> 7, >=2 -> 21.
     */
    fun nextRetryIntervalDays(currentStage: Int): Int {
        val idx = currentStage.coerceIn(0, RETRY_INTERVALS_DAYS.lastIndex)
        return RETRY_INTERVALS_DAYS[idx]
    }

    /** Returns the next retry stage index capped at 21d rung (3 total rungs). */
    fun nextRetryStage(currentStage: Int): Int =
        (currentStage.coerceAtLeast(0) + 1).coerceAtMost(RETRY_INTERVALS_DAYS.size)

    fun nextDueAtMs(currentStage: Int, nowMs: Long): Long =
        nowMs + nextRetryIntervalDays(currentStage) * DAY_MS

    /**
     * Schedules a card marked wrong with an optional [errorTag] along the 3d -> 7d -> 21d ladder.
     * Existing cards with null/absent tag continue to work seamlessly.
     */
    fun scheduleWrongCard(
        card: FlashcardItem,
        errorTag: ErrorReasonTag?,
        nowMs: Long = System.currentTimeMillis()
    ): FlashcardItem {
        val days = nextRetryIntervalDays(card.errorRetryStage)
        val stageAfter = nextRetryStage(card.errorRetryStage)
        return card.copy(
            errorTag = errorTag?.wire ?: card.errorTag,
            errorRetryStage = stageAfter,
            intervalMinutes = days * DAY_MINUTES,
            dueAtMs = nowMs + days * DAY_MS,
            lastReviewedAtMs = nowMs
        )
    }

    /** Returns cards due for spaced review, optionally filtered to tagged errors. */
    fun dueTaggedCards(
        cards: List<FlashcardItem>,
        nowMs: Long = System.currentTimeMillis(),
        tagFilter: ErrorReasonTag? = null
    ): List<FlashcardItem> = cards
        .filter { card ->
            val cardTag = ErrorReasonTag.fromWire(card.errorTag)
            card.dueAtMs <= nowMs &&
                cardTag != null &&
                (tagFilter == null || cardTag == tagFilter)
        }
        .sortedBy { it.dueAtMs }

    /** Counts due cards grouped by error tag (legacy null-tag cards ignored safely). */
    fun dueCountByTag(
        cards: List<FlashcardItem>,
        nowMs: Long = System.currentTimeMillis()
    ): Map<ErrorReasonTag, Int> =
        dueTaggedCards(cards, nowMs)
            .mapNotNull { ErrorReasonTag.fromWire(it.errorTag) }
            .groupingBy { it }
            .eachCount()
}
