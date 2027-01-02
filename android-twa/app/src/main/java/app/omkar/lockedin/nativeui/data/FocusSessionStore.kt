package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists the active focus-session anchor in SharedPreferences so a timer survives
 * process death (swipe-away) and device reboot.
 *
 * The anchor is an [`Anchor`] snapshot capturing the monotonic `elapsedRealtime` at which
 * the session started (or was last paused), the remaining time, the mode, subject, power-break
 * state and accumulated counters. Serialization is split into a pure, Android-free
 * [`anchorToMap`]/[`mapToAnchor`] pair (unit-testable offline) and thin [`toJson`]/[`fromJson`]
 * wrappers that write/read `SharedPreferences`.
 *
 * Both [FocusViewModel] and [StudyHistoryStore] use `lockedin_native_prefs`, so the session
 * anchor shares the same preferences file as streak / today-minutes state.
 */
object FocusSessionStore {
    private const val PREFS_NAME = "lockedin_native_prefs"
    private const val KEY_SESSION_ANCHOR = "focus_session_anchor"

    /**
     * Serialized snapshot of everything needed to rebuild an in-progress focus session after
     * the process is killed. All times are wall-clock or elapsed-realtime milliseconds.
     */
    data class Anchor(
        val mode: String = "Pomodoro",
        val totalDurationMs: Long = 25 * 60 * 1000L,
        val remainingMs: Long = 25 * 60 * 1000L,
        val elapsedMs: Long = 0L,
        val isRunning: Boolean = false,
        val isPaused: Boolean = false,
        val isPowerBreak: Boolean = false,
        val subjectTag: String = "",
        val anchorElapsedRealtimeMs: Long = 0L,
        val anchorWallMs: Long = System.currentTimeMillis(),
        val sessionAccumulatedMs: Long = 0L,
        val phoneDownAccumulatedMs: Long = 0L,
        val powerBreakRemainingMs: Long = 0L,
        val powerBreakDurationMinutes: Int = 10,
        val customBreakMinutes: Int = 10,
        val breaksPerSessionLimit: Int = 0,
        val breaksUsedThisSession: Int = 0,
        val lastCompletedSubjectTag: String = "",
        val powerBreakAnchorElapsedMs: Long = 0L,
        val questionLapAccumulatedMs: Long = 0L,
        val questionLapCuedForCurrentLap: Boolean = false,
        val sessionQuestionsSolved: Int = 0,
        val sessionMistakeNotes: List<String> = emptyList(),
        val strictLockActive: Boolean = false,
        val strictDeadlineElapsedMs: Long = 0L,
        val isLectureSession: Boolean = false,
        val lectureCheckpointsCount: Int = 0,
        val lastLectureCheckpointPrompt: String = ""
    ) {
        /** True when there's a session worth resuming (running, paused, or on a break). */
        val isResumable: Boolean get() = isRunning || isPaused || isPowerBreak
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Pure: serialize [anchor] to a flat map. No Android/JSON dependencies — testable offline. */
    fun anchorToMap(anchor: Anchor): Map<String, Any?> {
        return linkedMapOf(
            "mode" to anchor.mode,
            "totalDurationMs" to anchor.totalDurationMs,
            "remainingMs" to anchor.remainingMs,
            "elapsedMs" to anchor.elapsedMs,
            "isRunning" to anchor.isRunning,
            "isPaused" to anchor.isPaused,
            "isPowerBreak" to anchor.isPowerBreak,
            "subjectTag" to anchor.subjectTag,
            "anchorElapsedRealtimeMs" to anchor.anchorElapsedRealtimeMs,
            "anchorWallMs" to anchor.anchorWallMs,
            "sessionAccumulatedMs" to anchor.sessionAccumulatedMs,
            "phoneDownAccumulatedMs" to anchor.phoneDownAccumulatedMs,
            "powerBreakRemainingMs" to anchor.powerBreakRemainingMs,
            "powerBreakDurationMinutes" to anchor.powerBreakDurationMinutes,
            "customBreakMinutes" to anchor.customBreakMinutes,
            "breaksPerSessionLimit" to anchor.breaksPerSessionLimit,
            "breaksUsedThisSession" to anchor.breaksUsedThisSession,
            "lastCompletedSubjectTag" to anchor.lastCompletedSubjectTag,
            "powerBreakAnchorElapsedMs" to anchor.powerBreakAnchorElapsedMs,
            "questionLapAccumulatedMs" to anchor.questionLapAccumulatedMs,
            "questionLapCuedForCurrentLap" to anchor.questionLapCuedForCurrentLap,
            "sessionQuestionsSolved" to anchor.sessionQuestionsSolved,
            "sessionMistakeNotes" to anchor.sessionMistakeNotes,
            "strictLockActive" to anchor.strictLockActive,
            "strictDeadlineElapsedMs" to anchor.strictDeadlineElapsedMs,
            "isLectureSession" to anchor.isLectureSession,
            "lectureCheckpointsCount" to anchor.lectureCheckpointsCount,
            "lastLectureCheckpointPrompt" to anchor.lastLectureCheckpointPrompt
        )
    }

    /** Pure: parse a flat map into an [Anchor]. Returns null for empty/unreadable input. */
    fun mapToAnchor(map: Map<String, *>): Anchor? {
        if (map.isEmpty()) return null
        return try {
            Anchor(
                mode = map["mode"]?.toString() ?: "Pomodoro",
                totalDurationMs = toLong(map["totalDurationMs"], 25 * 60 * 1000L),
                remainingMs = toLong(map["remainingMs"], 25 * 60 * 1000L),
                elapsedMs = toLong(map["elapsedMs"], 0L),
                isRunning = toBoolean(map["isRunning"], false),
                isPaused = toBoolean(map["isPaused"], false),
                isPowerBreak = toBoolean(map["isPowerBreak"], false),
                subjectTag = map["subjectTag"]?.toString() ?: "",
                anchorElapsedRealtimeMs = toLong(map["anchorElapsedRealtimeMs"], 0L),
                anchorWallMs = toLong(map["anchorWallMs"], System.currentTimeMillis()),
                sessionAccumulatedMs = toLong(map["sessionAccumulatedMs"], 0L),
                phoneDownAccumulatedMs = toLong(map["phoneDownAccumulatedMs"], 0L),
                powerBreakRemainingMs = toLong(map["powerBreakRemainingMs"], 0L),
                powerBreakDurationMinutes = toInt(map["powerBreakDurationMinutes"], 10),
                customBreakMinutes = toInt(map["customBreakMinutes"], 10).coerceAtLeast(1),
                breaksPerSessionLimit = toInt(map["breaksPerSessionLimit"], 0).coerceAtLeast(0),
                breaksUsedThisSession = toInt(map["breaksUsedThisSession"], 0).coerceAtLeast(0),
                lastCompletedSubjectTag = map["lastCompletedSubjectTag"]?.toString() ?: "",
                powerBreakAnchorElapsedMs = toLong(map["powerBreakAnchorElapsedMs"], 0L),
                questionLapAccumulatedMs = toLong(map["questionLapAccumulatedMs"], 0L),
                questionLapCuedForCurrentLap = toBoolean(map["questionLapCuedForCurrentLap"], false),
                sessionQuestionsSolved = toInt(map["sessionQuestionsSolved"], 0),
                sessionMistakeNotes = (map["sessionMistakeNotes"] as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty(),
                strictLockActive = toBoolean(map["strictLockActive"], false),
                strictDeadlineElapsedMs = toLong(map["strictDeadlineElapsedMs"], 0L),
                isLectureSession = toBoolean(map["isLectureSession"], false),
                lectureCheckpointsCount = toInt(map["lectureCheckpointsCount"], 0),
                lastLectureCheckpointPrompt = map["lastLectureCheckpointPrompt"]?.toString() ?: ""
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun toLong(value: Any?, default: Long): Long = when (value) {
        is Long -> value
        is Int -> value.toLong()
        is Double -> value.toLong()
        is Float -> value.toLong()
        is String -> value.toLongOrNull() ?: default
        else -> default
    }

    private fun toInt(value: Any?, default: Int): Int = when (value) {
        is Int -> value
        is Long -> value.toInt()
        is Double -> value.toInt()
        is Float -> value.toInt()
        is String -> value.toIntOrNull() ?: default
        else -> default
    }

    private fun toBoolean(value: Any?, default: Boolean): Boolean = when (value) {
        is Boolean -> value
        is String -> value.toBoolean()
        is Number -> value != 0
        else -> default
    }

    /** Thin wrapper: serialize [anchor] to a JSON string. Uses [`anchorToMap`]. */
    fun toJson(anchor: Anchor): String {
        val obj = JSONObject()
        anchorToMap(anchor).forEach { (k, v) -> when (v) {
            is String -> obj.put(k, v)
            is Long -> obj.put(k, v)
            is Int -> obj.put(k, v)
            is Double -> obj.put(k, v)
            is Float -> obj.put(k, v)
            is Boolean -> obj.put(k, v)
            is List<*> -> {
                val arr = JSONArray()
                v.forEach { item ->
                    when (item) {
                        is String -> arr.put(item)
                        is Number -> arr.put(item.toString())
                        else -> arr.put(item.toString())
                    }
                }
                obj.put(k, arr)
            }
            else -> obj.put(k, v.toString())
        }}
        return obj.toString()
    }

    /** Thin wrapper: parse JSON into an [Anchor]. Returns null for blank or unparseable input. */
    fun fromJson(json: String?): Anchor? {
        if (json.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, Any?>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.opt(k)
            }
            mapToAnchor(map)
        } catch (_: Exception) {
            null
        }
    }

    /** Persist [anchor] to SharedPreferences (synchronous so the anchor survives an immediate kill). */
    fun save(ctx: Context, anchor: Anchor) {
        prefs(ctx).edit().putString(KEY_SESSION_ANCHOR, toJson(anchor)).commit()
    }

    /** Load the saved anchor, or null if none exists. */
    fun load(ctx: Context): Anchor? = fromJson(prefs(ctx).getString(KEY_SESSION_ANCHOR, null))

    /** Drop any saved session anchor (synchronous). Call once the session has ended or been resumed. */
    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY_SESSION_ANCHOR).commit()
    }

    /** True when a saved resumable session exists (useful for boot-recovery UX). */
    fun hasSavedActiveSession(ctx: Context): Boolean {
        val a = load(ctx)
        return a != null && a.isResumable && a.anchorElapsedRealtimeMs > 0L
    }
}
