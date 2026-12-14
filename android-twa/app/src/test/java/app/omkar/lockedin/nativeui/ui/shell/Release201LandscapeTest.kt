package app.omkar.lockedin.nativeui.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import java.util.regex.Pattern

class Release201LandscapeTest {

    @Test
    fun statusLineHeightIs28dp() {
        assertEquals(28f, StatusLineHeight.value, 0.001f)
    }

    @Test
    fun clockIsTabularHhMmInLocalTime() {
        val text = formatStatusClock(System.currentTimeMillis())
        val now = LocalTime.now(ZoneId.systemDefault())
        val expected = String.format(Locale.US, "%02d:%02d", now.hour, now.minute)
        assertEquals(expected, text)
        assertTrue(Pattern.compile("\\d{2}:\\d{2}").matcher(text).matches())
    }

    @Test
    fun elapsedFormatsMinutesAndHours() {
        assertEquals("< 1m", formatElapsed(0))
        assertEquals("< 1m", formatElapsed(59_999))
        assertEquals("1m", formatElapsed(60_000))
        assertEquals("12m", formatElapsed(12 * 60_000))
        assertEquals("1h 30m", formatElapsed(3_600_000 + 30 * 60_000))
        assertEquals("2h 0m", formatElapsed(2 * 3_600_000))
        assertEquals("125h 40m", formatElapsed(125 * 3_600_000 + 40 * 60_000))
    }

    @Test
    fun batteryFifthBucketChangesEveryFivePercent() {
        assertEquals(0, batteryFifth(0))
        assertEquals(0, batteryFifth(4))
        assertEquals(1, batteryFifth(5))
        assertEquals(9, batteryFifth(47))
        assertEquals(10, batteryFifth(50))
        assertEquals(19, batteryFifth(99))
        assertEquals(20, batteryFifth(100))
    }

    @Test
    fun batteryFifthChangedOnlyOnBucketBoundary() {
        assertFalse(batteryFifthChanged(0, 4))
        assertFalse(batteryFifthChanged(37, 39))
        assertTrue(batteryFifthChanged(4, 5))
        assertTrue(batteryFifthChanged(39, 40))
        assertTrue(batteryFifthChanged(99, 100))
    }
}
