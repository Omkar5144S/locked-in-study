package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import androidx.core.content.edit

/**
 * Local offline-first persistence for Study Pods 2.0:
 * - Joined/created pods cache (survives offline & Firestore quota caps)
 * - Local check-ins cache per pod
 * - Low-bandwidth text-only mode preference
 * - Blocked UIDs/peerIds & report audit log (privacy + safety)
 */
object PodStore {
    private const val PREFS = "lockedin_study_pods_v2"
    private const val KEY_PODS_JSON = "pods_json"
    private const val KEY_CHECKINS_JSON = "checkins_json"
    private const val KEY_BLOCKED_UIDS = "blocked_uids"
    private const val KEY_LOW_BANDWIDTH = "low_bandwidth_mode"
    private const val KEY_REPORTED_IDS = "reported_ids"
    private const val KEY_POD_GOALS_JSON = "pod_weekly_goals_json"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isLowBandwidthMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOW_BANDWIDTH, false)

    fun setLowBandwidthMode(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_LOW_BANDWIDTH, enabled) }
    }

    /** P3a: Optional owner-set weekly goal (minutes) per podId; 0 = no goal shown. */
    fun getWeeklyGoalMinutes(context: Context, podId: String): Int {
        val raw = prefs(context).getString(KEY_POD_GOALS_JSON, null) ?: return 0
        return runCatching { JSONObject(raw).optInt(podId, 0).coerceAtLeast(0) }.getOrDefault(0)
    }

    fun setWeeklyGoalMinutes(context: Context, podId: String, minutes: Int) {
        val cleanId = podId.trim()
        if (cleanId.isEmpty()) return
        val root = runCatching {
            JSONObject(prefs(context).getString(KEY_POD_GOALS_JSON, "{}") ?: "{}")
        }.getOrDefault(JSONObject())
        root.put(cleanId, minutes.coerceAtLeast(0))
        prefs(context).edit { putString(KEY_POD_GOALS_JSON, root.toString()) }
    }

    fun getBlockedUids(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_BLOCKED_UIDS, emptySet())?.toSet() ?: emptySet()

    fun blockUid(context: Context, uid: String) {
        val clean = uid.trim()
        if (clean.isEmpty()) return
        val next = getBlockedUids(context) + clean
        prefs(context).edit { putStringSet(KEY_BLOCKED_UIDS, next) }
    }

    fun unblockUid(context: Context, uid: String) {
        val next = getBlockedUids(context) - uid.trim()
        prefs(context).edit { putStringSet(KEY_BLOCKED_UIDS, next) }
    }

    fun recordReportedId(context: Context, targetId: String) {
        val clean = targetId.trim()
        if (clean.isEmpty()) return
        val current = prefs(context).getStringSet(KEY_REPORTED_IDS, emptySet())?.toSet() ?: emptySet()
        prefs(context).edit { putStringSet(KEY_REPORTED_IDS, current + clean) }
    }

    @Synchronized
    fun getSavedPods(context: Context): List<StudyPod> {
        val raw = prefs(context).getString(KEY_PODS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("podId").trim()
                    val name = o.optString("name").trim()
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(
                            StudyPod(
                                podId = id,
                                name = name,
                                examGoal = o.optString("examGoal", "JEE Main"),
                                weeklyTargetMinutes = o.optInt("weeklyTargetMinutes", 900),
                                scheduleText = o.optString("scheduleText", "Daily 7:00 PM • 50/10"),
                                isPrivate = o.optBoolean("isPrivate", true),
                                lowBandwidthMode = o.optBoolean("lowBandwidthMode", false),
                                memberCount = o.optInt("memberCount", 1),
                                hostUid = o.optString("hostUid", ""),
                                createdAtMs = o.optLong("createdAtMs", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun savePod(context: Context, pod: StudyPod) {
        val list = getSavedPods(context).filterNot { it.podId == pod.podId }.toMutableList()
        list.add(0, pod)
        val arr = JSONArray()
        list.take(20).forEach { p ->
            arr.put(
                JSONObject()
                    .put("podId", p.podId)
                    .put("name", p.name)
                    .put("examGoal", p.examGoal)
                    .put("weeklyTargetMinutes", p.weeklyTargetMinutes)
                    .put("scheduleText", p.scheduleText)
                    .put("isPrivate", p.isPrivate)
                    .put("lowBandwidthMode", p.lowBandwidthMode)
                    .put("memberCount", p.memberCount)
                    .put("hostUid", p.hostUid)
                    .put("createdAtMs", p.createdAtMs)
            )
        }
        prefs(context).edit().putString(KEY_PODS_JSON, arr.toString()).apply()
    }

    @Synchronized
    fun removePod(context: Context, podId: String) {
        val list = getSavedPods(context).filterNot { it.podId == podId }
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("podId", p.podId)
                    .put("name", p.name)
                    .put("examGoal", p.examGoal)
                    .put("weeklyTargetMinutes", p.weeklyTargetMinutes)
                    .put("scheduleText", p.scheduleText)
                    .put("isPrivate", p.isPrivate)
                    .put("lowBandwidthMode", p.lowBandwidthMode)
                    .put("memberCount", p.memberCount)
                    .put("hostUid", p.hostUid)
                    .put("createdAtMs", p.createdAtMs)
            )
        }
        prefs(context).edit().putString(KEY_PODS_JSON, arr.toString()).apply()
    }

    @Synchronized
    fun getCheckIns(context: Context, podId: String): List<PodCheckIn> {
        val raw = prefs(context).getString(KEY_CHECKINS_JSON, null) ?: return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray(podId) ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        PodCheckIn(
                            id = o.optString("id"),
                            senderUid = o.optString("senderUid"),
                            senderName = o.optString("senderName"),
                            minutesStudied = o.optInt("minutesStudied"),
                            note = o.optString("note"),
                            dayKey = o.optString("dayKey"),
                            timestampMs = o.optLong("timestampMs")
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun mergeCheckIns(context: Context, podId: String, incoming: List<PodCheckIn>): List<PodCheckIn> {
        val existing = getCheckIns(context, podId)
        val merged = (incoming + existing)
            .distinctBy { it.id.ifBlank { "${it.senderUid}:${it.dayKey}:${it.timestampMs}" } }
            .sortedByDescending { it.timestampMs }
            .take(60)
        val root = runCatching {
            JSONObject(prefs(context).getString(KEY_CHECKINS_JSON, "{}") ?: "{}")
        }.getOrDefault(JSONObject())
        val arr = JSONArray()
        merged.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("senderUid", c.senderUid)
                    .put("senderName", c.senderName)
                    .put("minutesStudied", c.minutesStudied)
                    .put("note", c.note)
                    .put("dayKey", c.dayKey)
                    .put("timestampMs", c.timestampMs)
            )
        }
        root.put(podId, arr)
        prefs(context).edit().putString(KEY_CHECKINS_JSON, root.toString()).apply()
        return merged
    }
}
