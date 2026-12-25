package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONObject

enum class ChapterNudgeKind {
    WATCH_LECTURE_1,
    PRACTICE_PYQ_ERROR_BANK,
    QUICK_REVISION
}

/**
 * 3-state chapter progress stage (v3.3.0.9).
 * Prevents "starting from zero" for students who already watched lectures elsewhere.
 */
enum class ChapterStage(val wire: String, val progressCredit: Float) {
    NOT_STARTED("NOT_STARTED", 0f),
    LECTURES_DONE_PRACTICE_LEFT("LECTURES_DONE_PRACTICE_LEFT", 0.5f),
    REVISED("REVISED", 1f);

    fun next(): ChapterStage = when (this) {
        NOT_STARTED -> LECTURES_DONE_PRACTICE_LEFT
        LECTURES_DONE_PRACTICE_LEFT -> REVISED
        REVISED -> NOT_STARTED
    }

    /** True when "watch Lecture 1" nudges should be skipped in favor of Practice/PYQs/Revision. */
    fun shouldSkipLectureOneNudge(): Boolean = this != NOT_STARTED

    fun recommendedNudgeKind(): ChapterNudgeKind = when (this) {
        NOT_STARTED -> ChapterNudgeKind.WATCH_LECTURE_1
        LECTURES_DONE_PRACTICE_LEFT -> ChapterNudgeKind.PRACTICE_PYQ_ERROR_BANK
        REVISED -> ChapterNudgeKind.QUICK_REVISION
    }

    companion object {
        fun fromWire(raw: String?): ChapterStage {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull { it.wire.equals(clean, ignoreCase = true) } ?: NOT_STARTED
        }
    }
}

object ChapterStageLogic {
    const val PREFS_NAME = "lockedin_chapter_stages"
    const val KEY_STAGES_JSON = "chapter_stages_json"

    /** Weighted progress in [0f, 1f] where LECTURES_DONE_PRACTICE_LEFT earns 0.5 credit. */
    fun computeWeightedProgress(stages: Collection<ChapterStage>): Float {
        if (stages.isEmpty()) return 0f
        return (stages.sumOf { it.progressCredit.toDouble() } / stages.size).toFloat().coerceIn(0f, 1f)
    }

    fun serializeMap(stages: Map<String, ChapterStage>): String {
        val obj = JSONObject()
        stages.forEach { (id, stage) ->
            if (id.isNotBlank() && stage != ChapterStage.NOT_STARTED) {
                obj.put(id, stage.wire)
            }
        }
        return obj.toString()
    }

    fun deserializeMap(rawJson: String?): Map<String, ChapterStage> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(rawJson)
            val result = linkedMapOf<String, ChapterStage>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key.isNotBlank()) {
                    result[key] = ChapterStage.fromWire(obj.optString(key, null))
                }
            }
            result
        }.getOrDefault(emptyMap())
    }

    /** Merges chapter stage states into an existing student_context JSON blob safely. */
    fun mergeIntoStudentContextJson(baseJson: String?, stages: Map<String, ChapterStage>): String {
        val root = runCatching {
            if (baseJson.isNullOrBlank()) JSONObject() else JSONObject(baseJson)
        }.getOrDefault(JSONObject())
        val stagesObj = JSONObject()
        stages.forEach { (id, stage) ->
            if (id.isNotBlank() && stage != ChapterStage.NOT_STARTED) {
                stagesObj.put(id, stage.wire)
            }
        }
        root.put("chapterStages", stagesObj)
        return root.toString()
    }

    /** Resolves nudge kind for a chapter ID, defaulting to WATCH_LECTURE_1 when absent. */
    fun nudgeForChapter(stages: Map<String, ChapterStage>, chapterId: String): ChapterNudgeKind =
        (stages[chapterId] ?: ChapterStage.NOT_STARTED).recommendedNudgeKind()

    fun shouldSkipLectureOne(stages: Map<String, ChapterStage>, chapterId: String): Boolean =
        (stages[chapterId] ?: ChapterStage.NOT_STARTED).shouldSkipLectureOneNudge()
}

object ChapterStageStore {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(ChapterStageLogic.PREFS_NAME, Context.MODE_PRIVATE)

    fun getAllStages(context: Context): Map<String, ChapterStage> =
        ChapterStageLogic.deserializeMap(prefs(context).getString(ChapterStageLogic.KEY_STAGES_JSON, null))

    fun getStage(context: Context, chapterId: String): ChapterStage =
        getAllStages(context)[chapterId] ?: ChapterStage.NOT_STARTED

    fun setStage(context: Context, chapterId: String, stage: ChapterStage): Map<String, ChapterStage> {
        val mutable = getAllStages(context).toMutableMap()
        if (stage == ChapterStage.NOT_STARTED) {
            mutable.remove(chapterId)
        } else {
            mutable[chapterId] = stage
        }
        prefs(context).edit()
            .putString(ChapterStageLogic.KEY_STAGES_JSON, ChapterStageLogic.serializeMap(mutable))
            .apply()
        return mutable
    }

    fun cycleStage(context: Context, chapterId: String): ChapterStage {
        val next = getStage(context, chapterId).next()
        setStage(context, chapterId, next)
        return next
    }
}
