package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.omkar.lockedin.nativeui.ai.TutorMode

/**
 * Milestone I-14: Semantic colour system for AI surfaces across AI Tutor,
 * Study Coach, Hint Ladder, Make Blanks, Grade Answer, and Mock Calibration.
 */
object AiTutorColors {
    val StepByStepCyan = Color(0xFF2DD4BF)
    val QuickFormulaAmber = Color(0xFFF59E0B)
    val ExamTrapRed = Color(0xFFEF4444)
    val DoubtThreadsIndigo = Color(0xFF6366F1)
    val StudyCoachEmerald = Color(0xFF10B981)

    fun accentFor(mode: TutorMode): Color = when (mode) {
        TutorMode.STEP_BY_STEP -> StepByStepCyan
        TutorMode.QUICK_FORMULA -> QuickFormulaAmber
        TutorMode.EXAM_TRAP -> ExamTrapRed
    }

    /** Subtle cyan-to-indigo header wash at 8–12% alpha. */
    fun headerGradient(alpha: Float = 0.10f): Brush = Brush.horizontalGradient(
        colors = listOf(
            StepByStepCyan.copy(alpha = alpha),
            DoubtThreadsIndigo.copy(alpha = alpha)
        )
    )
}
