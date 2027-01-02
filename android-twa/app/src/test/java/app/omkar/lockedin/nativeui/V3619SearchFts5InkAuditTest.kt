package app.omkar.lockedin.nativeui

import app.omkar.lockedin.data.search.Fts5NoteDoc
import app.omkar.lockedin.data.search.NoteSearchFts5Store
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.notebook.DeckJumpCoordinator
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.6.19 Phase 2 (G1–G6) pure-JVM deterministic verification suite:
 * - G1 Cross-deck search jump safety (waits for active deck match, cancels stale jump on open).
 * - G2 FTS5 cold-start off main thread (background priority, >500ms indicator, zero pre-state upsert loop)
 *      and immediate incremental triggers for insert/update/delete/trash/restore/rename/lock/unlock.
 * - G3 4-layer InkCanvasSurface default + BuildConfig.DEBUG-only legacy fallback,
 *      zero fast-changing state reads in outer drawWithCache, and LazyList key/contentType/remember compliance.
 * - G4 ActionableEmptyState wired for empty search results and AI Studio missing key/local model.
 * - G6 Version 3.6.19 / versionCode 414, CHANGELOG entry & ProGuard hard pins untouched.
 */
class V3619SearchFts5InkAuditTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    private fun stripComments(src: String): String = src
        .replace(Regex("""/\*[\s\S]*?\*/"""), "")
        .replace(Regex("""//.*"""), "")

    private fun extractBlockBody(src: String, openBraceIndex: Int): Pair<String, Int>? {
        if (openBraceIndex < 0 || openBraceIndex >= src.length || src[openBraceIndex] != '{') return null
        var depth = 0
        var i = openBraceIndex
        while (i < src.length) {
            when (src[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return src.substring(openBraceIndex + 1, i) to i
                }
            }
            i++
        }
        return null
    }

    private fun stripNestedCallbackBlocks(outerBody: String, callbackNames: Set<String>): String {
        val out = StringBuilder()
        var i = 0
        while (i < outerBody.length) {
            val matched = callbackNames.firstOrNull { name ->
                outerBody.startsWith(name, i) &&
                    (i == 0 || !outerBody[i - 1].isLetterOrDigit()) &&
                    outerBody.drop(i + name.length).trimStart().startsWith("{")
            }
            if (matched != null) {
                val braceIdx = outerBody.indexOf('{', i + matched.length)
                val extracted = extractBlockBody(outerBody, braceIdx)
                if (extracted != null) {
                    i = extracted.second + 1
                    continue
                }
            }
            out.append(outerBody[i])
            i++
        }
        return out.toString()
    }

    @Test
    fun g1SearchClickHandlerWaitsForTargetDeckBeforeJumping() {
        val diffDeck = DeckJumpCoordinator.resolveJump(
            activeDeckId = "deck_a",
            activePageIndex = 2,
            targetDeckId = "deck_b",
            targetPageIndex = 5,
            targetPageCount = 10,
            isTargetPageHydrated = true
        )
        assertTrue("Cross-deck jump must wait for async deck load", diffDeck.requiresAsyncLoad)
        assertEquals(5, diffDeck.safePageIndex)

        val nbSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(nbSrc.contains("var pendingSearchDeckJump by remember"))
        assertTrue(nbSrc.contains("LaunchedEffect(uiState.activeDeck?.id, pendingSearchDeckJump)"))
        assertTrue(nbSrc.contains("if (activeDeck.id == target.deckId)"))
        assertTrue(nbSrc.contains("pendingSearchDeckJump = DeckJumpCoordinator.DeckJumpTarget(result.deckId, result.pageIndex)"))
        assertTrue(nbSrc.contains("pendingSearchDeckJump = DeckJumpCoordinator.DeckJumpTarget(deckId, pageIndex)"))

        val vmSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt"
        ).readText()
        val openDeckIdx = vmSrc.indexOf("fun openNotebookDeck(deck: NoteDeck)")
        assertTrue(openDeckIdx >= 0)
        val openDeckBody = vmSrc.substring(openDeckIdx, (openDeckIdx + 400).coerceAtMost(vmSrc.length))
        assertTrue("openNotebookDeck must cancel stale cross-deck search jump", openDeckBody.contains("deckJumpJob?.cancel()"))
        assertTrue("openNotebookDeck must bump deckJumpToken", openDeckBody.contains("deckJumpToken.incrementAndGet()"))
    }

    @Test
    fun g2Fts5ColdStartOffMainAndIncrementalMutationTriggersVerified() {
        val ftsSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/data/search/NoteSearchFts5Database.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/data/search/NoteSearchFts5Database.kt"
        ).readText()
        assertTrue(ftsSrc.contains("val isIndexing: StateFlow<Boolean>"))
        assertTrue(ftsSrc.contains("THREAD_PRIORITY_BACKGROUND"))
        assertTrue(ftsSrc.contains("withContext(Dispatchers.IO)"))
        assertTrue(ftsSrc.contains("if (doc.isLocked) LOCKED_NOTE_LABEL else doc.title"))
        assertTrue(ftsSrc.contains("if (doc.isLocked) \"\" else doc.markdown"))

        // Verify SN-09 pre-match exclusion on lock.
        val lockedDoc = Fts5NoteDoc.fromPage(
            deckId = "locked_d",
            deckTitle = "Secret Notes",
            pageIndex = 0,
            page = NotePage(
                pageId = "p1",
                extraBlocks = listOf(ExtraBlock.TextBlock(id = "t1", content = "PRIVATE_PLAINTEXT_TOKEN")),
                recognizedText = "PRIVATE_HWR",
                pdfExtractedText = "PRIVATE_PDF"
            ),
            isLocked = true,
            tags = listOf("private")
        )
        assertTrue(lockedDoc.isLocked)
        assertEquals(NoteSearchFts5Store.LOCKED_NOTE_LABEL, lockedDoc.title)
        assertEquals("", lockedDoc.markdown)
        assertEquals("", lockedDoc.hwrText)
        assertEquals("", lockedDoc.pdfText)
        assertEquals("", lockedDoc.tags)

        val vmSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookViewModel.kt"
        ).readText()
        assertTrue(vmSrc.contains("val isSearchIndexing: Boolean = false"))
        assertTrue(vmSrc.contains("private fun launchLazyFts5Index("))
        assertTrue(vmSrc.contains("delay(500L)"))
        assertFalse(
            "Cold start must not run synchronous upsertDeck loop before emitting _state",
            vmSrc.contains("decks.forEach { runCatching { searchFts5Store.upsertDeck(it) } }")
        )

        // Check lock/unlock, trash, restore, rename, delete, move, tags wire directly to FTS5.
        val lockIdx = vmSrc.indexOf("fun setDeckLocked(")
        assertTrue(lockIdx >= 0)
        val lockBody = vmSrc.substring(lockIdx, (lockIdx + 1200).coerceAtMost(vmSrc.length))
        assertTrue("setDeckLocked must strip FTS5 before saving when locked", lockBody.indexOf("if (locked)") < lockBody.indexOf("NotesStorage.saveDeck"))
        assertTrue("setDeckLocked must call searchFts5Store.upsertDeck", lockBody.contains("searchFts5Store.upsertDeck(updated)"))
        assertTrue(vmSrc.contains("searchFts5Store.removeDeck(deck.id)"))
        assertTrue(vmSrc.contains("searchFts5Store.upsertDeck(restoredDeck)"))

        val renameIdx = vmSrc.indexOf("fun renameActiveDeck(")
        assertTrue(renameIdx >= 0)
        val renameBody = vmSrc.substring(renameIdx, (renameIdx + 800).coerceAtMost(vmSrc.length))
        assertTrue("renameActiveDeck must save & reindex on Dispatchers.IO", renameBody.contains("Dispatchers.IO"))
        assertTrue("renameActiveDeck must call searchFts5Store.upsertDeck", renameBody.contains("searchFts5Store.upsertDeck(updated)"))

        val nbSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(nbSrc.contains("if (uiState.isSearchIndexing)"))
        assertTrue(nbSrc.contains("\"Indexing notes...\""))
    }

    @Test
    fun g3FourLayerInkEnforcedNoDrawWithCacheLeaksAndLazyListKeysVerified() {
        val nbSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(nbSrc.contains("private const val USE_INK_CANVAS_SURFACE_V2 = true"))
        assertTrue(
            "Legacy InkRenderer fallback must be strictly gated behind BuildConfig.DEBUG",
            nbSrc.contains("} else if (app.omkar.lockedin.BuildConfig.DEBUG) {")
        )

        // Verify zero fast-changing viewport state reads in outer drawWithCache blocks.
        val inkCode = stripComments(
            resolveRepoFile(
                "src/main/java/app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt",
                "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt"
            ).readText()
        )
        val forbidden = listOf("panX", "panY", "scale", "activeStrokeRevision")
        Regex("""\bdrawWithCache\s*\{""").findAll(inkCode).forEach { match ->
            val openBrace = inkCode.indexOf('{', match.range.first)
            val extracted = extractBlockBody(inkCode, openBrace) ?: error("Unbalanced drawWithCache")
            val outer = stripNestedCallbackBlocks(extracted.first, setOf("onDrawBehind", "onDrawWithContent"))
            forbidden.forEach { stateName ->
                assertFalse(
                    "State '$stateName' leaked into outer drawWithCache builder",
                    Regex("""\b$stateName\b""").containsMatchIn(outer)
                )
            }
        }

        // Verify LazyList key + contentType compliance across HierarchyBrowserList, NotebookScreen & NotesPowerUi.
        val hierarchySrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/HierarchyBrowserList.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/HierarchyBrowserList.kt"
        ).readText()
        assertTrue(hierarchySrc.contains("key = { row -> row.nodeId }"))
        assertTrue(hierarchySrc.contains("contentType = { row -> row.rowType }"))
        assertTrue(hierarchySrc.contains("remember(row.nodeId)"))

        assertTrue(nbSrc.contains("contentType = { \"tagged_item\" }"))
        assertTrue(nbSrc.contains("contentType = { _, d -> if (d.isLocked) \"locked_deck\" else \"deck\" }"))
        assertTrue(nbSrc.contains("key = { idx -> activeDeckPages[idx].pageId }"))
        assertTrue(nbSrc.contains("contentType = { \"page_thumb\" }"))
        assertTrue(nbSrc.contains("contentType = { _, _ -> \"page_grid_tile\" }"))
        assertTrue(nbSrc.contains("contentType = { _, _ -> \"folder_card\" }"))

        val powerUiSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotesPowerUi.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotesPowerUi.kt"
        ).readText()
        assertTrue(powerUiSrc.contains("contentType = { \"search_hit\" }"))
        assertTrue(powerUiSrc.contains("contentType = { \"version_item\" }"))
    }

    @Test
    fun g4ActionableEmptyStatesWiredForSearchAndAiStudio() {
        val nbSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(nbSrc.contains("ActionableEmptyState("))
        assertTrue(nbSrc.contains("No matching notes found"))
        assertTrue(nbSrc.contains("\"Clear Filters\""))

        val aiSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt"
        ).readText()
        assertTrue(aiSrc.contains("if (!uiState.byokConfig.isConfigured && !isLocalModelReady)"))
        assertTrue(
            aiSrc.contains("Offline engine ready. Add an API key or download a local model to unlock cloud summaries.")
        )
    }

    @Test
    fun g6VersionChangelogAndProguardPinsAligned() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 417"))
        assertTrue(gradle.contains("versionName \"3.6.22\""))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.19]"))
        assertTrue(
            changelog.contains(
                "Phase 2: Search race condition fixed, FTS5 cold-start optimized, ink recomposition audited, and actionable empty states completed."
            )
        )
    }
}
