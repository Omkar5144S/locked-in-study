package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.util.Log
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.home.PhoneDownDetectorLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class LeaderboardPeriod(val firestoreId: String, val label: String) {
    DAILY("daily", "Daily"),
    WEEKLY("weekly", "Weekly")
}

data class LeaderboardEntry(
    val uid: String,
    val displayName: String,
    val initials: String,
    val subjectGoal: String,
    val minutes: Int,
    val points: Int,
    val phoneDownMinutes: Int = 0,
    val streak: Int = 0,
    val isSelf: Boolean = false
)

data class LeaderboardSnapshot(
    val period: LeaderboardPeriod = LeaderboardPeriod.DAILY,
    val entries: List<LeaderboardEntry> = emptyList(),
    val selfRank: Int = 1,
    val selfEntry: LeaderboardEntry? = null,
    val isOffline: Boolean = false
)

/**
 * Pure ranking, period-key, and multiplier math shared by UI and unit tests.
 */
object LeaderboardLogic {
    fun dailyPeriodKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    fun weeklyPeriodKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(Locale.US).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMs
        }
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun calculatePoints(totalMinutes: Int, phoneDownMinutes: Int): Int {
        val safeTotal = totalMinutes.coerceAtLeast(0)
        val safePd = phoneDownMinutes.coerceIn(0, safeTotal)
        val normal = (safeTotal - safePd).coerceAtLeast(0)
        return PhoneDownDetectorLogic.calculatePoints(normal, safePd)
    }

    fun rankEntries(entries: List<LeaderboardEntry>, selfUid: String): Triple<List<LeaderboardEntry>, Int, LeaderboardEntry?> {
        val byUid = linkedMapOf<String, LeaderboardEntry>()
        for (raw in entries) {
            if (raw.uid.isBlank()) continue
            val prev = byUid[raw.uid]
            if (prev == null || raw.points > prev.points || (raw.points == prev.points && raw.minutes > prev.minutes)) {
                byUid[raw.uid] = raw.copy(isSelf = raw.uid == selfUid)
            }
        }
        val sorted = byUid.values.sortedWith(
            compareByDescending<LeaderboardEntry> { it.points }
                .thenByDescending { it.minutes }
                .thenBy { it.displayName.lowercase(Locale.US) }
        )
        val selfIdx = sorted.indexOfFirst { it.uid == selfUid }
        val selfEntry = if (selfIdx >= 0) sorted[selfIdx] else null
        return Triple(sorted, if (selfIdx >= 0) selfIdx + 1 else 1, selfEntry)
    }
}

class LeaderboardRepository(context: Context) {

    companion object {
        private const val PROJECT_ID = "my-study-project-c37cd"
        internal const val WEB_API_KEY = "AIzaSyDFPaC9mEWz5rdjFR6WC7ANx8lwuxk41z0"
        private const val BASE_URL =
            "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"
        internal const val CF_UPDATE_LEADERBOARD_URL =
            "https://asia-south1-$PROJECT_ID.cloudfunctions.net/updateLeaderboardEntry"
        private const val TAG = "LeaderboardRepository"
        private const val PREFS_LB = "lockedin_leaderboard_prefs"

        internal fun pushEntryWithRouting(
            period: LeaderboardPeriod,
            entry: LeaderboardEntry,
            periodKey: String,
            pushViaCallable: () -> Boolean,
            pushDirectFallback: () -> Boolean,
            onFallback: (String) -> Unit = { msg -> Log.i(TAG, msg) }
        ): String {
            val cfOk = try {
                pushViaCallable()
            } catch (_: Exception) {
                false
            }
            if (cfOk) return "cf"
            onFallback("updateLeaderboardEntry CF unavailable for ${period.firestoreId}/${entry.uid} ($periodKey); falling back to direct write")
            pushDirectFallback()
            return "direct_fallback"
        }
    }

    private val appContext = context.applicationContext
    private val lbPrefs = appContext.getSharedPreferences(PREFS_LB, Context.MODE_PRIVATE)
    private val nativePrefs = appContext.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)

    init {
        PresenceAuth.configure(appContext, WEB_API_KEY)
    }

    private fun rollOverIfNeeded() {
        val today = LeaderboardLogic.dailyPeriodKey()
        val week = LeaderboardLogic.weeklyPeriodKey()
        val savedDay = lbPrefs.getString("daily_key", "") ?: ""
        val savedWeek = lbPrefs.getString("weekly_key", "") ?: ""
        val ed = lbPrefs.edit()
        var dirty = false
        if (savedDay != today) {
            ed.putString("daily_key", today)
                .putInt("daily_minutes", 0)
                .putInt("daily_points", 0)
                .putInt("daily_phonedown_minutes", 0)
            dirty = true
        }
        if (savedWeek != week) {
            ed.putString("weekly_key", week)
                .putInt("weekly_minutes", 0)
                .putInt("weekly_points", 0)
                .putInt("weekly_phonedown_minutes", 0)
            dirty = true
        }
        if (dirty) ed.apply()
    }

    fun recordFocusSession(totalMinutes: Int, phoneDownMinutes: Int, subjectGoal: String, streak: Int): Int {
        if (totalMinutes <= 0) return 0
        rollOverIfNeeded()
        val earnedPoints = LeaderboardLogic.calculatePoints(totalMinutes, phoneDownMinutes)
        val safePd = phoneDownMinutes.coerceIn(0, totalMinutes)

        val dMin = lbPrefs.getInt("daily_minutes", 0) + totalMinutes
        val dPts = lbPrefs.getInt("daily_points", 0) + earnedPoints
        val dPd = lbPrefs.getInt("daily_phonedown_minutes", 0) + safePd

        val wMin = lbPrefs.getInt("weekly_minutes", 0) + totalMinutes
        val wPts = lbPrefs.getInt("weekly_points", 0) + earnedPoints
        val wPd = lbPrefs.getInt("weekly_phonedown_minutes", 0) + safePd

        val allMin = lbPrefs.getInt("all_minutes", 0) + totalMinutes
        val allPts = lbPrefs.getInt("all_points", 0) + earnedPoints

        lbPrefs.edit()
            .putInt("daily_minutes", dMin)
            .putInt("daily_points", dPts)
            .putInt("daily_phonedown_minutes", dPd)
            .putInt("weekly_minutes", wMin)
            .putInt("weekly_points", wPts)
            .putInt("weekly_phonedown_minutes", wPd)
            .putInt("all_minutes", allMin)
            .putInt("all_points", allPts)
            .putInt("last_streak", streak)
            .putString("last_subject", subjectGoal.ifBlank { "Deep Focus" }.take(60))
            .apply()

        return earnedPoints
    }

    fun getLocalSelfEntry(period: LeaderboardPeriod): LeaderboardEntry {
        rollOverIfNeeded()
        // Firebase's anonymous UID is persisted on device and is also the authenticated
        // Firestore document owner, so guest entries remain writable across app restarts.
        val uid = PresenceAuth.getUid(appContext).ifBlank { PresenceAuth.getOrCreateGuestUid(appContext) }
        val name = nativePrefs.getString(FocusViewModel.KEY_STUDENT_NAME, "Scholar")?.ifBlank { "Scholar" } ?: "Scholar"
        val initials = nativePrefs.getString(FocusViewModel.KEY_STUDENT_INITIALS, "OM")?.ifBlank { "OM" } ?: "OM"
        val subj = (nativePrefs.getString(FocusViewModel.KEY_SUBJECT_TAG, "") ?: "")
            .ifBlank { lbPrefs.getString("last_subject", "Deep Focus") ?: "Deep Focus" }
        val streak = lbPrefs.getInt("last_streak", nativePrefs.getInt(FocusViewModel.KEY_STREAK_DAYS, 1))
        return if (period == LeaderboardPeriod.WEEKLY) {
            LeaderboardEntry(
                uid = uid,
                displayName = name,
                initials = initials,
                subjectGoal = subj,
                minutes = lbPrefs.getInt("weekly_minutes", 0),
                points = lbPrefs.getInt("weekly_points", 0),
                phoneDownMinutes = lbPrefs.getInt("weekly_phonedown_minutes", 0),
                streak = streak,
                isSelf = true
            )
        } else {
            LeaderboardEntry(
                uid = uid,
                displayName = name,
                initials = initials,
                subjectGoal = subj,
                minutes = lbPrefs.getInt("daily_minutes", 0),
                points = lbPrefs.getInt("daily_points", 0),
                phoneDownMinutes = lbPrefs.getInt("daily_phonedown_minutes", 0),
                streak = streak,
                isSelf = true
            )
        }
    }

    suspend fun syncAndFetch(period: LeaderboardPeriod): LeaderboardSnapshot = withContext(Dispatchers.IO) {
        rollOverIfNeeded()
        val token = PresenceAuth.getIdToken(appContext)
        val uid = PresenceAuth.getUid(appContext).ifBlank { PresenceAuth.getOrCreateGuestUid(appContext) }
        val selfDaily = getLocalSelfEntry(LeaderboardPeriod.DAILY)
        val selfWeekly = getLocalSelfEntry(LeaderboardPeriod.WEEKLY)

        if (!token.isNullOrBlank()) {
            pushEntry(LeaderboardPeriod.DAILY, selfDaily, LeaderboardLogic.dailyPeriodKey(), token)
            pushEntry(LeaderboardPeriod.WEEKLY, selfWeekly, LeaderboardLogic.weeklyPeriodKey(), token)
        }

        val selfCurrent = if (period == LeaderboardPeriod.WEEKLY) selfWeekly else selfDaily
        val periodKey = if (period == LeaderboardPeriod.WEEKLY) {
            LeaderboardLogic.weeklyPeriodKey()
        } else {
            LeaderboardLogic.dailyPeriodKey()
        }

        val remote = if (!token.isNullOrBlank()) fetchEntries(period, periodKey, token) else null
        val combined = if (remote != null) remote + selfCurrent else listOf(selfCurrent)
        val (ranked, rank, selfRanked) = LeaderboardLogic.rankEntries(combined, uid)
        LeaderboardSnapshot(
            period = period,
            entries = ranked,
            selfRank = rank,
            selfEntry = selfRanked ?: selfCurrent,
            isOffline = remote == null
        )
    }

    private fun pushEntry(period: LeaderboardPeriod, entry: LeaderboardEntry, periodKey: String, token: String) {
        pushEntryWithRouting(
            period = period,
            entry = entry,
            periodKey = periodKey,
            pushViaCallable = { pushEntryViaCallable(period, entry, periodKey, token) },
            pushDirectFallback = { pushEntryDirect(period, entry, periodKey, token) }
        )
    }

    private fun pushEntryViaCallable(period: LeaderboardPeriod, entry: LeaderboardEntry, periodKey: String, token: String): Boolean {
        val data = JSONObject().apply {
            put("entryType", period.firestoreId)
            put("periodKey", periodKey)
            put("displayName", entry.displayName.take(50).ifBlank { "Scholar" })
            put("initials", entry.initials.take(4).ifBlank { "ST" })
            put("subjectGoal", entry.subjectGoal.take(100))
            put("streak", entry.streak)
        }
        val payload = JSONObject().put("data", data).toString()
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(CF_UPDATE_LEADERBOARD_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                val bytes = payload.toByteArray(StandardCharsets.UTF_8)
                setFixedLengthStreamingMode(bytes.size)
                outputStream.use { it.write(bytes) }
            }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun pushEntryDirect(period: LeaderboardPeriod, entry: LeaderboardEntry, periodKey: String, token: String): Boolean {
        val nowIso = isoNow()
        val fields = JSONObject().apply {
            put("uid", str(entry.uid))
            put("displayName", str(entry.displayName.take(50).ifBlank { "Scholar" }))
            put("initials", str(entry.initials.take(4).ifBlank { "ST" }))
            put("subjectGoal", str(entry.subjectGoal.take(100)))
            put("minutes", intVal(entry.minutes))
            put("points", intVal(entry.points))
            put("phoneDownMinutes", intVal(entry.phoneDownMinutes))
            put("streak", intVal(entry.streak))
            put("periodKey", str(periodKey))
            put("updatedAt", JSONObject().put("timestampValue", nowIso))
        }
        val url = "$BASE_URL/leaderboard/${period.firestoreId}/entries/${urlEncode(entry.uid)}"
        return request("PATCH", url, JSONObject().put("fields", fields).toString(), token) != null
    }

    private fun fetchEntries(period: LeaderboardPeriod, expectedPeriodKey: String, token: String): List<LeaderboardEntry>? {
        val url = "$BASE_URL/leaderboard/${period.firestoreId}/entries?orderBy=${urlEncode("points desc")}&pageSize=50"
        val res = request("GET", url, null, token) ?: return null
        val docs = res.optJSONArray("documents") ?: return emptyList()
        val out = mutableListOf<LeaderboardEntry>()
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            val fields = doc.optJSONObject("fields") ?: continue
            val periodKey = readStr(fields, "periodKey")
            if (periodKey.isNotBlank() && periodKey != expectedPeriodKey) continue
            val uid = readStr(fields, "uid").ifBlank { doc.optString("name", "").substringAfterLast('/') }
            if (uid.isBlank()) continue
            out += LeaderboardEntry(
                uid = uid,
                displayName = readStr(fields, "displayName").ifBlank { "Scholar" },
                initials = readStr(fields, "initials").ifBlank { "ST" },
                subjectGoal = readStr(fields, "subjectGoal").ifBlank { "Deep Focus" },
                minutes = readInt(fields, "minutes"),
                points = readInt(fields, "points"),
                phoneDownMinutes = readInt(fields, "phoneDownMinutes"),
                streak = readInt(fields, "streak")
            )
        }
        return out
    }

    private fun request(method: String, urlString: String, body: String?, token: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            val sep = if (urlString.contains('?')) '&' else '?'
            val finalUrl = "$urlString${sep}key=${urlEncode(WEB_API_KEY)}"
            conn = (URL(finalUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    val bytes = body.toByteArray(StandardCharsets.UTF_8)
                    setFixedLengthStreamingMode(bytes.size)
                    val os: OutputStream = outputStream
                    os.write(bytes)
                    os.close()
                }
            }
            if (conn.responseCode !in 200..299) return null
            val bos = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            val input = conn.inputStream
            var n: Int
            while (input.read(buf).also { n = it } != -1) {
                bos.write(buf, 0, n)
            }
            input.close()
            val txt = bos.toString("UTF-8")
            if (txt.isBlank()) JSONObject() else JSONObject(txt)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun readStr(fields: JSONObject, key: String): String =
        fields.optJSONObject(key)?.optString("stringValue", "").orEmpty()

    private fun readInt(fields: JSONObject, key: String): Int =
        fields.optJSONObject(key)?.optString("integerValue", "")?.toIntOrNull() ?: 0

    private fun str(v: String) = JSONObject().put("stringValue", v)
    private fun intVal(v: Int) = JSONObject().put("integerValue", v.toString())
    private fun urlEncode(v: String): String = URLEncoder.encode(v, "UTF-8")
    private fun isoNow(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date())
}
