/*
 * Pure-JVM "Today" mission ranking. No Android, Compose, I/O or clock access:
 * every signal is passed in by the caller so ranking is deterministic and
 * unit-testable. Coaching text is optional and never required to produce a
 * mission (BYOK stays off the critical path).
 */
package app.omkar.lockedin.nativeui.data

object DailyMissionEngine {

    enum class MissionType { FOCUS, REVIEW, WEAK_CHAPTER, PYQ_PRACTICE, NOTES_CONTINUITY, REST }

    data class ChapterStrength(
        val chapter: String,
        val subject: String,
        val accuracy: Float
    )

    data class Inputs(
        val minutesToday: Int = 0,
        val streakDays: Int = 0,
        val dueCards: Int = 0,
        val weakChapters: List<ChapterStrength> = emptyList(),
        val subjectRecencyDays: Map<String, Int> = emptyMap(),
        val daysToExam: Int? = null,
        val availableMinutes: Int = DEFAULT_AVAILABLE_MINUTES,
        val recentNoteTitles: List<String> = emptyList(),
        val weakTopicTodayMission: String? = null
    )

    data class Mission(
        val id: String,
        val type: MissionType,
        val title: String,
        val titleHi: String,
        val reason: String,
        val reasonHi: String,
        val estimateMinutes: Int,
        val score: Int,
        val target: String
    )

    const val DEFAULT_AVAILABLE_MINUTES = 60
    const val MAX_MISSIONS = 3
    private const val MIN_MISSION_MINUTES = 3
    private const val EXAM_NEAR_DAYS = 7
    private const val EXAM_MID_DAYS = 30

    /** Deterministic ranked shortlist for "Today", clamped to available time. */
    fun rank(inputs: Inputs): List<Mission> {
        if (inputs.availableMinutes <= 0) return emptyList()

        val candidates = candidates(inputs)
            .sortedWith(compareByDescending<Mission> { it.score }.thenBy { it.id })

        val out = mutableListOf<Mission>()
        var remaining = inputs.availableMinutes
        for (mission in candidates) {
            if (remaining < MIN_MISSION_MINUTES || out.size >= MAX_MISSIONS) break
            val minutes = minOf(mission.estimateMinutes, remaining)
            if (minutes < MIN_MISSION_MINUTES) continue
            out.add(mission.copy(estimateMinutes = minutes))
            remaining -= minutes
        }
        return out
    }

    private fun candidates(i: Inputs): List<Mission> {
        val out = mutableListOf<Mission>()
        val examNear = i.daysToExam != null && i.daysToExam <= EXAM_NEAR_DAYS
        val examMid = i.daysToExam != null && i.daysToExam in (EXAM_NEAR_DAYS + 1)..EXAM_MID_DAYS
        val neglected = i.subjectRecencyDays.values.maxOrNull() ?: 0

        if (!i.weakTopicTodayMission.isNullOrBlank()) {
            out.add(
                Mission(
                    id = "weak_topic_path_today",
                    type = MissionType.WEAK_CHAPTER,
                    title = i.weakTopicTodayMission,
                    titleHi = i.weakTopicTodayMission,
                    reason = "Scheduled step from your 7-day weak-topic study path.",
                    reasonHi = "आपके 7-दिवसीय कमजोर-टॉपिक प्लान का आज का चरण।",
                    estimateMinutes = 25,
                    score = 72,
                    target = "pyq"
                )
            )
        }

        if (i.dueCards > 0) {
            val estimate = (5 + i.dueCards).coerceIn(5, 25)
            out.add(
                Mission(
                    id = "review_due",
                    type = MissionType.REVIEW,
                    title = "Clear ${i.dueCards} due reviews",
                    titleHi = "${i.dueCards} समीक्षाएँ पूरी करें",
                    reason = "Spaced-repetition cards are due — recall now beats re-reading later.",
                    reasonHi = "समीक्षा कार्ड अभी देय हैं — अभी याद करना बेहतर है।",
                    estimateMinutes = estimate,
                    score = 40 + minOf(i.dueCards, 20) * 2 + if (examNear) 4 else 0,
                    target = "review"
                )
            )
        }

        i.weakChapters.minByOrNull { it.accuracy }?.let { weak ->
            val pct = (weak.accuracy * 100).toInt().coerceIn(0, 100)
            out.add(
                Mission(
                    id = "weak_${weak.subject}_${weak.chapter}",
                    type = MissionType.WEAK_CHAPTER,
                    title = "Repair ${weak.chapter}",
                    titleHi = "${weak.chapter} को सुधारें",
                    reason = "$pct% accuracy in ${weak.chapter} — rebuild with a short practice set.",
                    reasonHi = "${weak.chapter} में सटीकता $pct% — छोटे अभ्यास सेट से सुधारें।",
                    estimateMinutes = 15,
                    score = 35 + ((1f - weak.accuracy) * 30f).toInt() + if (examNear) 15 else if (examMid) 6 else 0,
                    target = "pyq:${weak.chapter}"
                )
            )
        }

        out.add(
            Mission(
                id = "pyq_practice",
                type = MissionType.PYQ_PRACTICE,
                title = if (examNear) "Exam-timed PYQ sprint" else "10 PYQs, weak chapters first",
                titleHi = if (examNear) "परीक्षा-टाइम PYQ स्प्रिंट" else "10 PYQ, कमजोर अध्याय पहले",
                reason = when {
                    examNear -> "Exam in ${i.daysToExam} days — practise under time pressure."
                    examMid -> "Exam in ${i.daysToExam} days — steady timed practice builds pace."
                    else -> "Previous-year questions keep recall exam-shaped."
                },
                reasonHi = when {
                    examNear -> "परीक्षा ${i.daysToExam} दिनों में — समय के साथ अभ्यास करें।"
                    examMid -> "परीक्षा ${i.daysToExam} दिनों में — नियमित अभ्यास से गति बनेगी।"
                    else -> "पिछले वर्ष के प्रश्न याददाश्त को परीक्षा-रूप में रखते हैं।"
                },
                estimateMinutes = 15,
                score = 25 + if (examNear) 15 else if (examMid) 8 else 0,
                target = "pyq"
            )
        )

        val streakBonus = if (i.streakDays >= 3) 10 else 0
        val firstSessionBonus = if (i.minutesToday == 0) 15 else 0
        out.add(
            Mission(
                id = "focus_session",
                type = MissionType.FOCUS,
                title = if (i.minutesToday == 0) "Start a 5-minute focus" else "Extend today's focus",
                titleHi = if (i.minutesToday == 0) "5 मिनट फोकस शुरू करें" else "आज का फोकस बढ़ाएँ",
                reason = when {
                    i.minutesToday == 0 && i.streakDays >= 3 -> "Protect a ${i.streakDays}-day streak with one short session."
                    i.minutesToday == 0 -> "A 5-minute start is the cheapest way to break inertia."
                    neglected >= 3 -> "A subject was last touched $neglected days ago — give it a slot."
                    else -> "You already have ${i.minutesToday} focused minutes — keep the momentum."
                },
                reasonHi = when {
                    i.minutesToday == 0 && i.streakDays >= 3 -> "${i.streakDays}-दिन की लय बचाने के लिए एक छोटा सत्र करें।"
                    i.minutesToday == 0 -> "5 मिनट की शुरुआत जड़ता तोड़ने का सस्ता तरीका है।"
                    neglected >= 3 -> "एक विषय $neglected दिनों से नहीं देखा गया — उसे समय दें।"
                    else -> "आज ${i.minutesToday} फोकस मिनट हैं — लय बनाए रखें।"
                },
                estimateMinutes = if (i.minutesToday == 0) 5 else 25,
                score = 20 + streakBonus + firstSessionBonus + minOf(neglected, 10),
                target = "focus"
            )
        )

        i.recentNoteTitles.firstOrNull()?.let { note ->
            out.add(
                Mission(
                    id = "notes_continuity",
                    type = MissionType.NOTES_CONTINUITY,
                    title = "Continue: $note",
                    titleHi = "जारी रखें: $note",
                    reason = "You left a note open — two minutes of review makes it stick.",
                    reasonHi = "एक नोट अधूरा है — दो मिनट समीक्षा से वह याद रहेगा।",
                    estimateMinutes = 5,
                    score = 18,
                    target = "note:$note"
                )
            )
        }

        if (i.minutesToday >= 120) {
            out.add(
                Mission(
                    id = "rest",
                    type = MissionType.REST,
                    title = "Take a recovery break",
                    titleHi = "थोड़ा आराम करें",
                    reason = "${i.minutesToday} focused minutes today — recall improves after a break.",
                    reasonHi = "आज ${i.minutesToday} फोकस मिनट — विश्राम के बाद याददाश्त बेहतर होती है।",
                    estimateMinutes = 10,
                    score = 50,
                    target = "rest"
                )
            )
        }
        return out
    }
}
