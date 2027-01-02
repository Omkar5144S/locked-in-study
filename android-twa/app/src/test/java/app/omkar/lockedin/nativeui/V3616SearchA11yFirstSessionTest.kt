package app.omkar.lockedin.nativeui

import app.omkar.lockedin.data.search.Fts5NoteDoc
import app.omkar.lockedin.data.search.NoteSearchFts5Store
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.notebook.DeckJumpCoordinator
import app.omkar.lockedin.nativeui.ui.notebook.Fts5IncrementalDiff
import app.omkar.lockedin.nativeui.ui.notebook.StarterSampleNoteFactory
import app.omkar.lockedin.nativeui.ui.notebook.TranscriptSegment
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.6.16 Phase 4 (G1–G6) pure-JVM deterministic verification suite:
 * - G2.1 Deck-jump race condition elimination (token guard, cross-folder async load, loading pill).
 * - G2.2 FTS5 freshness, incremental cold-start diff planner, batched transactions & SN-09 locked exclusion.
 * - G2.3 Accessibility semantic controls, contentDescription, stateDescription, liveRegion & reduced motion.
 * - G4.1 Pre-seeded starter sample note, streamlined onboarding, ThemeAwareSpotlightOverlay + RichTooltip.
 * - G4.2 ActionableEmptyState across all 4 required scenarios (no notes, no search results, no AI key, paused downloads).
 * - G6 Version 3.6.16 / versionCode 411, CHANGELOG entry & ProGuard hard pins untouched.
 */
class V3616SearchA11yFirstSessionTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    private fun stripComments(src: String): String = src
        .replace(Regex("""/\*[\s\S]*?\*/"""), "")
        .replace(Regex("""//.*"""), "")

    @Test
    fun g2DeckJumpCoordinatorAndSourceEliminateRaceConditions() {
        assertEquals(0, DeckJumpCoordinator.resolveSafePageIndex(-3, 5))
        assertEquals(4, DeckJumpCoordinator.resolveSafePageIndex(99, 5))
        assertEquals(0, DeckJumpCoordinator.resolveSafePageIndex(2, 0))

        // Different deck always waits for deck load before jumping.
        val diffDeck = DeckJumpCoordinator.resolveJump(
            activeDeckId = "deck_old",
            activePageIndex = 0,
            targetDeckId = "deck_new",
            targetPageIndex = 3,
            targetPageCount = 6,
            isTargetPageHydrated = true
        )
        assertTrue(diffDeck.requiresAsyncLoad)
        assertEquals(3, diffDeck.safePageIndex)

        // Same deck with unhydrated target page also waits for load.
        val unhydratedSame = DeckJumpCoordinator.resolveJump(
            activeDeckId = "deck_same",
            activePageIndex = 0,
            targetDeckId = "deck_same",
            targetPageIndex = 4,
            targetPageCount = 8,
            isTargetPageHydrated = false
        )
        assertTrue(unhydratedSame.requiresAsyncLoad)

        // Same deck with hydrated target page jumps immediately.
        val hydratedSame = DeckJumpCoordinator.resolveJump(
            activeDeckId = "deck_same",
            activePageIndex = 0,
            targetDeckId = "deck_same",
            targetPageIndex = 2,
            targetPageCount = 8,
            isTargetPageHydrated = true
        )
        assertFalse(hydratedSame.requiresAsyncLoad)
        assertEquals(2, hydratedSame.safePageIndex)

        assertTrue(DeckJumpCoordinator.isLatestToken(5L, 5L))
        assertFalse(DeckJumpCoordinator.isLatestToken(4L, 5L))

        val vmSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt"
        ).readText()
        assertTrue(vmSrc.contains("fun openNotebookDeckAtPage("))
        assertTrue(vmSrc.contains("DeckJumpCoordinator.isLatestToken(token, deckJumpToken.get())"))
        assertTrue(vmSrc.contains("isDeckSwitching = true"))
        assertTrue(vmSrc.contains("isDeckSwitching = false"))

        val nbSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        // Both search jump sites must use openNotebookDeckAtPage / onOpenDeckAtPage instead of fire-and-forget pair.
        assertFalse(nbSrc.contains("onOpenNotebookDeck(matchingDeck)\n                                            }\n                                            onJumpToPage(result.pageIndex)"))
        assertFalse(nbSrc.contains("onOpenNotebookDeck(target)\n                                    onJumpToPage(pageIndex)"))
        assertTrue(nbSrc.contains("attachedVm.openNotebookDeckAtPage(result.deckId, result.pageIndex)"))
        assertTrue(nbSrc.contains("attachedVm.openNotebookDeckAtPage(deckId, pageIndex)"))
        assertTrue(nbSrc.contains("visible = uiState.isDeckSwitching"))
        assertTrue(nbSrc.contains("stateDescription = \"Loading notebook\""))
    }

    @Test
    fun g2Fts5IncrementalDiffLockedExclusionAndImmediateHooksVerified() {
        // 1,000-deck warm start with no edits produces a zero-write no-op plan.
        val existing = (1..1000).associate { "d$it" to 1000L + it }
        val unchanged = (1..1000).map { "d$it" to 1000L + it }
        assertTrue(Fts5IncrementalDiff.computePlan(existing, unchanged).isNoOp)

        // Modified, added, and deleted decks are isolated precisely.
        val current = unchanged.toMutableList().apply {
            removeAt(0) // delete d1
            this[0] = "d2" to 9999L // update d2
            add("d1001" to 5000L) // add d1001
        }
        val plan = Fts5IncrementalDiff.computePlan(existing, current)
        assertEquals(setOf("d2", "d1001"), plan.upsertDeckIds)
        assertEquals(setOf("d1"), plan.removeDeckIds)

        // SN-09: Locked note plaintext never enters Fts5NoteDoc.
        val secretPage = NotePage(
            pageId = "secret_p1",
            extraBlocks = listOf(ExtraBlock.TextBlock(id = "b1", content = "TOP_SECRET_QUANTUM_CODE_4455")),
            recognizedText = "SECRET_HWR_9988",
            pdfExtractedText = "SECRET_PDF_7766",
            transcriptSegments = listOf(TranscriptSegment(t0Ms = 0L, t1Ms = 1000L, text = "SECRET_AUDIO_3322")),
            updatedAtMs = 42L
        )
        val lockedDoc = Fts5NoteDoc.fromPage(
            deckId = "d_locked",
            deckTitle = "Private Diary Secret Title",
            pageIndex = 0,
            page = secretPage,
            isLocked = true,
            tags = listOf("secret-tag")
        )
        assertTrue(lockedDoc.isLocked)
        assertEquals(NoteSearchFts5Store.LOCKED_NOTE_LABEL, lockedDoc.title)
        assertEquals("", lockedDoc.markdown)
        assertEquals("", lockedDoc.transcript)
        assertEquals("", lockedDoc.pdfText)
        assertEquals("", lockedDoc.hwrText)
        assertEquals("", lockedDoc.tags)

        val unlockedDoc = Fts5NoteDoc.fromPage(
            deckId = "d_open",
            deckTitle = "Electrostatics",
            pageIndex = 0,
            page = secretPage,
            isLocked = false,
            tags = listOf("Physics")
        )
        assertFalse(unlockedDoc.isLocked)
        assertTrue(unlockedDoc.markdown.contains("TOP_SECRET_QUANTUM_CODE_4455"))
        assertTrue(unlockedDoc.transcript.contains("SECRET_AUDIO_3322"))
        assertTrue(unlockedDoc.pdfText.contains("SECRET_PDF_7766"))
        assertTrue(unlockedDoc.hwrText.contains("SECRET_HWR_9988"))

        val ftsSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/data/search/NoteSearchFts5Database.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/data/search/NoteSearchFts5Database.kt"
        ).readText()
        assertTrue(ftsSrc.contains("Fts5IncrementalDiff.computePlan("))
        assertTrue(ftsSrc.contains("Transactor.SQLiteTransactionType.IMMEDIATE"))
        assertTrue(ftsSrc.contains("if (doc.isLocked) LOCKED_NOTE_LABEL else doc.title"))
        assertTrue(ftsSrc.contains("if (doc.isLocked) \"\" else doc.markdown"))

        val storageSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt"
        ).readText()
        assertTrue(storageSrc.contains("onDeckSavedForSearch?.invoke(updated)"))
        assertTrue(storageSrc.contains("onDeckDeletedForSearch?.invoke(deck.id)"))

        val vmSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt"
        ).readText()
        assertTrue(vmSrc.contains("NotesStorage.onDeckDeletedForSearch ="))
        assertTrue(vmSrc.contains("searchFts5Store.upsertDeck(updated)"))
        assertTrue(vmSrc.contains("searchFts5Store.removeDeck(deck.id)"))
    }

    @Test
    fun g2AccessibilitySemanticControlsStateAnnouncementsAndReducedMotionVerified() {
        val firstWinSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/onboarding/FirstWinOnboardingSheet.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/onboarding/FirstWinOnboardingSheet.kt"
        ).readText()
        assertFalse("FirstWinOnboardingSheet must not use custom hapticClickable targets", firstWinSrc.contains("hapticClickable"))
        assertTrue(firstWinSrc.contains("Role.RadioButton"))
        assertTrue(firstWinSrc.contains("RadioButton("))
        assertTrue(firstWinSrc.contains("Role.Checkbox"))
        assertTrue(firstWinSrc.contains("Checkbox("))
        assertTrue(firstWinSrc.contains("activeStream.subjects.forEach"))
        assertTrue(firstWinSrc.contains("Button("))
        assertTrue(firstWinSrc.contains("OutlinedButton("))
        assertTrue(firstWinSrc.contains("TextButton("))

        val settingsSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt"
        ).readText()
        assertTrue(settingsSrc.contains("stateDescription = if (showPermissionHelp) \"Expanded\" else \"Collapsed\""))
        assertTrue(settingsSrc.contains("liveRegion = LiveRegionMode.Polite"))

        val senseiSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt"
        ).readText()
        assertTrue(senseiSrc.contains("Role.RadioButton"))
        assertTrue(senseiSrc.contains("stateDescription = badgeLabel"))
        assertTrue(senseiSrc.contains("liveRegion = LiveRegionMode.Polite"))
        assertTrue(senseiSrc.contains("if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessLow)"))

        val onboardingV2Src = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/onboarding/OnboardingV2.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/onboarding/OnboardingV2.kt"
        ).readText()
        assertTrue(onboardingV2Src.contains("reducedMotion = reducedMotion"))

        val wavySrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/components/LinearWavyProgressIndicator.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/components/LinearWavyProgressIndicator.kt"
        ).readText()
        assertTrue(wavySrc.contains("if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None"))

        // Zero web aria-label attributes anywhere in Android sources.
        val mainDir = resolveRepoFile(
            "src/main/java/app/omkar/lockedin",
            "android-twa/app/src/main/java/app/omkar/lockedin"
        )
        val ariaMatches = mainDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
            .filter { stripComments(it.readText()).contains("aria-label") }
            .map { it.name }
            .toList()
        assertTrue("Unexpected web aria-label attributes in Android source: $ariaMatches", ariaMatches.isEmpty())
    }

    @Test
    fun g4StarterNoteStreamlinedOnboardingSpotlightAndActionableEmptyStatesVerified() {
        val starter = StarterSampleNoteFactory.buildStarterDeck(nowMs = 123456L)
        assertEquals(StarterSampleNoteFactory.STARTER_DECK_ID, starter.id)
        assertEquals(StarterSampleNoteFactory.STARTER_FOLDER, starter.folderName)
        assertFalse(starter.isLocked)
        assertFalse(starter.isTrashed)
        assertTrue(starter.tags.contains("starter"))
        assertTrue(starter.pages.isNotEmpty())
        assertTrue(starter.pages.first().extraBlocks.isNotEmpty())

        val storageSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt"
        ).readText()
        assertTrue(storageSrc.contains("fun seedStarterNoteIfFirstLaunch("))
        assertTrue(storageSrc.contains("StarterSampleNoteFactory.buildStarterDeck()"))

        val mainSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt"
        ).readText()
        assertTrue(mainSrc.contains("streamlined = true"))
        assertTrue(mainSrc.contains("ai_studio_spotlight_seen_v1"))
        assertTrue(mainSrc.contains("ThemeAwareSpotlightOverlay("))
        assertTrue(mainSrc.contains("onOpenDeckAtPage ="))

        val spotlightSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/components/ThemeAwareSpotlightOverlay.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/components/ThemeAwareSpotlightOverlay.kt"
        ).readText()
        assertTrue(spotlightSrc.contains("fun ThemeAwareRichTooltipBox("))
        assertTrue(spotlightSrc.contains("RichTooltip("))
        assertTrue(spotlightSrc.contains("surfaceContainerHigh"))
        assertTrue(spotlightSrc.contains("onSurface"))

        // ActionableEmptyState enforced across all 4 required scenarios.
        val nbSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(nbSrc.contains("ActionableEmptyState("))
        assertTrue(nbSrc.contains("No matching notes found"))
        assertTrue(nbSrc.contains("\"Clear Filters\""))

        val powerUiSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotesPowerUi.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotesPowerUi.kt"
        ).readText()
        assertTrue(powerUiSrc.contains("ActionableEmptyState("))
        assertTrue(powerUiSrc.contains("\"Clear Filters\""))

        val aiSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt"
        ).readText()
        assertTrue(aiSrc.contains("ActionableEmptyState("))
        assertTrue(aiSrc.contains("Offline engine ready"))

        val senseiSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SenseiModelSettingsScreen.kt"
        ).readText()
        assertTrue(senseiSrc.contains("Download paused — partial progress saved"))
        assertTrue(senseiSrc.contains("actionLabel = \"Resume\""))

        val cloudSyncSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/settings/CloudSyncDialog.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/CloudSyncDialog.kt"
        ).readText()
        assertFalse(cloudSyncSrc.contains("?: \"Download failed\""))
    }

    @Test
    fun g6VersionChangelogAndProguardPinsAligned() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 415"))
        assertTrue(gradle.contains("versionName \"3.6.20\""))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.16]"))
        assertTrue(
            changelog.contains(
                "Phase 4: Search scale, accessibility task completion, and first-session friction reduction."
            )
        )
    }
}
