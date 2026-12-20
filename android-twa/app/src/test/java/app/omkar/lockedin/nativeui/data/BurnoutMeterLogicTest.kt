package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BurnoutMeterLogicTest {

    @Test
    fun triggersWarningWhenLast3DaysAverageAbove7() {
        val report = BurnoutMeterLogic.computeReport(listOf(3, 8, 8, 7))
        assertTrue(report.showWarning)
        assertEquals(7.67f, report.last3DaysAvg, 0.05f)
    }

    @Test
    fun noWarningWithFewerThanThreeDaysOrLowAverage() {
        assertFalse(BurnoutMeterLogic.computeReport(listOf(9, 9)).showWarning)
        assertFalse(BurnoutMeterLogic.computeReport(listOf(5, 6, 7)).showWarning)
    }

    @Test
    fun correlatesHighAndLowBurnoutAccuracy() {
        val samples = listOf(
            BurnoutMeterLogic.DailyBurnoutSample("2026-12-17", score = 8, accuracy = 0.40f),
            BurnoutMeterLogic.DailyBurnoutSample("2026-12-18", score = 9, accuracy = 0.60f),
            BurnoutMeterLogic.DailyBurnoutSample("2026-12-19", score = 3, accuracy = 0.85f)
        )
        val report = BurnoutMeterLogic.computeReport(listOf(8, 9, 3), samples)
        assertEquals(0.50f, report.highBurnoutAvgAccuracy!!, 0.01f)
        assertEquals(0.85f, report.lowBurnoutAvgAccuracy!!, 0.01f)
    }
}
