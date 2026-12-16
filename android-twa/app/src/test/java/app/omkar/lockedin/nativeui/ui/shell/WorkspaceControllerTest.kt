package app.omkar.lockedin.nativeui.ui.shell

import app.omkar.lockedin.nativeui.ui.ai.SplitTab
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceControllerTest {

    @Test
    fun responsiveTierFollowsWidthBreakpoints() {
        assertEquals(WorkspaceResponsiveTier.COMPACT, WorkspaceLayoutPolicy.tierFor(360))
        assertEquals(WorkspaceResponsiveTier.COMPACT, WorkspaceLayoutPolicy.tierFor(599))
        assertEquals(WorkspaceResponsiveTier.MEDIUM, WorkspaceLayoutPolicy.tierFor(600))
        assertEquals(WorkspaceResponsiveTier.MEDIUM, WorkspaceLayoutPolicy.tierFor(840))
        assertEquals(WorkspaceResponsiveTier.EXPANDED, WorkspaceLayoutPolicy.tierFor(841))
        assertEquals(WorkspaceResponsiveTier.EXPANDED, WorkspaceLayoutPolicy.tierFor(1280))
    }

    @Test
    fun landscapeCommandCenterNeverCramsPortraitOrShortSplitWindows() {
        assertFalse(WorkspaceLayoutPolicy.shouldUseLandscapeCommandCenter(360, 800))
        assertFalse(WorkspaceLayoutPolicy.shouldUseLandscapeCommandCenter(640, 400))
        assertFalse(WorkspaceLayoutPolicy.shouldUseLandscapeCommandCenter(800, 320))
        assertTrue(WorkspaceLayoutPolicy.shouldUseLandscapeCommandCenter(720, 360))
        assertTrue(WorkspaceLayoutPolicy.shouldUseLandscapeCommandCenter(960, 600))
    }

    @Test
    fun bentoColumnsAdaptBetweenPortraitAndLandscape() {
        assertEquals(1, WorkspaceLayoutPolicy.bentoColumns(360))
        assertEquals(1, WorkspaceLayoutPolicy.bentoColumns(600))
        assertEquals(2, WorkspaceLayoutPolicy.bentoColumns(720))
        assertEquals(2, WorkspaceLayoutPolicy.bentoColumns(1024))
    }

    @Test
    fun pinnedTopBarVisibleOnlyInNonCompactLandscapeWithoutImmersiveOrVideo() {
        assertTrue(
            WorkspaceLayoutPolicy.pinnedTopBarVisible(
                tier = WorkspaceResponsiveTier.EXPANDED,
                isLandscape = true,
                isNotesImmersive = false,
                hasActiveVideo = false
            )
        )
        assertFalse(
            WorkspaceLayoutPolicy.pinnedTopBarVisible(
                tier = WorkspaceResponsiveTier.COMPACT,
                isLandscape = true,
                isNotesImmersive = false,
                hasActiveVideo = false
            )
        )
        assertFalse(
            WorkspaceLayoutPolicy.pinnedTopBarVisible(
                tier = WorkspaceResponsiveTier.EXPANDED,
                isLandscape = false,
                isNotesImmersive = false,
                hasActiveVideo = false
            )
        )
        assertFalse(
            WorkspaceLayoutPolicy.pinnedTopBarVisible(
                tier = WorkspaceResponsiveTier.EXPANDED,
                isLandscape = true,
                isNotesImmersive = true,
                hasActiveVideo = false
            )
        )
        assertFalse(
            WorkspaceLayoutPolicy.pinnedTopBarVisible(
                tier = WorkspaceResponsiveTier.EXPANDED,
                isLandscape = true,
                isNotesImmersive = false,
                hasActiveVideo = true
            )
        )
    }

    @Test
    fun controllerUpdatesStateSanitizesMicroGoalAndPropagatesReducedMotion() {
        var persisted = ""
        val controller = WorkspaceController(
            initialMicroGoal = "  Electrostatics\nPYQs  ",
            persistMicroGoal = { persisted = it }
        )

        assertEquals("Electrostatics PYQs", controller.state.value.microGoal)

        controller.updateViewport(widthDp = 900, heightDp = 540, reducedMotion = true)
        assertTrue(controller.state.value.reducedMotion)
        assertEquals(WorkspaceResponsiveTier.EXPANDED, controller.state.value.responsiveTier)
        assertEquals(2, controller.state.value.insightsBentoColumns)

        controller.setDestination(LockedInDestination.Insights)
        assertEquals(LockedInDestination.Insights, controller.state.value.activeDestination)

        controller.setMicroGoal("  " + "A".repeat(80))
        assertEquals(WorkspaceLayoutPolicy.MAX_MICRO_GOAL_CHARS, controller.state.value.microGoal.length)
        assertEquals(controller.state.value.microGoal, persisted)

        controller.toggleSoundscapeMiniPill()
        assertTrue(controller.state.value.soundscapeMiniPillExpanded)

        controller.setDestination(LockedInDestination.Study)
        assertFalse(controller.state.value.soundscapeMiniPillExpanded)

        controller.requestOpenTimestampNote()
        assertEquals(SplitTab.NOTES, controller.state.value.activeSplitTab)
        assertEquals(1, controller.state.value.openTimestampNoteToken)
    }
}
