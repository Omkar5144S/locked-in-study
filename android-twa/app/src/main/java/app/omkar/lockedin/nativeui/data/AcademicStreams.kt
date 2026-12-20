package app.omkar.lockedin.nativeui.data

import android.content.SharedPreferences

enum class AcademicStreamId(val id: String, val displayName: String, val shortLabel: String) {
    SCIENCE_JEE_NEET("science_jee_neet", "Science (JEE)", "JEE"),
    SCIENCE_NEET("science_neet", "Science (NEET)", "NEET"),
    COMMERCE("commerce", "Commerce", "Commerce"),
    ARTS_HUMANITIES("arts_humanities", "Arts / Humanities", "Arts"),
    CODING_CS_IP("coding_cs_ip", "Coding / CS / IP", "Coding / CS"),
    CUSTOM("custom", "Custom Stream", "Custom")
}

data class AcademicStream(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val subjects: List<String>,
    val targetPresets: List<String>
)

object AcademicStreams {
    const val KEY_ACADEMIC_STREAM = "academic_stream_id"
    const val KEY_CUSTOM_STREAM_NAME = "custom_stream_name"
    const val KEY_CUSTOM_SUBJECTS = "custom_stream_subjects"

    val SCIENCE_STREAM = AcademicStream(
        id = AcademicStreamId.SCIENCE_JEE_NEET.id,
        displayName = AcademicStreamId.SCIENCE_JEE_NEET.displayName,
        shortLabel = AcademicStreamId.SCIENCE_JEE_NEET.shortLabel,
        subjects = listOf(
            "Physics",
            "Physical Chem",
            "Organic Chem",
            "Inorganic Chem",
            "Maths",
            "IP / Coding"
        ),
        targetPresets = listOf(
            "Class 11 • JEE 2028",
            "Class 12 • JEE 2026",
            "JEE 2027",
            "NEET 2026",
            "NEET 2027",
            "Boards • Science"
        )
    )

    val SCIENCE_NEET_STREAM = AcademicStream(
        id = AcademicStreamId.SCIENCE_NEET.id,
        displayName = AcademicStreamId.SCIENCE_NEET.displayName,
        shortLabel = AcademicStreamId.SCIENCE_NEET.shortLabel,
        subjects = listOf(
            "Physics",
            "Chemistry",
            "Biology"
        ),
        targetPresets = listOf(
            "NEET 2026",
            "NEET 2027",
            "Class 11 • NEET",
            "Class 12 • NEET",
            "Boards • PCB"
        )
    )

    val COMMERCE_STREAM = AcademicStream(
        id = AcademicStreamId.COMMERCE.id,
        displayName = AcademicStreamId.COMMERCE.displayName,
        shortLabel = AcademicStreamId.COMMERCE.shortLabel,
        subjects = listOf(
            "Accountancy",
            "Economics",
            "Business Studies",
            "Applied Maths",
            "Entrepreneurship"
        ),
        targetPresets = listOf(
            "CA Foundation",
            "Class 12 • Commerce",
            "CUET Commerce",
            "B.Com / BBA"
        )
    )

    val ARTS_STREAM = AcademicStream(
        id = AcademicStreamId.ARTS_HUMANITIES.id,
        displayName = AcademicStreamId.ARTS_HUMANITIES.displayName,
        shortLabel = AcademicStreamId.ARTS_HUMANITIES.shortLabel,
        subjects = listOf(
            "History",
            "Political Science",
            "Geography",
            "Psychology",
            "Sociology",
            "English"
        ),
        targetPresets = listOf(
            "UPSC / Civil Services",
            "CUET Humanities",
            "Class 12 • Arts",
            "CLAT / Law"
        )
    )

    val CODING_STREAM = AcademicStream(
        id = AcademicStreamId.CODING_CS_IP.id,
        displayName = AcademicStreamId.CODING_CS_IP.displayName,
        shortLabel = AcademicStreamId.CODING_CS_IP.shortLabel,
        subjects = listOf(
            "Python",
            "SQL",
            "Kotlin/Android",
            "DSA",
            "Web Dev",
            "System Design"
        ),
        targetPresets = listOf(
            "DSA & Placements",
            "Android / Kotlin",
            "Full-Stack Web",
            "CS / IP Boards"
        )
    )

    private val DEFAULT_CUSTOM_SUBJECTS = listOf("General", "Revision", "Practice")

    fun parseCustomSubjects(raw: String): List<String> {
        val parsed = raw.split(',', '\n')
            .map { it.trim().take(28) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(12)
        return parsed.ifEmpty { DEFAULT_CUSTOM_SUBJECTS }
    }

    fun getCustomStream(prefs: SharedPreferences): AcademicStream {
        val customName = prefs.getString(KEY_CUSTOM_STREAM_NAME, "")?.trim()
            ?.takeIf { it.isNotBlank() } ?: AcademicStreamId.CUSTOM.displayName
        val customRaw = prefs.getString(KEY_CUSTOM_SUBJECTS, "") ?: ""
        val subjects = parseCustomSubjects(customRaw)
        return AcademicStream(
            id = AcademicStreamId.CUSTOM.id,
            displayName = customName,
            shortLabel = customName.take(16),
            subjects = subjects,
            targetPresets = listOf("Custom Goal", "Self-Study", "Exam Prep", "Certification")
        )
    }

    fun getAllStreams(prefs: SharedPreferences): List<AcademicStream> = listOf(
        SCIENCE_STREAM,
        SCIENCE_NEET_STREAM,
        COMMERCE_STREAM,
        ARTS_STREAM,
        CODING_STREAM,
        getCustomStream(prefs)
    )

    fun getStreamById(prefs: SharedPreferences, streamId: String?): AcademicStream {
        return when (streamId) {
            AcademicStreamId.SCIENCE_NEET.id -> SCIENCE_NEET_STREAM
            AcademicStreamId.COMMERCE.id -> COMMERCE_STREAM
            AcademicStreamId.ARTS_HUMANITIES.id -> ARTS_STREAM
            AcademicStreamId.CODING_CS_IP.id -> CODING_STREAM
            AcademicStreamId.CUSTOM.id -> getCustomStream(prefs)
            else -> SCIENCE_STREAM
        }
    }

    fun getSelectedStream(prefs: SharedPreferences): AcademicStream {
        val id = prefs.getString(KEY_ACADEMIC_STREAM, AcademicStreamId.SCIENCE_JEE_NEET.id)
        return getStreamById(prefs, id)
    }

    fun getSubjectsForStream(prefs: SharedPreferences, streamId: String? = null): List<String> {
        val stream = if (streamId == null) getSelectedStream(prefs) else getStreamById(prefs, streamId)
        return stream.subjects
    }

    fun saveSelectedStream(
        prefs: SharedPreferences,
        streamId: String,
        customStreamName: String = "",
        customSubjectsRaw: String = ""
    ) {
        val editor = prefs.edit().putString(KEY_ACADEMIC_STREAM, streamId)
        when (streamId) {
            AcademicStreamId.SCIENCE_NEET.id -> {
                editor.putString("exam_label", "NEET")
                editor.putBoolean("syllabus_imported_neet", true)
            }
            AcademicStreamId.SCIENCE_JEE_NEET.id -> {
                editor.putString("exam_label", "JEE Main")
                editor.putBoolean("syllabus_imported_jee_main", true)
            }
            AcademicStreamId.CUSTOM.id -> {
                editor.putString(KEY_CUSTOM_STREAM_NAME, customStreamName.trim().take(36))
                editor.putString(KEY_CUSTOM_SUBJECTS, customSubjectsRaw.trim().take(240))
            }
        }
        editor.apply()
    }
}
