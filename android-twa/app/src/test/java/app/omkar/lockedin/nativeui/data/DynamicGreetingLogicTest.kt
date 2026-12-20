package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DynamicGreetingLogicTest {

    @Test
    fun respectsPriorityOrderAndBoundaries() {
        // 1. streak >= 30 beats everything
        assertEquals("Day 30 — on fire", DynamicGreetingLogic.computeGreeting(8, 30, 3, 90))
        // 2. streak >= 14 beats exam countdown
        assertEquals("14-day streak — keep it up", DynamicGreetingLogic.computeGreeting(21, 14, 5, 10))
        // 3. daysToExam <= 7
        assertEquals("7 days to exam. Focus.", DynamicGreetingLogic.computeGreeting(9, 2, 7, 10))
        // 4. daysToExam <= 30
        assertEquals("3 weeks to go. 45 min today?", DynamicGreetingLogic.computeGreeting(9, 2, 30, 10))
        // 5. minutesToday >= 60
        assertEquals("You've done enough for today", DynamicGreetingLogic.computeGreeting(9, 2, 90, 60))
        // 6. morning
        assertEquals("Morning. Start with a short one?", DynamicGreetingLogic.computeGreeting(11, 0, null, 0))
        // 7. evening
        assertEquals("Evening. One 25m block?", DynamicGreetingLogic.computeGreeting(20, 0, null, 0))
        // 8. afternoon default
        assertEquals("Ready when you are", DynamicGreetingLogic.computeGreeting(15, 0, null, 15))
    }
}
