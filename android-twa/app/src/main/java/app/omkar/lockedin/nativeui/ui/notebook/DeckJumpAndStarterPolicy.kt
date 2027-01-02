package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage

/**
 * v3.6.16 G2.1: Pure-JVM deck-jump coordinator eliminating async race conditions when jumping
 * from a search result in a different deck (or folder).
 */
object DeckJumpCoordinator {
    data class DeckJumpTarget(
        val deckId: String,
        val pageIndex: Int
    )

    data class JumpResolution(
        val deckId: String,
        val safePageIndex: Int,
        val requiresAsyncLoad: Boolean
    )

    fun resolveSafePageIndex(requestedPageIndex: Int, pageCount: Int): Int {
        if (pageCount <= 0) return 0
        return requestedPageIndex.coerceIn(0, pageCount - 1)
    }

    fun shouldWaitForDeckLoad(
        activeDeckId: String?,
        activePageIndex: Int,
        isTargetPageHydrated: Boolean,
        targetDeckId: String,
        targetPageIndex: Int
    ): Boolean {
        if (activeDeckId == null || activeDeckId != targetDeckId) return true
        if (!isTargetPageHydrated) return true
        return activePageIndex != targetPageIndex && !isTargetPageHydrated
    }

    fun isLatestToken(token: Long, latestToken: Long): Boolean = token == latestToken

    fun resolveJump(
        activeDeckId: String?,
        activePageIndex: Int,
        targetDeckId: String,
        targetPageIndex: Int,
        targetPageCount: Int,
        isTargetPageHydrated: Boolean
    ): JumpResolution {
        val safeIdx = resolveSafePageIndex(targetPageIndex, targetPageCount)
        val wait = shouldWaitForDeckLoad(
            activeDeckId = activeDeckId,
            activePageIndex = activePageIndex,
            isTargetPageHydrated = isTargetPageHydrated,
            targetDeckId = targetDeckId,
            targetPageIndex = safeIdx
        )
        return JumpResolution(
            deckId = targetDeckId,
            safePageIndex = safeIdx,
            requiresAsyncLoad = wait
        )
    }
}

/**
 * v3.6.16 G2.2: Pure-JVM diff planner for incremental FTS5 sync so cold starts on 1,000+ note
 * libraries never wipe and rebuild already-indexed rows.
 */
object Fts5IncrementalDiff {
    data class IncrementalPlan(
        val upsertDeckIds: Set<String>,
        val removeDeckIds: Set<String>
    ) {
        val isNoOp: Boolean get() = upsertDeckIds.isEmpty() && removeDeckIds.isEmpty()
    }

    fun computePlan(
        existingDeckMaxUpdatedMs: Map<String, Long>,
        currentDecks: List<Pair<String, Long>>
    ): IncrementalPlan {
        val currentMap = currentDecks.toMap()
        val removeIds = existingDeckMaxUpdatedMs.keys - currentMap.keys
        val upsertIds = LinkedHashSet<String>()
        for ((deckId, updatedAtMs) in currentDecks) {
            val indexedAt = existingDeckMaxUpdatedMs[deckId]
            if (indexedAt == null || updatedAtMs > indexedAt) {
                upsertIds.add(deckId)
            }
        }
        return IncrementalPlan(upsertDeckIds = upsertIds, removeDeckIds = removeIds)
    }
}

/**
 * v3.6.16 G4.1: Pre-seeded starter study note created once on fresh install (Notion starter-content
 * pattern) so the app never feels empty and search/editor/AI citations work immediately.
 */
object StarterSampleNoteFactory {
    const val STARTER_DECK_ID = "starter_welcome_note_v1"
    const val STARTER_FOLDER = "Physics"
    const val STARTER_TITLE = "Welcome — Quick Start Note"
    const val PREF_KEY_SAMPLE_SEEDED = "sample_note_seeded_v1"

    fun buildStarterDeck(nowMs: Long = System.currentTimeMillis()): NoteDeck {
        val page = NotePage(
            pageId = "${STARTER_DECK_ID}_p1",
            extraBlocks = listOf(
                ExtraBlock.TextBlock(
                    id = "${STARTER_DECK_ID}_b1",
                    x = 0.08f,
                    y = 0.08f,
                    width = 0.84f,
                    content = "Quick Start Guide: Draw with the pen, import PDFs, or type notes here. Everything saves offline on your device.",
                    fontSizeSp = 15f
                ),
                ExtraBlock.TextBlock(
                    id = "${STARTER_DECK_ID}_b2",
                    x = 0.08f,
                    y = 0.28f,
                    width = 0.84f,
                    content = "Search & Revision: Use Search to jump straight to any unlocked note or formula. Optional cloud sync and AI keys can wait until you want them.",
                    fontSizeSp = 14f
                ),
                ExtraBlock.FormulaBlock(
                    id = "${STARTER_DECK_ID}_f1",
                    x = 0.08f,
                    y = 0.48f,
                    width = 0.60f,
                    latex = "F = m * a",
                    displayLatex = "F = ma (Newton's Second Law)"
                )
            ),
            updatedAtMs = nowMs,
            isHydrated = true
        )
        return NoteDeck(
            id = STARTER_DECK_ID,
            folderName = STARTER_FOLDER,
            title = STARTER_TITLE,
            pages = listOf(page),
            currentPageIndex = 0,
            updatedAtMs = nowMs,
            tags = listOf("starter", "guide"),
            isLocked = false,
            isTrashed = false
        )
    }
}
