package app.omkar.lockedin.nativeui.ui.ai.lesson

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafePlotExpressionTest {

    private fun evalAt(expr: String, x: Float): Float? = SafePlotExpression.compile(expr)?.eval(x)

    @Test fun acceptsBasicArithmeticAndPower() {
        assertNotNull(SafePlotExpression.compile("x"))
        assertEquals(5f, evalAt("5-4.9*x^2", 0f)!!, 1e-4f)
        assertEquals(0.1f, evalAt("5-4.9*x^2", 1f)!!, 1e-3f)
        assertEquals(8f, evalAt("2+3*x", 2f)!!, 1e-4f)
        assertEquals(512f, evalAt("2^3^2", 0f)!!, 1e-3f)
    }

    @Test fun acceptsConstantsAndUnary() {
        assertEquals(Math.PI.toFloat(), evalAt("pi", 0f)!!, 1e-4f)
        assertEquals(kotlin.math.E.toFloat(), evalAt("e", 0f)!!, 1e-4f)
        assertEquals(2f, evalAt("-x+3", 1f)!!, 1e-4f)
        assertEquals(-3f, evalAt("-(x+1)", 2f)!!, 1e-4f)
        assertEquals(4f, evalAt("t+1", 3f)!!, 1e-4f) // t alias normalized to x
    }

    @Test fun acceptsAllFunctions() {
        assertNotNull(SafePlotExpression.compile("sin(x)"))
        assertNotNull(SafePlotExpression.compile("cos(x)"))
        assertNotNull(SafePlotExpression.compile("tan(x)"))
        assertNotNull(SafePlotExpression.compile("sqrt(abs(x))"))
        assertNotNull(SafePlotExpression.compile("ln(exp(x))"))
        assertNotNull(SafePlotExpression.compile("log(10^x)"))
        assertEquals(1f, evalAt("sin(pi/2)", 0f)!!, 1e-4f)
        assertEquals(2f, evalAt("sqrt(4)", 0f)!!, 1e-4f)
        assertEquals(3f, evalAt("abs(-3)", 0f)!!, 1e-4f)
        assertEquals(1f, evalAt("ln(e)", 0f)!!, 1e-4f)
        assertEquals(2f, evalAt("log(100)", 0f)!!, 1e-4f)
    }

    @Test fun rejectsMaliciousAndUnknownTokens() {
        assertNull(SafePlotExpression.compile("Math.sin(x)"))
        assertNull(SafePlotExpression.compile("x;drop()"))
        assertNull(SafePlotExpression.compile("y+1"))
        assertNull(SafePlotExpression.compile("1,2"))
        assertNull(SafePlotExpression.compile("__import__"))
        assertNull(SafePlotExpression.compile("sinx"))
        assertNull(SafePlotExpression.compile("x y"))
        assertNull(SafePlotExpression.compile("2x"))
        assertNull(SafePlotExpression.compile("x++y"))
        assertNull(SafePlotExpression.compile(""))
        assertNull(SafePlotExpression.compile("("))
        assertNull(SafePlotExpression.compile("sin()"))
        assertNull(SafePlotExpression.compile("x+"))
        assertNull(SafePlotExpression.compile("x..2"))
    }

    @Test fun rejectsOversizedAndDeepExpressions() {
        assertNull(SafePlotExpression.compile("x+".repeat(40))) // >64 chars
        assertNull(SafePlotExpression.compile("(".repeat(13) + "x" + ")".repeat(13))) // depth > 12
        assertNotNull(SafePlotExpression.compile("(".repeat(12) + "x" + ")".repeat(12)))
    }

    @Test fun domainErrorsReturnNullNotNaN() {
        assertNull(evalAt("sqrt(x)", -1f))
        assertNull(evalAt("ln(x)", 0f))
        assertNull(evalAt("log(x)", -5f))
        assertNull(evalAt("1/x", 0f))
        assertNull(evalAt("x/0", 1f))
        assertNull(evalAt("x^999", 10f))
        assertNull(evalAt("(-2)^0.5", 0f))
    }

    @Test fun samplingClampsAndGapsOnInvalid() {
        val expr = SafePlotExpression.compile("1/x")!!
        val samples = SafePlotExpression.sample(expr, -1f, 1f, 64)
        assertTrue(samples.size == 65)
        assertTrue(samples.any { it == null }) // gap near x=0
        val clamped = SafePlotExpression.sample(SafePlotExpression.compile("x")!!, 0f, 1f, 1000)
        assertEquals(97, clamped.size)
        val tiny = SafePlotExpression.sample(SafePlotExpression.compile("x")!!, 0f, 1f, 1)
        assertEquals(17, tiny.size)
        assertEquals(0f, tiny.first()!!, 1e-6f)
    }

    @Test fun badRangeSamplingIsEmpty() {
        val expr = SafePlotExpression.compile("x")!!
        assertTrue(SafePlotExpression.sample(expr, 1f, 1f, 64).isEmpty())
        assertTrue(SafePlotExpression.sample(expr, 2f, 1f, 64).isEmpty())
    }
}
