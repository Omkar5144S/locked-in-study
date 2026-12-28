package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.5.12 G2: Unit tests for [FormulaBlockLayoutLogic] line-count, font auto-scale, and dynamic
 * minimum height calculations preventing landscape FormulaBlock clipping.
 */
class FormulaBlockLayoutLogicTest {

    @Test
    fun shortSingleLineFormulaFitsAtBaseScale() {
        val fit = FormulaBlockLayoutLogic.computeFit(
            text = "F = ma",
            blockWidthDp = 220f,
            blockHeightDp = 64f
        )
        assertEquals(1f, fit.fontScale, 0.001f)
        assertEquals(FormulaBlockLayoutLogic.BASE_FONT_SIZE_SP, fit.fontSizeSp, 0.001f)
        assertEquals(1, fit.estimatedLineCount)
        assertEquals(64f, fit.effectiveHeightDp, 0.001f)
    }

    @Test
    fun wrappedFormulaOnShortLandscapeSheetScalesDownOrExpandsHeightWithoutClipping() {
        // 800x360 landscape A4 sheet ~= 237dp x 336dp -> 0.62w x 0.16h ~= 147dp x 54dp
        val fit = FormulaBlockLayoutLogic.computeFit(
            text = "v² = u² + 2as",
            blockWidthDp = 147f,
            blockHeightDp = 53.8f
        )
        assertTrue("Expected font scale to stay at or above floor", fit.fontScale >= FormulaBlockLayoutLogic.MIN_FONT_SCALE)
        val requiredContentHeight = fit.estimatedLineCount * fit.lineHeightSp + FormulaBlockLayoutLogic.VERTICAL_PADDING_DP
        assertTrue(
            "Effective height ${fit.effectiveHeightDp}dp must accommodate $requiredContentHeight dp without clipping",
            fit.effectiveHeightDp + 0.01f >= requiredContentHeight
        )
    }

    @Test
    fun longMultiLineFormulaHitsFloorAndDynamicallyIncreasesHeight() {
        val longFormula = "E_total = ½mv² + mgh + ½kx² + qV + (1/2)LI² + (1/2)CV²"
        val fit = FormulaBlockLayoutLogic.computeFit(
            text = longFormula,
            blockWidthDp = 147f,
            blockHeightDp = 53.8f
        )
        assertEquals(FormulaBlockLayoutLogic.MIN_FONT_SCALE, fit.fontScale, 0.001f)
        assertTrue("Expected wrapped line count >= 3, got ${fit.estimatedLineCount}", fit.estimatedLineCount >= 3)
        assertTrue(
            "Block height must grow beyond 53.8dp to avoid clipping (got ${fit.effectiveHeightDp})",
            fit.effectiveHeightDp > 53.8f
        )
        val needed = fit.estimatedLineCount * fit.lineHeightSp + FormulaBlockLayoutLogic.VERTICAL_PADDING_DP
        assertEquals(needed, fit.effectiveHeightDp, 0.01f)
    }

    @Test
    fun measuredLineCountCallbackTriggersAutoScaleAtExactWidth() {
        val fit = FormulaBlockLayoutLogic.computeFit(
            text = "v² = u² + 2as",
            blockWidthDp = 147f,
            blockHeightDp = 54f,
            measuredLineCountAtScale = { scale ->
                // Simulate 2 lines at base 1.0x fitting onto 1 line once scaled <= 0.85x.
                if (scale <= 0.85f) 1 else 2
            }
        )
        assertEquals(0.85f, fit.fontScale, 0.001f)
        assertEquals(1, fit.estimatedLineCount)
        assertEquals(54f, fit.effectiveHeightDp, 0.001f)
    }

    @Test
    fun measuredTwoLinesEvenAtFloorExpandsEffectiveHeight() {
        val fit = FormulaBlockLayoutLogic.computeFit(
            text = "v² = u² + 2as",
            blockWidthDp = 147f,
            blockHeightDp = 50f,
            measuredLineCountAtScale = { 2 }
        )
        assertEquals(FormulaBlockLayoutLogic.MIN_FONT_SCALE, fit.fontScale, 0.001f)
        assertEquals(2, fit.estimatedLineCount)
        // 2 * (20 * 0.75) + 24 = 30 + 24 = 54dp > 50dp
        assertEquals(54f, fit.effectiveHeightDp, 0.01f)
    }

    @Test
    fun maxHeightDpClampsExpandedFormulaNearBottomEdge() {
        val longFormula = "E_total = ½mv² + mgh + ½kx² + qV + (1/2)LI² + (1/2)CV²"
        val fit = FormulaBlockLayoutLogic.computeFit(
            text = longFormula,
            blockWidthDp = 147f,
            blockHeightDp = 50f,
            maxHeightDp = 55f
        )
        assertEquals(55f, fit.effectiveHeightDp, 0.01f)
    }

    @Test
    fun maxHeightDpNeverCollapsesBelowMinBlockHeight() {
        val fit = FormulaBlockLayoutLogic.computeFit(
            text = "v² = u² + 2as",
            blockWidthDp = 147f,
            blockHeightDp = 44f,
            maxHeightDp = 30f,
            measuredLineCountAtScale = { 3 }
        )
        assertEquals(FormulaBlockLayoutLogic.MIN_BLOCK_HEIGHT_DP, fit.effectiveHeightDp, 0.01f)
    }
}
