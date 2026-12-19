package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class MistakeErrorClass(val label: String) {
    CONCEPT("Concept"),
    ALGEBRA("Algebra"),
    UNITS("Units"),
    MISREAD("Misread"),
    TIME_PRESSURE("Time Pressure"),
    // Milestone C9 "Why wrong?" additions.
    FORGOT_FORMULA("Forgot Formula"),
    SILLY_MISTAKE("Silly Mistake");

    companion object {
        fun fromTag(raw: String?): MistakeErrorClass {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull {
                it.label.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
            } ?: CONCEPT
        }
    }
}

enum class TimelineBucketKind {
    EMPTY,
    STUDY,
    POWER_BREAK
}

data class TimelineBucket(
    val slotIndex: Int,
    val kind: TimelineBucketKind,
    val subject: String = "",
    val minutes: Int = 0,
    val mode: String = ""
) {
    val timeRangeLabel: String
        get() {
            val startMin = slotIndex.coerceIn(0, 143) * 10
            val endMin = startMin + 10
            return String.format(
                Locale.US,
                "%02d:%02d–%02d:%02d",
                startMin / 60,
                startMin % 60,
                (endMin / 60) % 24,
                endMin % 60
            )
        }
}

data class SubjectVisualToken(
    val colorHex: Long,
    val shapeLabel: String,
    val symbol: String
)

data class LectureCheckpoint(
    val id: String,
    val dateKey: String,
    val subject: String,
    val elapsedLabel: String,
    val prompt: String,
    val timestampMs: Long
)

data class StudySessionRecord(
    val id: String,
    val dateKey: String,
    val minutes: Int,
    val subject: String,
    val mode: String,
    val timestampMs: Long,
    val questionsSolved: Int = 0,
    val mistakeNotes: List<String> = emptyList()
)

data class DayStudySummary(
    val dateKey: String,
    val totalMinutes: Int,
    val sessions: List<StudySessionRecord>,
    val subjectMinutes: Map<String, Int>
)

data class FlaggedMistakeEntry(
    val dateKey: String,
    val subject: String,
    val note: String,
    val timestampMs: Long = 0L,
    val isResolved: Boolean = false,
    val errorClass: MistakeErrorClass = MistakeErrorClass.CONCEPT,
    val photoPath: String? = null,
    val audioPath: String? = null
) {
    val key: String
        get() = StudyHistoryStore.mistakeEntryKey(dateKey, timestampMs, note)
}

data class MistakeMediaAttachment(
    val photoPath: String? = null,
    val audioPath: String? = null
)

data class MistakeLogSummary(
    val mistakes: List<FlaggedMistakeEntry>,
    val avgSecondsPerQuestion: Int?,
    val totalQuestions: Int,
    val totalMinutes: Int
)

data class StudyAnalytics(
    val todayMinutes: Int,
    val weekMinutes: Int,
    val todayBySubject: Map<String, Int>,
    val todayByIntent: Map<String, Int>,
    val lastSevenDays: List<Pair<String, Int>>
)

/**
 * Persists daily focus minutes, session logs, and streak calculations in SharedPreferences
 * so FocusViewModel and CalendarViewModel stay synchronized.
 */
object StudyHistoryStore {
    const val PREFS_NAME = "lockedin_native_prefs"
    const val KEY_STREAK_DAYS = "streak_days"
    const val KEY_LAST_STREAK_DATE = "last_streak_date"
    const val KEY_TODAY_MINUTES = "today_focus_minutes"
    const val KEY_TODAY_DATE = "today_date"
    // internal: AccountSyncManager reads/writes these blobs for multi-device account sync.
    internal const val KEY_DAILY_MINUTES_JSON = "daily_focus_minutes_json"
    internal const val KEY_SESSIONS_JSON = "study_sessions_json"
    internal const val KEY_BREAK_SESSIONS_JSON = "power_break_sessions_json"
    internal const val KEY_LECTURE_CHECKPOINTS_JSON = "lecture_checkpoints_json"
    internal const val KEY_RESOLVED_MISTAKES = "resolved_mistakes_v1"
    private const val KEY_MISTAKE_MEDIA_JSON = "mistake_media_v1"
    private const val KEY_RECOVERED_DATES = "streak_recovered_dates_v1"
    private const val KEY_LAST_RECOVERY_MONTH = "streak_last_recovery_month_v1"
    private const val KEY_DISMISSED_RECOVERY_DATE = "streak_dismissed_recovery_date_v1"
    private const val KEY_LAST_APP_OPENED_DATE = "retention_last_app_opened_date_v1"
    private const val KEY_LAST_DAILY_NOTIFIED_DATE = "retention_last_daily_notified_date_v1"
    private const val KEY_WEEKLY_REPORT_NOTIF_ENABLED = "retention_weekly_report_notif_enabled_v1"
    private const val KEY_PLANNED_CHAPTERS_TODAY = "retention_planned_chapters_today_v1"
    private const val KEY_PLANNED_CHAPTERS_DATE = "retention_planned_chapters_date_v1"

    const val TIMELINE_BUCKET_COUNT = 144
    const val TIMELINE_BUCKET_MINUTES = 10

    fun parseMistakeErrorClass(note: String): Pair<MistakeErrorClass, String> {
        val trimmed = note.trim()
        val match = Regex("^\\[([^\\]]+)]\\s*(.+)$").find(trimmed)
        return if (match != null) {
            MistakeErrorClass.fromTag(match.groupValues[1]) to match.groupValues[2].trim()
        } else {
            MistakeErrorClass.CONCEPT to trimmed
        }
    }

    fun formatMistakeWithClass(errorClass: MistakeErrorClass, note: String): String {
        val clean = note.trim()
        return if (clean.startsWith("[")) clean else "[${errorClass.label}] $clean"
    }

    private val DISTINCT_SUBJECT_COLORS = longArrayOf(
        0xFF06B6D4L, // cyan
        0xFFEC4899L, // pink
        0xFFA855F7L, // purple
        0xFFF97316L, // orange
        0xFFF43F5EL, // rose
        0xFF84CCL, // fallback overridden below
    )

    fun isAccidentalShortStopwatch(mode: String, minutes: Int): Boolean =
        mode.contains("stopwatch", ignoreCase = true) && minutes < 2

    fun subjectVisualToken(subject: String): SubjectVisualToken {
        val lower = subject.trim().lowercase(Locale.US)
        return when {
            lower.contains("phys") -> SubjectVisualToken(0xFF6366F1L, "Circle", "●")
            lower.contains("chem") -> SubjectVisualToken(0xFF10B981L, "Triangle", "▲")
            lower.contains("math") -> SubjectVisualToken(0xFFF59E0BL, "Square", "■")
            lower.contains("bio") || lower.contains("botan") || lower.contains("zool") ->
                SubjectVisualToken(0xFFEC4899L, "Diamond", "◆")
            lower.contains("informatic") || lower.contains("comp") || lower.contains("cs") || lower.contains("cod") ->
                SubjectVisualToken(0xFF06B6D4L, "Diamond", "◆")
            lower.contains("eng") || lower.contains("hindi") || lower.contains("lang") ->
                SubjectVisualToken(0xFFA855F7L, "Star", "★")
            lower.contains("econ") || lower.contains("account") || lower.contains("bus") ->
                SubjectVisualToken(0xFFF97316L, "Hex", "⬢")
            lower.contains("hist") || lower.contains("pol") || lower.contains("geo") ->
                SubjectVisualToken(0xFFF43F5EL, "Hex", "⬢")
            lower.contains("break") -> SubjectVisualToken(0xFF14B8A6L, "Ring", "◎")
            else -> {
                val palette = longArrayOf(0xFF38BDF8L, 0xFFFB7185L, 0xFFA78BFAL, 0xFF22D3EEL, 0xFF84CC16L, 0xFFE879F9L)
                val color = palette[(lower.hashCode() and 0x7FFFFFFF) % palette.size]
                SubjectVisualToken(color, "Hex", "⬢")
            }
        }
    }

    fun mistakeEntryKey(dateKey: String, timestampMs: Long, note: String): String =
        "${dateKey}|${timestampMs}|${note.trim()}"

    fun getResolvedMistakeKeys(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_RESOLVED_MISTAKES, emptySet())?.toSet() ?: emptySet()

    fun toggleMistakeResolved(ctx: Context, entry: FlaggedMistakeEntry): Boolean {
        val current = getResolvedMistakeKeys(ctx).toMutableSet()
        val k = entry.key
        val nowResolved = if (current.contains(k)) {
            current.remove(k)
            false
        } else {
            current.add(k)
            true
        }
        prefs(ctx).edit().putStringSet(KEY_RESOLVED_MISTAKES, current).apply()
        notifyCloudSync(ctx)
        return nowResolved
    }

    fun getMistakeMediaMap(ctx: Context): Map<String, MistakeMediaAttachment> {
        val raw = prefs(ctx).getString(KEY_MISTAKE_MEDIA_JSON, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, MistakeMediaAttachment>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val item = obj.optJSONObject(k) ?: continue
                val photo = item.optString("photo", "").takeIf { it.isNotBlank() && File(it).exists() }
                val audio = item.optString("audio", "").takeIf { it.isNotBlank() && File(it).exists() }
                if (photo != null || audio != null) {
                    map[k] = MistakeMediaAttachment(photoPath = photo, audioPath = audio)
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun updateMistakeMedia(
        ctx: Context,
        entryKey: String,
        transform: (MistakeMediaAttachment) -> MistakeMediaAttachment
    ) {
        val root = try {
            JSONObject(prefs(ctx).getString(KEY_MISTAKE_MEDIA_JSON, null) ?: "{}")
        } catch (_: Exception) {
            JSONObject()
        }
        val existingObj = root.optJSONObject(entryKey)
        val existing = MistakeMediaAttachment(
            photoPath = existingObj?.optString("photo", "")?.takeIf { it.isNotBlank() },
            audioPath = existingObj?.optString("audio", "")?.takeIf { it.isNotBlank() }
        )
        val updated = transform(existing)
        if (updated.photoPath == null && updated.audioPath == null) {
            root.remove(entryKey)
        } else {
            val nextObj = JSONObject()
            updated.photoPath?.let { nextObj.put("photo", it) }
            updated.audioPath?.let { nextObj.put("audio", it) }
            root.put(entryKey, nextObj)
        }
        prefs(ctx).edit().putString(KEY_MISTAKE_MEDIA_JSON, root.toString()).apply()
    }

    fun setMistakePhoto(ctx: Context, entry: FlaggedMistakeEntry, photoPath: String?) {
        updateMistakeMedia(ctx, entry.key) { it.copy(photoPath = photoPath) }
    }

    fun setMistakeAudio(ctx: Context, entry: FlaggedMistakeEntry, audioPath: String?) {
        updateMistakeMedia(ctx, entry.key) { it.copy(audioPath = audioPath) }
    }

    private fun mistakeMediaDir(ctx: Context): File =
        File(ctx.filesDir, "mistake_media").apply { if (!exists()) mkdirs() }

    fun createMistakeCameraTempUri(ctx: Context): Pair<File, Uri> {
        val tempFile = File(ctx.cacheDir, "mistake_cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", tempFile)
        return tempFile to uri
    }

    fun createMistakeAudioFile(ctx: Context): File =
        File(mistakeMediaDir(ctx), "mistake_voice_${System.currentTimeMillis()}.m4a")

    fun saveCompressedMistakePhoto(ctx: Context, sourceUri: Uri): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return null
            var sampleSize = 1
            val maxEdge = 1280
            while ((srcW / sampleSize) > maxEdge * 2 || (srcH / sampleSize) > maxEdge * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = ctx.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return null

            val longest = maxOf(decoded.width, decoded.height)
            val finalBmp = if (longest > maxEdge) {
                val scale = maxEdge.toFloat() / longest.toFloat()
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val outFile = File(mistakeMediaDir(ctx), "mistake_img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 80, fos)
            }
            finalBmp.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Debounced cloud push after a local study write. No-op for guests, signed-out users and
     * offline devices, so it never blocks the local-first write path.
     */
    private fun notifyCloudSync(ctx: Context) {
        runCatching { AccountSyncManager.requestSync(ctx) }
    }

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun yesterdayKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun getDailyMinutesMap(ctx: Context): Map<String, Int> {
        val raw = prefs(ctx).getString(KEY_DAILY_MINUTES_JSON, null)
        val map = mutableMapOf<String, Int>()
        if (!raw.isNullOrBlank()) {
            try {
                val obj = JSONObject(raw)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val mins = obj.optInt(key, 0)
                    if (mins > 0) map[key] = mins
                }
            } catch (_: Exception) {
            }
        }
        // Ensure today's scalar preference is reflected if present
        val p = prefs(ctx)
        val today = todayKey()
        if (p.getString(KEY_TODAY_DATE, "") == today) {
            val todayMins = p.getInt(KEY_TODAY_MINUTES, 0)
            if (todayMins > (map[today] ?: 0)) {
                map[today] = todayMins
            }
        }
        return map
    }

    fun getTotalFocusMinutes(ctx: Context): Int = getDailyMinutesMap(ctx).values.sum()

    fun getStreakDays(ctx: Context): Int =
        computeCurrentStreak(getDailyMinutesMap(ctx), todayKey(), getRecoveredDates(ctx))

    fun getLastStudyDate(ctx: Context): String {
        val p = prefs(ctx)
        val stored = p.getString(KEY_LAST_STREAK_DATE, "")?.trim().orEmpty()
        if (stored.isNotBlank()) return stored
        val daily = getDailyMinutesMap(ctx)
        return daily.filterValues { it > 0 }.keys.maxOrNull() ?: todayKey()
    }

    /**
     * Pure (unit-testable) daily-minutes adjustment for a cloud progress restore: when the
     * cloud total exceeds the current summed buckets, the difference is added to the bucket
     * keyed by [lastStudyDate]. Never decreases any bucket. Decision: a blank [lastStudyDate]
     * leaves the map unchanged — we do not invent a bucket date (e.g. today) for minutes that
     * were earned on an unknown day.
     */
    internal fun adjustedDailyMinutes(
        current: Map<String, Int>,
        cloudTotal: Int,
        lastStudyDate: String
    ): Map<String, Int> {
        val date = lastStudyDate.trim()
        if (date.isBlank()) return current
        val diff = cloudTotal - current.values.sum()
        if (diff <= 0) return current
        val result = current.toMutableMap()
        result[date] = (result[date] ?: 0) + diff
        return result
    }

    /** Pure merge helpers for [applyProgressSnapshot] (max / later-date semantics). */
    internal fun mergedStreakDays(existing: Int, cloud: Int): Int = maxOf(existing, cloud)

    /** Later of two `yyyy-MM-dd` dates wins (lexicographic == chronological); blank cloud is ignored. */
    internal fun mergedLastStudyDate(existing: String, cloud: String): String {
        val cleanCloud = cloud.trim()
        if (cleanCloud.isBlank()) return existing
        val cleanExisting = existing.trim()
        if (cleanExisting.isBlank()) return cleanCloud
        return maxOf(cleanExisting, cleanCloud)
    }

    /**
     * Applies a restored cloud progress snapshot without ever shrinking local history:
     * `streak_days` = max(existing, cloud), `last_streak_date` = later date, and the daily
     * minutes map is topped up to the cloud total via [adjustedDailyMinutes].
     */
    fun applyProgressSnapshot(
        ctx: Context,
        streakDays: Int,
        totalFocusMinutes: Int,
        lastStudyDate: String
    ) {
        val p = prefs(ctx)
        val adjusted = adjustedDailyMinutes(
            current = getDailyMinutesMap(ctx),
            cloudTotal = totalFocusMinutes.coerceAtLeast(0),
            lastStudyDate = lastStudyDate
        )
        val dailyObj = JSONObject()
        for ((k, v) in adjusted) {
            if (v > 0) dailyObj.put(k, v)
        }
        p.edit()
            .putInt(
                KEY_STREAK_DAYS,
                mergedStreakDays(p.getInt(KEY_STREAK_DAYS, 0).coerceAtLeast(0), streakDays.coerceAtLeast(0))
            )
            .putString(
                KEY_LAST_STREAK_DATE,
                mergedLastStudyDate(p.getString(KEY_LAST_STREAK_DATE, "") ?: "", lastStudyDate)
            )
            .putString(KEY_DAILY_MINUTES_JSON, dailyObj.toString())
            .commit()
    }

    /** Removes all study-history data keys (used by account deletion's local-data tick). */
    fun clearAllHistory(ctx: Context) {
        prefs(ctx).edit()
            .remove(KEY_STREAK_DAYS)
            .remove(KEY_LAST_STREAK_DATE)
            .remove(KEY_TODAY_MINUTES)
            .remove(KEY_TODAY_DATE)
            .remove(KEY_DAILY_MINUTES_JSON)
            .remove(KEY_SESSIONS_JSON)
            .remove(KEY_BREAK_SESSIONS_JSON)
            .remove(KEY_LECTURE_CHECKPOINTS_JSON)
            .remove(KEY_RESOLVED_MISTAKES)
            .remove(KEY_MISTAKE_MEDIA_JSON)
            .remove(KEY_RECOVERED_DATES)
            .remove(KEY_LAST_RECOVERY_MONTH)
            .remove(KEY_DISMISSED_RECOVERY_DATE)
            .commit()
    }

    fun analytics(ctx: Context, today: String = todayKey()): StudyAnalytics {
        val daily = getDailyMinutesMap(ctx)
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply { time = fmt.parse(today) ?: Date() }
        val days = (0..6).map {
            val key = fmt.format(cal.time)
            val mins = daily[key] ?: 0
            cal.add(Calendar.DAY_OF_YEAR, -1)
            key to mins
        }.reversed()
        val sessions = days.flatMap { getSessionsForDate(ctx, it.first) }
            .filterNot { isAccidentalShortStopwatch(it.mode, it.minutes) }
        val subjects = sessions.groupBy { it.subject }.mapValues { (_, rows) -> rows.sumOf { it.minutes } }.toMutableMap()
        val intents = sessions.groupBy { it.mode }.mapValues { (_, rows) -> rows.sumOf { it.minutes } }
        val sessionToday = sessions.filter { it.dateKey == today }.sumOf { it.minutes }
        val remainder = ((daily[today] ?: 0) - sessionToday).coerceAtLeast(0)
        if (remainder > 0) subjects["Other focus"] = (subjects["Other focus"] ?: 0) + remainder
        return StudyAnalytics(
            todayMinutes = daily[today] ?: 0,
            weekMinutes = days.sumOf { it.second },
            todayBySubject = subjects,
            todayByIntent = intents,
            lastSevenDays = days
        )
    }

    private fun parseSessionsForDay(dateKey: String, arr: JSONArray): List<StudySessionRecord> {
        val list = mutableListOf<StudySessionRecord>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val mins = item.optInt("minutes", 0)
            if (mins <= 0) continue
            val notesArr = item.optJSONArray("mistakeNotes")
            val notes = buildList {
                if (notesArr != null) {
                    for (j in 0 until notesArr.length()) {
                        val note = notesArr.optString(j, "").trim()
                        if (note.isNotEmpty()) add(note)
                    }
                }
            }
            list.add(
                StudySessionRecord(
                    id = item.optString("id", "$dateKey-$i"),
                    dateKey = dateKey,
                    minutes = mins,
                    subject = item.optString("subject", "").ifBlank { "General" },
                    mode = item.optString("mode", "Focus"),
                    timestampMs = item.optLong("timestampMs", 0L),
                    questionsSolved = item.optInt("questionsSolved", 0).coerceAtLeast(0),
                    mistakeNotes = notes
                )
            )
        }
        return list.sortedByDescending { it.timestampMs }
    }

    fun getSessionsForDate(ctx: Context, dateKey: String): List<StudySessionRecord> {
        val raw = prefs(ctx).getString(KEY_SESSIONS_JSON, null) ?: return emptyList()
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray(dateKey) ?: return emptyList()
            parseSessionsForDay(dateKey, arr)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getAllSessionsByDate(ctx: Context): Map<String, List<StudySessionRecord>> {
        val raw = prefs(ctx).getString(KEY_SESSIONS_JSON, null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, List<StudySessionRecord>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val arr = root.optJSONArray(dateKey) ?: continue
                val parsed = parseSessionsForDay(dateKey, arr)
                if (parsed.isNotEmpty()) {
                    result[dateKey] = parsed
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    /**
     * Collects every flagged mistake note across all saved focus sessions (optionally filtered by subject)
     * and computes average seconds per question (`questionSessionSeconds / totalQuestions` when
     * `totalQuestions > 0`), restricting the numerator strictly to sessions where `questionsSolved > 0`.
     */
    fun getAllFlaggedMistakes(
        ctx: Context,
        subjectFilter: String? = null
    ): MistakeLogSummary {
        val raw = prefs(ctx).getString(KEY_SESSIONS_JSON, null)
            ?: return MistakeLogSummary(emptyList(), null, 0, 0)
        val normalizedFilter = subjectFilter
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }
        return try {
            val root = JSONObject(raw)
            val allSessions = mutableListOf<StudySessionRecord>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val arr = root.optJSONArray(dateKey) ?: continue
                allSessions.addAll(parseSessionsForDay(dateKey, arr))
            }
            val filtered = if (normalizedFilter == null) {
                allSessions
            } else {
                allSessions.filter { it.subject.equals(normalizedFilter, ignoreCase = true) }
            }
            val totalMinutes = filtered.sumOf { it.minutes }
            val totalQuestions = filtered.sumOf { it.questionsSolved }
            val questionSessionSeconds = filtered
                .filter { it.questionsSolved > 0 }
                .sumOf { it.minutes } * 60
            val avgSecondsPerQuestion = if (totalQuestions > 0) questionSessionSeconds / totalQuestions else null
            val resolvedKeys = getResolvedMistakeKeys(ctx)
            val mediaMap = getMistakeMediaMap(ctx)
            val mistakes = filtered
                .flatMap { session ->
                    session.mistakeNotes.map { note ->
                        val k = mistakeEntryKey(session.dateKey, session.timestampMs, note)
                        val (parsedClass, _) = parseMistakeErrorClass(note)
                        val media = mediaMap[k]
                        FlaggedMistakeEntry(
                            dateKey = session.dateKey,
                            subject = session.subject,
                            note = note,
                            timestampMs = session.timestampMs,
                            isResolved = k in resolvedKeys,
                            errorClass = parsedClass,
                            photoPath = media?.photoPath,
                            audioPath = media?.audioPath
                        )
                    }
                }
                .sortedWith(
                    compareByDescending<FlaggedMistakeEntry> { it.timestampMs }
                        .thenByDescending { it.dateKey }
                )
            MistakeLogSummary(
                mistakes = mistakes,
                avgSecondsPerQuestion = avgSecondsPerQuestion,
                totalQuestions = totalQuestions,
                totalMinutes = totalMinutes
            )
        } catch (_: Exception) {
            MistakeLogSummary(emptyList(), null, 0, 0)
        }
    }

    fun getUnifiedDailyStudyMinutes(ctx: Context, dateKey: String = todayKey()): Int {
        val sessions = getSessionsForDate(ctx, dateKey)
        val dailyMap = getDailyMinutesMap(ctx)
        return maxOf(dailyMap[dateKey] ?: 0, sessions.sumOf { it.minutes })
    }

    fun getDaySummary(ctx: Context, dateKey: String): DayStudySummary {
        val sessions = getSessionsForDate(ctx, dateKey)
        val dailyMap = getDailyMinutesMap(ctx)
        val sessionTotal = sessions.sumOf { it.minutes }
        val total = maxOf(dailyMap[dateKey] ?: 0, sessionTotal)
        val subjectMap = linkedMapOf<String, Int>()
        for (s in sessions) {
            subjectMap[s.subject] = (subjectMap[s.subject] ?: 0) + s.minutes
        }
        if (total > sessionTotal) {
            val remainder = total - sessionTotal
            subjectMap["Focus"] = (subjectMap["Focus"] ?: 0) + remainder
        }
        return DayStudySummary(
            dateKey = dateKey,
            totalMinutes = total,
            sessions = sessions,
            subjectMinutes = subjectMap
        )
    }

    fun recordSession(
        ctx: Context,
        dateKey: String = todayKey(),
        minutes: Int,
        subject: String,
        mode: String,
        questionsSolved: Int = 0,
        mistakeNotes: List<String> = emptyList()
    ): Pair<Int, Int> {
        if (minutes <= 0 || isAccidentalShortStopwatch(mode, minutes)) {
            val p = prefs(ctx)
            return Pair(p.getInt(KEY_TODAY_MINUTES, 0), p.getInt(KEY_STREAK_DAYS, 0))
        }
        val p = prefs(ctx)
        val today = todayKey()
        val cleanSubject = subject.trim().ifBlank { "General" }.take(48)

        // 1. Update daily minutes map
        val dailyMap = getDailyMinutesMap(ctx).toMutableMap()
        val updatedDayMins = (dailyMap[dateKey] ?: 0) + minutes
        dailyMap[dateKey] = updatedDayMins
        val dailyObj = JSONObject()
        for ((k, v) in dailyMap) {
            dailyObj.put(k, v)
        }

        // 2. Append session record
        val sessionsRoot = try {
            val raw = p.getString(KEY_SESSIONS_JSON, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        val dayArr = sessionsRoot.optJSONArray(dateKey) ?: JSONArray()
        val nowMs = System.currentTimeMillis()
        val cleanNotes = mistakeNotes.map { it.trim().take(120) }.filter { it.isNotEmpty() }
        val entry = JSONObject().apply {
            put("id", "${dateKey}_${nowMs}_${dayArr.length()}")
            put("minutes", minutes)
            put("subject", cleanSubject)
            put("mode", mode)
            put("timestampMs", nowMs)
            if (questionsSolved > 0) put("questionsSolved", questionsSolved)
            if (cleanNotes.isNotEmpty()) {
                val arr = JSONArray()
                cleanNotes.forEach { arr.put(it) }
                put("mistakeNotes", arr)
            }
        }
        dayArr.put(entry)
        sessionsRoot.put(dateKey, dayArr)

        // 3. Recalculate streak & today's minutes
        val todayMins = dailyMap[today] ?: 0
        val streak = computeCurrentStreak(dailyMap, today, getRecoveredDates(ctx))

        p.edit()
            .putString(KEY_DAILY_MINUTES_JSON, dailyObj.toString())
            .putString(KEY_SESSIONS_JSON, sessionsRoot.toString())
            .putString(KEY_TODAY_DATE, today)
            .putInt(KEY_TODAY_MINUTES, todayMins)
            .putString(KEY_LAST_STREAK_DATE, if (todayMins > 0) today else p.getString(KEY_LAST_STREAK_DATE, ""))
            .putInt(KEY_STREAK_DAYS, streak)
            .apply()

        notifyCloudSync(ctx)
        return Pair(todayMins, streak)
    }

    /**
     * Logs a standalone notebook lasso mistake into [KEY_SESSIONS_JSON] without altering daily minutes.
     */
    fun logNotebookMistake(
        ctx: Context,
        subject: String,
        errorClass: MistakeErrorClass,
        note: String,
        dateKey: String = todayKey()
    ): FlaggedMistakeEntry {
        val p = prefs(ctx)
        val cleanSubject = subject.trim().ifBlank { "General" }.take(48)
        val formattedNote = formatMistakeWithClass(errorClass, note.trim().ifBlank { "Notebook derivation" }.take(110))
        val nowMs = System.currentTimeMillis()
        val sessionsRoot = try {
            val raw = p.getString(KEY_SESSIONS_JSON, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        val dayArr = sessionsRoot.optJSONArray(dateKey) ?: JSONArray()
        val entry = JSONObject().apply {
            put("id", "${dateKey}_nb_${nowMs}_${dayArr.length()}")
            put("minutes", 0)
            put("subject", cleanSubject)
            put("mode", "Notebook Lasso")
            put("timestampMs", nowMs)
            put("mistakeNotes", JSONArray().apply { put(formattedNote) })
        }
        dayArr.put(entry)
        sessionsRoot.put(dateKey, dayArr)
        p.edit().putString(KEY_SESSIONS_JSON, sessionsRoot.toString()).apply()
        notifyCloudSync(ctx)
        return FlaggedMistakeEntry(
            dateKey = dateKey,
            subject = cleanSubject,
            note = formattedNote,
            timestampMs = nowMs,
            isResolved = false,
            errorClass = errorClass
        )
    }

    /**
     * Milestone C9: rewrites the tag of the most recent flagged mistake for [subject]
     * so a "Why wrong?" chip updates FlaggedMistakeEntry.errorClass. The original note
     * text is preserved; only the `[Class]` prefix changes.
     */
    fun updateLatestMistakeErrorClass(
        ctx: Context,
        subject: String,
        errorClass: MistakeErrorClass
    ): Boolean {
        val p = prefs(ctx)
        val cleanSubject = subject.trim().ifBlank { "General" }.take(48)
        return runCatching {
            val raw = p.getString(KEY_SESSIONS_JSON, null) ?: return false
            val root = JSONObject(raw)
            var bestDateKey: String? = null
            var bestIdx = -1
            var bestTs = Long.MIN_VALUE
            val dateKeys = root.keys()
            while (dateKeys.hasNext()) {
                val dk = dateKeys.next()
                val arr = root.optJSONArray(dk) ?: continue
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val subj = obj.optString("subject")
                    if (!subj.equals(cleanSubject, ignoreCase = true)) continue
                    val notes = obj.optJSONArray("mistakeNotes") ?: continue
                    if (notes.length() == 0) continue
                    val ts = obj.optLong("timestampMs", 0L)
                    if (ts >= bestTs) {
                        bestTs = ts
                        bestDateKey = dk
                        bestIdx = i
                    }
                }
            }
            val dk = bestDateKey ?: return false
            val arr = root.optJSONArray(dk) ?: return false
            val obj = arr.optJSONObject(bestIdx) ?: return false
            val notes = obj.optJSONArray("mistakeNotes") ?: return false
            val lastIdx = notes.length() - 1
            val (_, cleanNote) = parseMistakeErrorClass(notes.optString(lastIdx))
            notes.put(lastIdx, formatMistakeWithClass(errorClass, cleanNote))
            obj.put("mistakeNotes", notes)
            arr.put(bestIdx, obj)
            root.put(dk, arr)
            p.edit().putString(KEY_SESSIONS_JSON, root.toString()).apply()
            notifyCloudSync(ctx)
            true
        }.getOrDefault(false)
    }

    @JvmOverloads
    fun computeCurrentStreak(
        dailyMap: Map<String, Int>,
        today: String = todayKey(),
        recoveredDates: Set<String> = emptySet()
    ): Int = RetentionLogic.computeStreakWithRecovery(dailyMap, recoveredDates, today)

    fun computeLongestStreak(dailyMap: Map<String, Int>): Int {
        val activeDates = dailyMap.filterValues { it > 0 }.keys.sorted()
        if (activeDates.isEmpty()) return 0
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var longest = 1
        var current = 1
        for (i in 1 until activeDates.size) {
            val prev = fmt.parse(activeDates[i - 1])
            val curr = fmt.parse(activeDates[i])
            if (prev != null && curr != null) {
                val diffDays = ((curr.time - prev.time) / (24L * 60L * 60L * 1000L)).toInt()
                if (diffDays == 1) {
                    current++
                    if (current > longest) longest = current
                } else if (diffDays > 1) {
                    current = 1
                }
            }
        }
        return longest
    }

    /**
     * Records a 10-minute Power Break separately from study minutes so focus totals stay pure.
     */
    fun recordPowerBreak(
        ctx: Context,
        minutes: Int,
        subject: String,
        dateKey: String = todayKey()
    ) {
        if (minutes <= 0) return
        val p = prefs(ctx)
        val root = try {
            val raw = p.getString(KEY_BREAK_SESSIONS_JSON, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        val dayArr = root.optJSONArray(dateKey) ?: JSONArray()
        val nowMs = System.currentTimeMillis()
        dayArr.put(JSONObject().apply {
            put("id", "brk_${dateKey}_${nowMs}_${dayArr.length()}")
            put("minutes", minutes.coerceIn(1, 30))
            put("subject", subject.trim().ifBlank { "Power Break" }.take(48))
            put("mode", "Power Break")
            put("timestampMs", nowMs)
        })
        root.put(dateKey, dayArr)
        p.edit().putString(KEY_BREAK_SESSIONS_JSON, root.toString()).apply()
        notifyCloudSync(ctx)
    }

    fun getPowerBreaksForDate(ctx: Context, dateKey: String): List<StudySessionRecord> {
        val raw = prefs(ctx).getString(KEY_BREAK_SESSIONS_JSON, null) ?: return emptyList()
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray(dateKey) ?: return emptyList()
            parseSessionsForDay(dateKey, arr)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordLectureCheckpoint(
        ctx: Context,
        subject: String,
        elapsedLabel: String,
        prompt: String = "What can I derive without replay?",
        dateKey: String = todayKey()
    ): LectureCheckpoint {
        val p = prefs(ctx)
        val nowMs = System.currentTimeMillis()
        val cleanSubject = subject.trim().ifBlank { "Lecture" }.take(48)
        val cleanPrompt = prompt.trim().ifBlank { "What can I derive without replay?" }.take(140)
        val checkpoint = LectureCheckpoint(
            id = "chk_${nowMs}",
            dateKey = dateKey,
            subject = cleanSubject,
            elapsedLabel = elapsedLabel,
            prompt = cleanPrompt,
            timestampMs = nowMs
        )
        val root = try {
            val raw = p.getString(KEY_LECTURE_CHECKPOINTS_JSON, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        val arr = root.optJSONArray(dateKey) ?: JSONArray()
        arr.put(JSONObject().apply {
            put("id", checkpoint.id)
            put("subject", checkpoint.subject)
            put("elapsedLabel", checkpoint.elapsedLabel)
            put("prompt", checkpoint.prompt)
            put("timestampMs", checkpoint.timestampMs)
        })
        root.put(dateKey, arr)
        p.edit().putString(KEY_LECTURE_CHECKPOINTS_JSON, root.toString()).apply()
        notifyCloudSync(ctx)
        return checkpoint
    }

    fun getLectureCheckpointsForDate(ctx: Context, dateKey: String = todayKey()): List<LectureCheckpoint> {
        val raw = prefs(ctx).getString(KEY_LECTURE_CHECKPOINTS_JSON, null) ?: return emptyList()
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray(dateKey) ?: return emptyList()
            parseCheckpointsForDay(dateKey, arr)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getAllLectureCheckpointsByDate(ctx: Context): Map<String, List<LectureCheckpoint>> {
        val raw = prefs(ctx).getString(KEY_LECTURE_CHECKPOINTS_JSON, null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, List<LectureCheckpoint>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateKey = keys.next()
                val arr = root.optJSONArray(dateKey) ?: continue
                val parsed = parseCheckpointsForDay(dateKey, arr)
                if (parsed.isNotEmpty()) {
                    result[dateKey] = parsed
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun parseCheckpointsForDay(dateKey: String, arr: JSONArray): List<LectureCheckpoint> =
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    LectureCheckpoint(
                        id = obj.optString("id", "$dateKey-$i"),
                        dateKey = dateKey,
                        subject = obj.optString("subject", "Lecture"),
                        elapsedLabel = obj.optString("elapsedLabel", "00:00"),
                        prompt = obj.optString("prompt", "What can I derive without replay?"),
                        timestampMs = obj.optLong("timestampMs", 0L)
                    )
                )
            }
        }.sortedByDescending { it.timestampMs }

    /**
     * Builds a YPT-style 144-slot (10-minute bucket) 24-hour timeline for [dateKey],
     * distinguishing Study blocks from 10-Minute Power Breaks.
     */
    fun build24HourTimeline(ctx: Context, dateKey: String = todayKey()): List<TimelineBucket> {
        val buckets = MutableList(TIMELINE_BUCKET_COUNT) { idx ->
            TimelineBucket(slotIndex = idx, kind = TimelineBucketKind.EMPTY)
        }
        val cal = Calendar.getInstance()

        fun paintSessions(records: List<StudySessionRecord>, kind: TimelineBucketKind) {
            for (rec in records) {
                if (rec.timestampMs <= 0L || rec.minutes <= 0) continue
                cal.timeInMillis = rec.timestampMs
                val endMinuteOfDay = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)).coerceIn(0, 1439)
                val startMinuteOfDay = (endMinuteOfDay - rec.minutes).coerceAtLeast(0)
                val startSlot = (startMinuteOfDay / TIMELINE_BUCKET_MINUTES).coerceIn(0, TIMELINE_BUCKET_COUNT - 1)
                val endSlot = (endMinuteOfDay / TIMELINE_BUCKET_MINUTES).coerceIn(startSlot, TIMELINE_BUCKET_COUNT - 1)
                for (slot in startSlot..endSlot) {
                    val existing = buckets[slot]
                    if (existing.kind == TimelineBucketKind.EMPTY || kind == TimelineBucketKind.STUDY) {
                        buckets[slot] = TimelineBucket(
                            slotIndex = slot,
                            kind = kind,
                            subject = rec.subject,
                            minutes = (existing.minutes + TIMELINE_BUCKET_MINUTES).coerceAtMost(rec.minutes.coerceAtLeast(TIMELINE_BUCKET_MINUTES)),
                            mode = rec.mode
                        )
                    }
                }
            }
        }

        paintSessions(getPowerBreaksForDate(ctx, dateKey), TimelineBucketKind.POWER_BREAK)
        paintSessions(getSessionsForDate(ctx, dateKey), TimelineBucketKind.STUDY)
        return buckets
    }

    fun getRecoveredDates(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_RECOVERED_DATES, emptySet())?.toSet() ?: emptySet()

    fun getLastRecoveryMonth(ctx: Context): String? =
        prefs(ctx).getString(KEY_LAST_RECOVERY_MONTH, null)

    fun remainingMonthlyRecoveries(ctx: Context, today: String = todayKey()): Int =
        RetentionLogic.remainingRecoveriesThisMonth(getLastRecoveryMonth(ctx), today)

    fun shouldOfferStreakRecovery(ctx: Context, today: String = todayKey()): Boolean =
        RetentionLogic.shouldOfferStreakRecovery(
            dailyMap = getDailyMinutesMap(ctx),
            recoveredDates = getRecoveredDates(ctx),
            today = today,
            lastRecoveryMonth = getLastRecoveryMonth(ctx),
            dismissedForDate = prefs(ctx).getString(KEY_DISMISSED_RECOVERY_DATE, null)
        )

    fun dismissRecoveryOffer(ctx: Context, missedDate: String = yesterdayKey()) {
        prefs(ctx).edit().putString(KEY_DISMISSED_RECOVERY_DATE, missedDate).apply()
    }

    fun useMonthlyStreakRecovery(ctx: Context, today: String = todayKey()): Boolean {
        val dailyMap = getDailyMinutesMap(ctx)
        val result = RetentionLogic.applyStreakRecovery(
            dailyMap = dailyMap,
            recoveredDates = getRecoveredDates(ctx),
            today = today,
            lastRecoveryMonth = getLastRecoveryMonth(ctx)
        )
        if (!result.applied) return false
        prefs(ctx).edit()
            .putStringSet(KEY_RECOVERED_DATES, result.recoveredDates)
            .putString(KEY_LAST_RECOVERY_MONTH, result.lastRecoveryMonth)
            .putInt(KEY_STREAK_DAYS, result.newStreak)
            .apply()
        return true
    }

    fun weeklyReport(
        ctx: Context,
        streamSubjects: List<String>,
        today: String = todayKey()
    ): WeeklyReport {
        val dailyMap = getDailyMinutesMap(ctx)
        val sessionsByDate = (6 downTo 0).associate { offset ->
            val key = RetentionLogic.addDays(today, -offset)
            key to getSessionsForDate(ctx, key)
        }
        return RetentionLogic.computeWeeklyReport(
            dailyMap = dailyMap,
            sessionsByDate = sessionsByDate,
            streamSubjects = streamSubjects,
            recoveredDates = getRecoveredDates(ctx),
            today = today
        )
    }

    fun recordAppOpened(ctx: Context, today: String = todayKey()) {
        prefs(ctx).edit().putString(KEY_LAST_APP_OPENED_DATE, today).apply()
    }

    fun getLastAppOpenedDate(ctx: Context): String? =
        prefs(ctx).getString(KEY_LAST_APP_OPENED_DATE, null)

    fun getLastDailyNotificationDate(ctx: Context): String? =
        prefs(ctx).getString(KEY_LAST_DAILY_NOTIFIED_DATE, null)

    fun recordDailyNotificationSent(ctx: Context, today: String = todayKey()) {
        prefs(ctx).edit().putString(KEY_LAST_DAILY_NOTIFIED_DATE, today).apply()
    }

    fun isWeeklyReportNotificationEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_WEEKLY_REPORT_NOTIF_ENABLED, true)

    fun setWeeklyReportNotificationEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_WEEKLY_REPORT_NOTIF_ENABLED, enabled).apply()
    }

    fun getPlannedChaptersToday(ctx: Context, today: String = todayKey()): Int {
        val p = prefs(ctx)
        return if (p.getString(KEY_PLANNED_CHAPTERS_DATE, null) == today) {
            p.getInt(KEY_PLANNED_CHAPTERS_TODAY, 0).coerceAtLeast(0)
        } else {
            0
        }
    }

    fun setPlannedChaptersToday(ctx: Context, chapters: Int, today: String = todayKey()) {
        prefs(ctx).edit()
            .putString(KEY_PLANNED_CHAPTERS_DATE, today)
            .putInt(KEY_PLANNED_CHAPTERS_TODAY, chapters.coerceAtLeast(0))
            .apply()
    }

    fun getExamDateKey(ctx: Context): String =
        prefs(ctx).getString("exam_date_key", "") ?: ""

    fun setExamDateKey(ctx: Context, dateKey: String) {
        prefs(ctx).edit().putString("exam_date_key", dateKey.trim()).apply()
    }

    fun getExamLabel(ctx: Context): String =
        prefs(ctx).getString("exam_label", "JEE Main")?.ifBlank { "JEE Main" } ?: "JEE Main"

    fun setExamLabel(ctx: Context, label: String) {
        prefs(ctx).edit().putString("exam_label", label.trim().take(32).ifBlank { "JEE Main" }).apply()
    }
}
