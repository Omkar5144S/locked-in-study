package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.core.design.VividTokens
import androidx.compose.ui.graphics.Color

/**
 * Milestone C9 "Why wrong?" tagging + Milestone C10 speed-vs-accuracy dot
 * + Milestone C11 weak-chapter auto-nudge pure logic.
 */
object WhyWrongLogic {
    /** Chips shown after a wrong answer (Practice / Timed / Mock). */
    val chips: List<MistakeErrorClass> = listOf(
        MistakeErrorClass.CONCEPT,
        MistakeErrorClass.SILLY_MISTAKE,
        MistakeErrorClass.FORGOT_FORMULA,
        MistakeErrorClass.TIME_PRESSURE
    )

    /** 1-tap chip -> error class; unknown label falls back to CONCEPT. */
    fun tagForChip(label: String?): MistakeErrorClass =
        chips.firstOrNull { it.label.equals(label?.trim(), ignoreCase = true) }
            ?: MistakeErrorClass.fromTag(label)

    /** Room `PyqAttemptEntity.errorClass` and `FlaggedMistakeEntry.errorClass` targets. */
    data class Targets(val roomErrorClass: String, val flaggedErrorClass: MistakeErrorClass)

    fun targetsFor(chip: MistakeErrorClass): Targets =
        Targets(roomErrorClass = chip.name, flaggedErrorClass = chip)

    /** Untagged legacy rows stay CONCEPT; no backfill writes. */
    fun existingOrThrow(raw: String?): MistakeErrorClass = MistakeErrorClass.fromTag(raw)
}

object SpeedAccuracyDotLogic {
    enum class Tier(val label: String) { GREEN("Fast & accurate"), AMBER("Steady"), RED("Too slow") }

    const val FAST_UNDER_MS = 10_000L
    const val SLOW_ABOVE_MS = 30_000L

    /** <10s green; 10-30s amber; >30s red; unknown (<0) -> null. */
    fun tierFor(timeMs: Long): Tier? = when {
        timeMs < 0L -> null
        timeMs < FAST_UNDER_MS -> Tier.GREEN
        timeMs <= SLOW_ABOVE_MS -> Tier.AMBER
        else -> Tier.RED
    }

    fun colorFor(tier: Tier?): Color? = when (tier) {
        Tier.GREEN -> VividTokens.Dark.recovery
        Tier.AMBER -> VividTokens.Dark.warmingStreak
        Tier.RED -> VividTokens.Dark.error
        null -> null
    }

    fun colorForTime(timeMs: Long): Color? = colorFor(tierFor(timeMs))

    /** Average measured time per (subject, chapter); -1/unknown rows ignored. */
    fun averageTimeByChapter(attempts: List<Pair<Pair<String, String>, Long>>): Map<Pair<String, String>, Long> {
        val grouped = mutableMapOf<Pair<String, String>, MutableList<Long>>()
        attempts.forEach { (key, time) -> if (time >= 0L) grouped.getOrPut(key) { mutableListOf() }.add(time) }
        return grouped.mapValues { (_, values) -> values.average().toLong() }
    }

    fun aggregatedColor(attempts: List<Pair<Pair<String, String>, Long>>, subject: String, chapter: String): Color? =
        averageTimeByChapter(attempts)[subject to chapter]?.let { colorForTime(it) }
}

object WeakChapterNudgeLogic {
    const val MIN_ATTEMPTS = 3
    const val ACCURACY_THRESHOLD = 50

    fun shouldShow(accuracyPercent: Int, attempts: Int): Boolean =
        attempts >= MIN_ATTEMPTS && accuracyPercent < ACCURACY_THRESHOLD

    /** Badge glyph used next to the mission title. */
    const val BADGE = "!"

    fun tooltip(accuracyPercent: Int, attempts: Int): String =
        "Accuracy ${accuracyPercent.coerceIn(0, 100)}% ($attempts attempts)"
}
