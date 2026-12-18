package app.omkar.lockedin.core.model

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class R5CoreModelTest {

    @After
    fun tearDown() {
        EntitlementsProvider.resetToDefault()
    }

    @Test
    fun freeLaunchEntitlementsGrantEveryFeatureWithNoPaywall() {
        assertFalse(FreeLaunchEntitlements.paywallEnabled)
        ProFeature.entries.forEach { feature ->
            assertTrue(EntitlementsProvider.current.isEntitled(feature))
            assertTrue(EntitlementsProvider.current.statusFor(feature).isEntitled)
        }
        assertEquals(ProFeature.entries.size, FreeLaunchEntitlements.allStatuses().size)
    }

    @Test
    fun copilotHonestyBlocksLivePromptWhenOfflineOrMissingKey() {
        assertEquals(
            CopilotAvailability.NO_KEY_CACHED_ONLY,
            CopilotStateLogic.resolveAvailability(isOnline = true, hasByokKey = false)
        )
        assertEquals(
            CopilotAvailability.OFFLINE_CACHED_ONLY,
            CopilotStateLogic.resolveAvailability(isOnline = false, hasByokKey = true)
        )
        assertEquals(
            CopilotAvailability.ONLINE_BYOK,
            CopilotStateLogic.resolveAvailability(isOnline = true, hasByokKey = true)
        )

        assertFalse(CopilotStateLogic.canSendLivePrompt(CopilotAvailability.OFFLINE_CACHED_ONLY, "Explain Gauss law"))
        assertFalse(CopilotStateLogic.canSendLivePrompt(CopilotAvailability.NO_KEY_CACHED_ONLY, "Explain Gauss law"))
        assertFalse(CopilotStateLogic.canSendLivePrompt(CopilotAvailability.ONLINE_BYOK, "   "))
        assertTrue(CopilotStateLogic.canSendLivePrompt(CopilotAvailability.ONLINE_BYOK, "Explain Gauss law"))

        assertTrue(CopilotStateLogic.honestyBanner(CopilotAvailability.OFFLINE_CACHED_ONLY).contains("Offline"))
        assertTrue(CopilotStateLogic.honestyBanner(CopilotAvailability.NO_KEY_CACHED_ONLY).contains("BYOK"))
    }

    @Test
    fun copilotContextGeneratesDestinationSpecificQuickActions() {
        val notesCtx = CopilotContext("notes", "Notes", "Physics", "Electrostatics")
        assertEquals("Notes • Physics • Electrostatics", notesCtx.contextBadge())
        assertTrue(CopilotStateLogic.quickActionsFor(notesCtx).any { it.id == "summarize" })

        val studyCtx = CopilotContext("study", "Study", "Maths")
        assertTrue(CopilotStateLogic.quickActionsFor(studyCtx).any { it.id == "solve_hint" })
    }

    @Test
    fun adaptiveShellResolvesCompactMediumExpandedAndFoldable() {
        val compact = AdaptiveShellResolver.resolve(360, 780)
        assertEquals(AdaptiveShellTier.COMPACT, compact.tier)
        assertFalse(compact.useNavigationRail)
        assertFalse(compact.copilotAsSidePanel)

        val medium = AdaptiveShellResolver.resolve(740, 480)
        assertEquals(AdaptiveShellTier.MEDIUM, medium.tier)
        assertTrue(medium.useNavigationRail)
        assertTrue(medium.copilotAsSidePanel)

        val expanded = AdaptiveShellResolver.resolve(1024, 640)
        assertEquals(AdaptiveShellTier.EXPANDED, expanded.tier)
        assertTrue(expanded.useDualPane)
        assertTrue(expanded.copilotAsSidePanel)

        val foldable = AdaptiveShellResolver.resolve(640, 720, FoldablePosture.HALF_OPENED_BOOK)
        assertEquals(AdaptiveShellTier.FOLDABLE_DUAL, foldable.tier)
        assertTrue(foldable.useDualPane)
    }

    @Test
    fun copilotKeyboardShortcutsRespectFocusAndDismissOnEscape() {
        assertEquals(
            CopilotShortcutAction.TOGGLE_COPILOT_OVERLAY,
            AdaptiveShellResolver.resolveCopilotShortcut(
                isCtrlPressed = true,
                isShiftPressed = false,
                isAltPressed = false,
                isSlashOrQuestionKey = true,
                isKeyA = false,
                isEscape = false,
                isCopilotOpen = false,
                isTextFieldFocused = false
            )
        )
        assertNull(
            AdaptiveShellResolver.resolveCopilotShortcut(
                isCtrlPressed = true,
                isShiftPressed = false,
                isAltPressed = false,
                isSlashOrQuestionKey = true,
                isKeyA = false,
                isEscape = false,
                isCopilotOpen = false,
                isTextFieldFocused = true
            )
        )
        assertEquals(
            CopilotShortcutAction.DISMISS_COPILOT_OVERLAY,
            AdaptiveShellResolver.resolveCopilotShortcut(
                isCtrlPressed = false,
                isShiftPressed = false,
                isAltPressed = false,
                isSlashOrQuestionKey = false,
                isKeyA = false,
                isEscape = true,
                isCopilotOpen = true,
                isTextFieldFocused = true
            )
        )
    }

    @Test
    fun subjectAmbientThemeMapsSubjectsAccurately() {
        assertEquals(SubjectAmbientTheme.PHYSICS, resolveSubjectAmbientTheme("Physics • Mechanics"))
        assertEquals(SubjectAmbientTheme.CHEMISTRY, resolveSubjectAmbientTheme("Organic Chemistry"))
        assertEquals(SubjectAmbientTheme.MATHS, resolveSubjectAmbientTheme("Calculus"))
        assertEquals(SubjectAmbientTheme.BIOLOGY, resolveSubjectAmbientTheme("Botany NCERT"))
        assertEquals(SubjectAmbientTheme.GENERAL, resolveSubjectAmbientTheme(""))
    }
}
