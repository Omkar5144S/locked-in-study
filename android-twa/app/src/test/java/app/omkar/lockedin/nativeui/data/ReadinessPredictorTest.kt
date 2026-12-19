package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.db.ChapterAliasEntity
import app.omkar.lockedin.data.db.SyllabusChapterEntity
import app.omkar.lockedin.data.db.SyllabusSubjectEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadinessPredictorTest {

    private val subjects = listOf(
        SyllabusSubjectEntity("sub_phy", "jee_main", "Physics", 1),
        SyllabusSubjectEntity("sub_chem", "jee_main", "Chemistry", 2)
    )
    private val chapters = listOf(
        SyllabusChapterEntity("ch_kin", "sub_phy", "Kinematics", "kinematics", weight = 2.0f, order = 1),
        SyllabusChapterEntity("ch_opt", "sub_phy", "Optics", "optics", weight = 1.0f, order = 2),
        SyllabusChapterEntity("ch_thm", "sub_chem", "Thermodynamics", "thermodynamics", weight = 3.0f, order = 1)
    )
    private val aliases = listOf(
        ChapterAliasEntity("Physics", "Kinematics", "ch_kin"),
        ChapterAliasEntity("Physics", "Optics", "ch_opt"),
        ChapterAliasEntity("Chemistry", "Thermodynamics", "ch_thm")
    )

    @Test
    fun predictionScoreTest_returnsNullWhenNoSyllabus() {
        assertNull(ReadinessPredictor.compute(emptyList(), emptyList(), emptyList(), emptyList()))
    }

    @Test
    fun predictionScoreTest_returnsZeroWithHintWhenNoAttempts() {
        val report = ReadinessPredictor.compute(subjects, chapters, aliases, emptyList())
        assertNotNull(report)
        assertEquals(0, report!!.readinessPct)
        assertFalse(report.hasAttempts)
        assertEquals("start practising", report.hint)
    }

    @Test
    fun predictionScoreTest_weightedFormulaAccurate() {
        // Kinematics (w=2): 50% (5/10), Optics (w=1): 100% (4/4)
        // Expected: (0.5*100*2 + 1.0*100*1) / (2 + 1) = 200 / 3 = 66.67 -> 67%
        val acc = listOf(
            PyqChapterAccuracy("Kinematics", "Physics", attempted = 10, correct = 5, accuracyPercent = 50),
            PyqChapterAccuracy("Optics", "Physics", attempted = 4, correct = 4, accuracyPercent = 100)
        )
        val report = ReadinessPredictor.compute(subjects, chapters, aliases, acc)!!
        assertEquals(67, report.readinessPct)
        assertEquals(ReadinessTier.MEDIUM, report.tier)
        assertTrue(report.hasAttempts)
        assertEquals("Optics", report.strongest.first().chapterName)
        assertEquals("Kinematics", report.weakest.first().chapterName)
    }

    @Test
    fun predictionTrendTest_scoreUpdatesWhenNewAttemptsRecorded() {
        val before = listOf(
            PyqChapterAccuracy("Kinematics", "Physics", attempted = 10, correct = 2, accuracyPercent = 20)
        )
        val after = listOf(
            PyqChapterAccuracy("Kinematics", "Physics", attempted = 10, correct = 2, accuracyPercent = 20),
            PyqChapterAccuracy("Thermodynamics", "Chemistry", attempted = 10, correct = 9, accuracyPercent = 90)
        )
        val rBefore = ReadinessPredictor.compute(subjects, chapters, aliases, before)!!
        val rAfter = ReadinessPredictor.compute(subjects, chapters, aliases, after)!!
        assertEquals(20, rBefore.readinessPct)
        assertEquals(ReadinessTier.LOW, rBefore.tier)
        // (20*2 + 90*3) / 5 = 310 / 5 = 62%
        assertEquals(62, rAfter.readinessPct)
        assertEquals(ReadinessTier.MEDIUM, rAfter.tier)
    }
}
