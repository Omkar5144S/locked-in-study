package app.omkar.lockedin.nativeui.ui.notebook

import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure JVM logic for the Chapter Binder Loop Seal widget and Source Stamps (v3.5.14 G1–G3).
 *
 * Matching order (v3.5.13 G0.5 rec 2):
 * 1. PRIMARY: `card.sourcePageId == pageId`
 * 2. FALLBACK 1 (legacy): `card.sourcePageId.isNullOrBlank()` and `card.id == "nb_${stroke.id}"`
 *    for any stroke currently on the active page.
 * 3. FALLBACK 2 (legacy): `card.sourcePageId.isNullOrBlank()` and
 *    `card.id.startsWith("note_${notebookId}_p${pageIndex}_")`.
 *    Limitation: if pages were reordered after legacy card creation, index-based fallback may
 *    attribute the legacy card to the current occupant at `pageIndex`.
 */
object LoopSealLogic {
    const val PREFS_NAME = "lockedin_loop_seal_v1"
    const val MASTERY_MIN_REPS = 3

    fun lastOpenKey(notebookId: String): String = "loop_seal_last_open_ms_$notebookId"

    enum class SourceStampKind {
        CARD,
        ERROR_TAG,
        CLOZE,
        RETRO
    }

    data class MatchedPageCards(
        val cards: List<FlashcardItem>,
        val legacyMatchedCount: Int
    )

    data class LoopSealState(
        val strokeCount: Int,
        val blockCount: Int,
        val createdCount: Int,
        val dueCount: Int,
        val masteredCount: Int,
        val legacyMatchedCount: Int,
        val reviewedSinceLastOpenCount: Int,
        val lastOpenMs: Long,
        val matchedCards: List<FlashcardItem>,
        val reviewDeck: RevisionDeck?
    ) {
        val hasNote: Boolean get() = strokeCount > 0 || blockCount > 0
        val hasCard: Boolean get() = createdCount >= 1
        val hasReview: Boolean get() = dueCount >= 1
        val hasMastery: Boolean get() = masteredCount >= 1
        val masteryPercent: Int
            get() = if (createdCount == 0) 0
            else ((masteredCount * 100f) / createdCount).roundToInt().coerceIn(0, 100)
        val centerLabel: String?
            get() = if (createdCount > 0) createdCount.toString() else null
    }

    data class SourceStampTarget(
        val id: String,
        val sourceBlockId: String? = null,
        val strokeIds: List<String> = emptyList(),
        val kind: SourceStampKind,
        val cardCount: Int,
        val normLeft: Float,
        val normTop: Float,
        val normRight: Float,
        val normBottom: Float,
        val shouldPulse: Boolean = false,
        val masteryDeltaBadge: String? = null
    )

    data class StampAnchorPx(
        val x: Float,
        val y: Float
    )

    fun matchCardsForPage(
        allCards: List<FlashcardItem>,
        pageId: String,
        strokes: List<SharedStroke>,
        notebookId: String,
        pageIndex: Int
    ): MatchedPageCards {
        if (allCards.isEmpty()) return MatchedPageCards(emptyList(), 0)
        val cleanPageId = pageId.trim()
        val strokeIdSet = strokes.mapNotNull { it.id.trim().takeIf(String::isNotEmpty) }.toSet()
        val legacyPrefix = if (notebookId.isNotBlank() && pageIndex >= 0) {
            "note_${notebookId}_p${pageIndex}_"
        } else {
            null
        }
        val matched = ArrayList<FlashcardItem>()
        val seenIds = HashSet<String>()
        var legacyCount = 0

        for (card in allCards) {
            if (!seenIds.add(card.id)) continue
            val cardPageId = card.sourcePageId?.trim()?.takeIf(String::isNotEmpty)
            when {
                cardPageId != null && cleanPageId.isNotEmpty() && cardPageId == cleanPageId -> {
                    matched.add(card)
                }
                cardPageId == null && isLegacyStrokeMatch(card.id, strokeIdSet) -> {
                    matched.add(card)
                    legacyCount++
                }
                cardPageId == null && legacyPrefix != null && card.id.startsWith(legacyPrefix) -> {
                    matched.add(card)
                    legacyCount++
                }
            }
        }
        return MatchedPageCards(matched, legacyCount)
    }

    private fun isLegacyStrokeMatch(cardId: String, strokeIds: Set<String>): Boolean {
        if (!cardId.startsWith("nb_")) return false
        val strokeId = cardId.removePrefix("nb_")
        return strokeId.isNotEmpty() && strokeId in strokeIds
    }

    fun computeLoopSealState(
        allCards: List<FlashcardItem>,
        pageId: String,
        strokes: List<SharedStroke>,
        blocks: List<ExtraBlock>,
        notebookId: String,
        pageIndex: Int,
        nowMs: Long,
        lastOpenMs: Long = 0L,
        subject: String = "Notes",
        deckTitle: String = "From this page"
    ): LoopSealState {
        val match = matchCardsForPage(
            allCards = allCards,
            pageId = pageId,
            strokes = strokes,
            notebookId = notebookId,
            pageIndex = pageIndex
        )
        val matched = match.cards
        val dueCount = matched.count { it.dueAtMs <= nowMs }
        val masteredCount = matched.count { it.reps >= MASTERY_MIN_REPS }
        val reviewedSinceLastOpen = if (lastOpenMs > 0L) {
            matched.count { it.lastReviewedAtMs > lastOpenMs }
        } else {
            0
        }
        val reviewDeck = if (matched.isNotEmpty()) {
            RevisionDeck(
                deckId = "page_${notebookId.ifBlank { "note" }}_${pageId.ifBlank { "p$pageIndex" }}",
                title = deckTitle,
                subject = subject.ifBlank { "Notes" },
                cards = matched,
                updatedAtMs = nowMs
            )
        } else {
            null
        }
        return LoopSealState(
            strokeCount = strokes.size,
            blockCount = blocks.size,
            createdCount = matched.size,
            dueCount = dueCount,
            masteredCount = masteredCount,
            legacyMatchedCount = match.legacyMatchedCount,
            reviewedSinceLastOpenCount = reviewedSinceLastOpen,
            lastOpenMs = lastOpenMs,
            matchedCards = matched,
            reviewDeck = reviewDeck
        )
    }

    fun computeSourceStamps(
        matchedCards: List<FlashcardItem>,
        blocks: List<ExtraBlock>,
        strokes: List<SharedStroke>,
        lastOpenMs: Long
    ): List<SourceStampTarget> {
        val blocksById = blocks.associateBy { it.id }
        val strokesById = strokes.associateBy { it.id }
        val stamps = ArrayList<SourceStampTarget>()

        // 1. Group cards explicitly linked to a block on this page.
        val cardsByBlockId = linkedMapOf<String, MutableList<FlashcardItem>>()
        val remainingCards = ArrayList<FlashcardItem>()
        for (card in matchedCards) {
            val bid = card.sourceBlockId?.trim()?.takeIf(String::isNotEmpty)
            if (bid != null && bid in blocksById) {
                cardsByBlockId.getOrPut(bid) { mutableListOf() }.add(card)
            } else {
                remainingCards.add(card)
            }
        }

        // 2. Emit block-anchored stamps (cards, cloze, error tag, retro).
        val stampedBlockIds = HashSet<String>()
        for (block in blocks) {
            val linkedCards = cardsByBlockId[block.id].orEmpty()
            val isCloze = block is ExtraBlock.TextBlock && block.masks.isNotEmpty()
            val kind = when {
                linkedCards.isNotEmpty() -> SourceStampKind.CARD
                block is ExtraBlock.ErrorTagBlock -> SourceStampKind.ERROR_TAG
                block is ExtraBlock.RetroBlock -> SourceStampKind.RETRO
                isCloze -> SourceStampKind.CLOZE
                else -> null
            } ?: continue

            stampedBlockIds.add(block.id)
            val pulseCards = if (lastOpenMs > 0L) {
                linkedCards.filter { it.lastReviewedAtMs > lastOpenMs }
            } else {
                emptyList()
            }
            val shouldPulse = pulseCards.isNotEmpty()
            val deltaBadge = resolveMasteryDeltaBadge(pulseCards)

            stamps.add(
                SourceStampTarget(
                    id = "blk_${block.id}",
                    sourceBlockId = block.id,
                    strokeIds = block.strokeIds.map { it.toString() },
                    kind = kind,
                    cardCount = linkedCards.size,
                    normLeft = block.x.coerceIn(0f, 1f),
                    normTop = block.y.coerceIn(0f, 1f),
                    normRight = (block.x + block.width).coerceIn(0f, 1f),
                    normBottom = (block.y + block.height).coerceIn(0f, 1f),
                    shouldPulse = shouldPulse,
                    masteryDeltaBadge = deltaBadge
                )
            )
        }

        // 3. Group remaining cards linked to stroke groups (v3.5.13 sourceStrokeIds or legacy nb_<id>).
        val cardsByStrokeGroup = linkedMapOf<String, Pair<List<String>, MutableList<FlashcardItem>>>()
        for (card in remainingCards) {
            val explicitIds = card.sourceStrokeIds
                ?.mapNotNull { it.trim().takeIf(String::isNotEmpty) }
                ?.filter { it in strokesById }
                ?.distinct()
                ?.sorted()
                .orEmpty()
            val resolvedIds = if (explicitIds.isNotEmpty()) {
                explicitIds
            } else if (card.id.startsWith("nb_")) {
                val sid = card.id.removePrefix("nb_")
                if (sid in strokesById) listOf(sid) else emptyList()
            } else {
                emptyList()
            }
            if (resolvedIds.isEmpty()) continue
            val groupKey = resolvedIds.joinToString("|")
            cardsByStrokeGroup.getOrPut(groupKey) { resolvedIds to mutableListOf() }.second.add(card)
        }

        for ((groupKey, entry) in cardsByStrokeGroup) {
            val (ids, cards) = entry
            val bounds = computeStrokesNormalizedBounds(ids.mapNotNull { strokesById[it] }) ?: continue
            val pulseCards = if (lastOpenMs > 0L) {
                cards.filter { it.lastReviewedAtMs > lastOpenMs }
            } else {
                emptyList()
            }
            stamps.add(
                SourceStampTarget(
                    id = "stk_$groupKey",
                    sourceBlockId = null,
                    strokeIds = ids,
                    kind = SourceStampKind.CARD,
                    cardCount = cards.size,
                    normLeft = bounds.left,
                    normTop = bounds.top,
                    normRight = bounds.right,
                    normBottom = bounds.bottom,
                    shouldPulse = pulseCards.isNotEmpty(),
                    masteryDeltaBadge = resolveMasteryDeltaBadge(pulseCards)
                )
            )
        }

        return stamps
    }

    private fun resolveMasteryDeltaBadge(pulseCards: List<FlashcardItem>): String? {
        if (pulseCards.isEmpty()) return null
        return if (pulseCards.any { it.reps >= MASTERY_MIN_REPS }) "→ M" else "+1"
    }

    data class NormalizedBounds(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    )

    fun computeStrokesNormalizedBounds(strokes: List<SharedStroke>): NormalizedBounds? {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var found = false
        for (stroke in strokes) {
            for (pt in stroke.points) {
                if (!pt.x.isFinite() || !pt.y.isFinite()) continue
                minX = min(minX, pt.x)
                minY = min(minY, pt.y)
                maxX = max(maxX, pt.x)
                maxY = max(maxY, pt.y)
                found = true
            }
        }
        if (!found) return null
        return NormalizedBounds(
            left = minX.coerceIn(0f, 1f),
            top = minY.coerceIn(0f, 1f),
            right = maxX.coerceIn(0f, 1f),
            bottom = maxY.coerceIn(0f, 1f)
        )
    }

    /**
     * Positions a source stamp 8dp to the right of the source bounds and 4dp down from the top,
     * clamping safely inside the container so blocks near the right or top edge never clip.
     */
    fun computeStampAnchorPx(
        sourceLeftPx: Float,
        sourceTopPx: Float,
        sourceRightPx: Float,
        sourceBottomPx: Float,
        containerWidthPx: Float,
        containerHeightPx: Float,
        gapPx: Float,
        topOffsetPx: Float,
        stampWidthPx: Float,
        stampHeightPx: Float,
        edgeMarginPx: Float = 4f
    ): StampAnchorPx {
        val maxX = (containerWidthPx - stampWidthPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val maxY = (containerHeightPx - stampHeightPx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        val preferredX = sourceRightPx + gapPx
        val clampedX = if (preferredX + stampWidthPx <= containerWidthPx - edgeMarginPx) {
            preferredX.coerceIn(edgeMarginPx, maxX)
        } else {
            // Fall back just inside the right edge (or left of source if room exists).
            val leftCandidate = sourceLeftPx - gapPx - stampWidthPx
            if (leftCandidate >= edgeMarginPx) leftCandidate.coerceIn(edgeMarginPx, maxX)
            else maxX
        }
        val preferredY = sourceTopPx + topOffsetPx
        val clampedY = preferredY.coerceIn(edgeMarginPx, maxY)
        return StampAnchorPx(x = clampedX, y = clampedY)
    }
}
