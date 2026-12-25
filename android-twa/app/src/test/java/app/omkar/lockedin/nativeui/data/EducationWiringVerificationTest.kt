package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Lightweight wiring verification for v3.3.0.9.1:
 * asserts all 4 education composables have live call sites and AiMentorLogic
 * surfaces due error-tagged card counts.
 */
class EducationWiringVerificationTest {

    private fun readSource(relativePath: String): String {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
            File("android-twa/app/$relativePath")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun `ChapterStageToggle and LectureCheckpointResumeCard are wired in StudyTabComponents`() {
        val src = readSource("src/main/java/app/omkar/lockedin/nativeui/ui/ai/StudyTabComponents.kt")
        assertTrue("ChapterStageToggle missing from StudyTabComponents", src.contains("ChapterStageToggle("))
        assertTrue("ChapterStageStore missing from StudyTabComponents", src.contains("ChapterStageStore."))
        assertTrue("LectureCheckpointResumeCard missing from StudyTabComponents", src.contains("LectureCheckpointResumeCard("))
        assertTrue("StudyHistoryStore.recordLectureCheckpoint missing from StudyTabComponents", src.contains("recordLectureCheckpoint("))
    }

    @Test
    fun `ErrorReasonTagChips is wired in RevisionScreen`() {
        val screenSrc = readSource("src/main/java/app/omkar/lockedin/nativeui/ui/revision/RevisionScreen.kt")
        val storeSrc = readSource("src/main/java/app/omkar/lockedin/nativeui/data/RevisionDeckStore.kt")
        assertTrue("ErrorReasonTagChips missing from RevisionScreen", screenSrc.contains("ErrorReasonTagChips("))
        assertTrue("errorTag not forwarded to gradeCard in RevisionScreen", screenSrc.contains("errorTag ="))
        assertTrue("ErrorTagSpacedReview missing from RevisionDeckStore", storeSrc.contains("ErrorTagSpacedReview.scheduleWrongCard"))
    }

    @Test
    fun `FormulaSprintCardView and due error-tag count are wired in FocusHomeScreen`() {
        val src = readSource("src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt")
        assertTrue("FormulaSprintCardView missing from FocusHomeScreen", src.contains("FormulaSprintCardView("))
        assertTrue("dueTaggedCards missing from FocusHomeScreen", src.contains("dueTaggedCards("))
        assertTrue("dueErrorTaggedCards missing from FocusHomeScreen", src.contains("dueErrorTaggedCards ="))
    }

    @Test
    fun `AiMentorLogic prioritizes due error-tagged cards`() {
        val msg = AiMentorLogic.localStrategy(
            AiMentorLogic.Inputs(
                dueCards = 20,
                dueErrorTaggedCards = 3
            )
        )
        assertTrue("Expected tagged mistake nudge, got: $msg", msg.contains("3 tagged mistakes"))
    }
}
