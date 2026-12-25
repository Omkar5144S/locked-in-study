package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.WhiteboardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MathSolverDedupeTest {

    @Test
    fun whiteboardModelMatchesMathSolverForCoreCases() {
        val cases = listOf("3*2=", "3.14^2*2.9=", "sqrt(16)=", "invalid", "")
        for (expr in cases) {
            val fromSolver = MathSolver.evaluateExpression(expr)
            val fromModel = WhiteboardModel.solveMathExpression(expr)?.answer
            assertEquals("Mismatch for expression: '$expr'", fromSolver, fromModel)
        }
    }

    @Test
    fun invalidAndEmptyReturnNull() {
        assertNull(WhiteboardModel.solveMathExpression("invalid"))
        assertNull(WhiteboardModel.solveMathExpression(""))
        assertNull(MathSolver.evaluateExpression("invalid"))
        assertNull(MathSolver.evaluateExpression(""))
    }
}
