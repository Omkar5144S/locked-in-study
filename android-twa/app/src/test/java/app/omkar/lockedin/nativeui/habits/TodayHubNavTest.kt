package app.omkar.lockedin.nativeui.habits

import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayHubNavTest {
    @Test
    fun bottomNavStaysCappedAtFiveDestinations() {
        assertEquals(5, LockedInDestination.entries.size)
    }

    @Test
    fun focusRemainsReachableInPrimaryNav() {
        val routes = LockedInDestination.entries.map { it.route }
        assertTrue(routes.contains(LockedInDestination.Focus.route))
        assertTrue(routes.contains(LockedInDestination.Study.route))
        assertTrue(routes.contains(LockedInDestination.Notes.route))
        assertTrue(routes.contains(LockedInDestination.Rooms.route))
        assertTrue(routes.contains(LockedInDestination.Insights.route))
    }
}
