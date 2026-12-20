package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreakFreezeUITest {

    @Test
    fun shieldProgressLineMatchesEveryState() {
        assertNull(StreakFreezeLogic.shieldProgressLine(available = 0, cleanDays = 0))
        assertEquals("3/7 to shield", StreakFreezeLogic.shieldProgressLine(available = 0, cleanDays = 3))
        assertEquals("6/7 to shield", StreakFreezeLogic.shieldProgressLine(available = 0, cleanDays = 6))
        assertEquals("1 shield", StreakFreezeLogic.shieldProgressLine(available = 1, cleanDays = 0))
        assertEquals("1 shield", StreakFreezeLogic.shieldProgressLine(available = 1, cleanDays = 4))
        assertEquals("Max shields", StreakFreezeLogic.shieldProgressLine(available = 2, cleanDays = 0))
    }
}
