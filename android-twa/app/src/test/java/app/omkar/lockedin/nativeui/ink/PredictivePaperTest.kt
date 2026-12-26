package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.data.ChapterStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictivePaperTest {

    @Test
    fun templateForSubject_mapsCoreJeeNeetSubjects() {
        assertEquals(PageTemplate.GRID_LARGE, PredictivePaperLogic.templateForSubject("Physics"))
        assertEquals(PageTemplate.GRID_LARGE, PredictivePaperLogic.templateForSubject("physics class 11"))
        assertEquals(PageTemplate.DOT_GRID, PredictivePaperLogic.templateForSubject("Chemistry"))
        assertEquals(PageTemplate.RULED, PredictivePaperLogic.templateForSubject("Math"))
        assertEquals(PageTemplate.RULED, PredictivePaperLogic.templateForSubject("Mathematics"))
        assertEquals(PageTemplate.BLANK, PredictivePaperLogic.templateForSubject("Biology"))
        assertEquals(PageTemplate.BLANK, PredictivePaperLogic.templateForSubject("History"))
        assertEquals(PageTemplate.BLANK, PredictivePaperLogic.templateForSubject(null))
    }

    @Test
    fun resolveDefaultTemplate_autoCornellOverridesSubjectDefault() {
        assertEquals(
            PageTemplate.CORNELL,
            PredictivePaperLogic.resolveDefaultTemplate("Physics", ChapterStage.LECTURES_DONE_PRACTICE_LEFT)
        )
        assertEquals(
            PageTemplate.DOT_GRID,
            PredictivePaperLogic.resolveDefaultTemplate("Chemistry", ChapterStage.NOT_STARTED)
        )
        assertEquals(
            PageTemplate.RULED,
            PredictivePaperLogic.resolveDefaultTemplate("Mathematics", ChapterStage.REVISED)
        )
    }

    @Test
    fun shouldApplyDefaultTemplate_neverOverridesChosenOrExistingNotes() {
        assertTrue(PredictivePaperLogic.shouldApplyDefaultTemplate("BLANK", isNewUntouchedPage = true))
        assertFalse(PredictivePaperLogic.shouldApplyDefaultTemplate("RULED", isNewUntouchedPage = true))
        assertFalse(PredictivePaperLogic.shouldApplyDefaultTemplate("BLANK", isNewUntouchedPage = false))
    }
}
