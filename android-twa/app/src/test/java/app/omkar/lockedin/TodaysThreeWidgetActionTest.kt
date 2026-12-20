package app.omkar.lockedin

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TodaysThreeWidgetActionTest {

    @Test
    fun log25mSessionRecords25MinutesPomodoro() {
        var recordedMins = -1
        var recordedSubject = ""
        var recordedMode = ""
        TodaysThreeWidgetProvider.log25mSession(
            context = RuntimeEnvironment.getApplication(),
            recorder = { _, mins, subj, mode ->
                recordedMins = mins
                recordedSubject = subj
                recordedMode = mode
            }
        )
        assertEquals(25, recordedMins)
        assertEquals("Focus", recordedSubject)
        assertEquals("Pomodoro", recordedMode)
    }
}
