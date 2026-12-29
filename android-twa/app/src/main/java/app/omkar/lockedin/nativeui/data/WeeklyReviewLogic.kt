package app.omkar.lockedin.nativeui.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FeedbackEntry(
    val uid: String,
    val rating: Int,
    val comment: String,
    val createdAtMs: Long,
    val appVersion: String = "",
    val platform: String = "android"
)

/**
 * T1: Pure schedule + validation + offline queue logic for the weekly review prompt.
 * Shown at most once per week: on Sunday, or on the first app open >= 7 days after last prompt.
 */
object WeeklyReviewLogic {
    const val MAX_COMMENT_CHARS = 300
    const val MAX_QUEUE_SIZE = 10
    const val WEEK_MS = 7L * 24L * 60L * 60L * 1000L
    const val KEY_LAST_PROMPT_AT_MS = "weekly_review_last_prompt_at_ms"
    const val KEY_LAST_REVIEW_AT_MS = "weekly_review_last_at_ms"
    const val KEY_FEEDBACK_QUEUE = "feedback_queue"

    fun dateKey(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().toString()

    fun shownKey(dateKey: String): String = "weekly_review_last_$dateKey"

    fun submittedKey(dateKey: String): String = "weekly_review_submitted_$dateKey"

    fun shouldShow(
        nowMs: Long,
        alreadyShownToday: Boolean,
        lastPromptAtMs: Long,
        lastReviewAtMs: Long = 0L,
        zone: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (alreadyShownToday) return false
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        if (today.dayOfWeek == DayOfWeek.SUNDAY) return true
        val lastRelevant = maxOf(lastPromptAtMs, lastReviewAtMs)
        if (lastRelevant <= 0L) return true
        return nowMs - lastRelevant >= WEEK_MS
    }

    fun sanitizeComment(comment: String): String =
        comment.trim().take(MAX_COMMENT_CHARS)

    fun isValidSubmission(rating: Int, comment: String): Boolean =
        rating in 1..5 && comment.trim().length <= MAX_COMMENT_CHARS

    fun enqueue(queueJson: String?, entry: FeedbackEntry): String {
        val current = peekAll(queueJson).toMutableList()
        val sanitized = entry.copy(comment = sanitizeComment(entry.comment), rating = entry.rating.coerceIn(1, 5))
        // Deduplicate exact same payload (uid, rating, comment, createdAtMs).
        val exists = current.any {
            it.uid == sanitized.uid &&
                it.rating == sanitized.rating &&
                it.comment == sanitized.comment &&
                it.createdAtMs == sanitized.createdAtMs
        }
        if (!exists) {
            current.add(sanitized)
        }
        val capped = if (current.size > MAX_QUEUE_SIZE) {
            current.subList(current.size - MAX_QUEUE_SIZE, current.size)
        } else {
            current
        }
        val arr = JSONArray()
        for (item in capped) {
            arr.put(
                JSONObject()
                    .put("uid", item.uid)
                    .put("rating", item.rating.coerceIn(1, 5))
                    .put("comment", sanitizeComment(item.comment))
                    .put("createdAtMs", item.createdAtMs)
                    .put("appVersion", item.appVersion)
                    .put("platform", item.platform)
            )
        }
        return arr.toString()
    }

    fun peekAll(queueJson: String?): List<FeedbackEntry> {
        val arr = runCatching { JSONArray(queueJson.orEmpty().ifBlank { "[]" }) }.getOrElse { return emptyList() }
        val out = mutableListOf<FeedbackEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                FeedbackEntry(
                    uid = obj.optString("uid", ""),
                    rating = obj.optInt("rating", 0),
                    comment = obj.optString("comment", ""),
                    createdAtMs = obj.optLong("createdAtMs", 0L),
                    appVersion = obj.optString("appVersion", ""),
                    platform = obj.optString("platform", "android")
                )
            )
        }
        return out
    }

    fun removeFirst(queueJson: String?): String {
        val arr = runCatching { JSONArray(queueJson.orEmpty().ifBlank { "[]" }) }.getOrElse { return "[]" }
        if (arr.length() == 0) return "[]"
        val next = JSONArray()
        for (i in 1 until arr.length()) next.put(arr.get(i))
        return next.toString()
    }

    fun todayKeyFromMillis(nowMs: Long): String = dateKey(nowMs)

    fun isSunday(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().dayOfWeek == DayOfWeek.SUNDAY

    fun nextPromptDate(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().plusDays(7)
}
