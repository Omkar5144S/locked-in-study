package app.omkar.lockedin.nativeui.ink

import android.content.Context
import app.omkar.lockedin.nativeui.data.ChapterStage
import app.omkar.lockedin.nativeui.data.ChapterStageStore

/**
 * v3.4.1.5 G4: Smart default [PageTemplate] selection for newly created or untouched notes.
 * Auto-Cornell (`LECTURES_DONE_PRACTICE_LEFT`) takes precedence over subject-based paper defaults.
 * Never overrides existing notes with user-chosen templates or content.
 */
object PredictivePaperLogic {
    fun templateForSubject(subject: String?): PageTemplate {
        val key = subject?.trim()?.lowercase().orEmpty()
        return when {
            key.contains("physics") -> PageTemplate.GRID_LARGE
            key.contains("chem") -> PageTemplate.DOT_GRID
            key.contains("math") -> PageTemplate.RULED
            key.contains("bio") -> PageTemplate.BLANK
            else -> PageTemplate.BLANK
        }
    }

    fun resolveDefaultTemplate(
        subject: String?,
        chapterStage: ChapterStage? = null
    ): PageTemplate {
        if (chapterStage == ChapterStage.LECTURES_DONE_PRACTICE_LEFT) {
            return PageTemplate.CORNELL
        }
        return templateForSubject(subject)
    }

    fun shouldApplyDefaultTemplate(
        currentTemplate: String,
        isNewUntouchedPage: Boolean
    ): Boolean = isNewUntouchedPage && PageTemplate.fromStorageName(currentTemplate) == PageTemplate.BLANK

    /**
     * Queries [ChapterStageStore] using the chapter/title key first, falling back to subject/folder
     * (matching StudyTabComponents' subject-level chapter stage key).
     */
    fun resolveChapterStage(context: Context, subject: String?, chapterTitle: String?): ChapterStage {
        val titleKey = chapterTitle?.trim().orEmpty()
        if (titleKey.isNotEmpty()) {
            val byTitle = ChapterStageStore.getStage(context, titleKey)
            if (byTitle != ChapterStage.NOT_STARTED) return byTitle
        }
        val subjectKey = subject?.trim().orEmpty()
        if (subjectKey.isNotEmpty()) {
            val bySubject = ChapterStageStore.getStage(context, subjectKey)
            if (bySubject != ChapterStage.NOT_STARTED) return bySubject
        }
        return ChapterStage.NOT_STARTED
    }
}
