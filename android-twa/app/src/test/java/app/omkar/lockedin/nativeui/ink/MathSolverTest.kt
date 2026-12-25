package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MathSolverTest {
    @Test
    fun evaluatesBasicMultiplication() {
        assertEquals("6", MathSolver.evaluateExpression("3 * 2 ="))
        assertEquals("6", MathSolver.solveEquationText("3 × 2 ="))
    }

    @Test
    fun evaluatesPowerAndDecimal() {
        // 3.14^2 * 2.9 = 9.8596 * 2.9 = 28.59284 -> "28.59"
        assertEquals("28.59", MathSolver.evaluateExpression("3.14^2 * 2.9 ="))
        assertEquals("28.59", MathSolver.evaluateExpression("3.14^2 * 2.9"))
    }

    @Test
    fun evaluatesSqrtFunction() {
        assertEquals("4", MathSolver.evaluateExpression("sqrt(16) ="))
        assertEquals("4", MathSolver.solveEquationText("√(16) ?"))
    }

    @Test
    fun evaluatesPercentagesAndPi() {
        assertEquals("0.5", MathSolver.evaluateExpression("50% ="))
        assertEquals("6.28", MathSolver.evaluateExpression("2 * pi ="))
    }

    @Test
    fun returnsNullOnInvalidInput() {
        assertNull(MathSolver.evaluateExpression("not math"))
        assertNull(MathSolver.evaluateExpression("3 + * 2 ="))
        assertNull(MathSolver.solveEquationText("3 + 2")) // no trailing = or ?
    }
}
