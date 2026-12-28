package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Atomic GZIP store for SM-2 flashcard decks in `filesDir/revision-decks/{deckId}.json.gz`.
 */
object RevisionDeckStore {
    private const val DIR_NAME = "revision-decks"
    const val MISTAKE_DECK_ID = "mistakes"

    /**
     * Counts GZIP deck writes. Test instrumentation only: lets batching tests
     * prove that a batch of cards costs one write instead of one per card.
     */
    internal val deckWriteCount = AtomicInteger(0)

    private fun decksDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    private fun safeId(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9._-]+"), "_").trim('_').ifBlank { "default" }

    private fun deckFile(context: Context, deckId: String): File =
        File(decksDir(context), "${safeId(deckId)}.json.gz")

    fun loadDeck(context: Context, deckId: String): RevisionDeck? {
        val file = deckFile(context, deckId)
        if (!file.exists()) {
            val bak = File(file.parentFile, "${file.name}.bak")
            if (!bak.exists()) return null
        }
        return runCatching { deserializeDeck(readGzipText(file)) }.getOrNull()
    }

    fun loadAllDecks(context: Context): List<RevisionDeck> {
        val dir = decksDir(context)
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json.gz") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        return files.mapNotNull { file ->
            runCatching { deserializeDeck(readGzipText(file)) }.getOrNull()
        }
    }

    fun saveDeck(context: Context, deck: RevisionDeck) {
        val file = deckFile(context, deck.deckId)
        val updated = deck.copy(updatedAtMs = System.currentTimeMillis())
        writeGzipText(file, serializeDeck(updated).toString())
        runCatching { SyncRepository.notifyLocalWrite(context, "revision_deck:${deck.deckId}") }
    }

    /**
     * Adds one card to [deckId], creating the deck when absent. Dedupes on
     * [FlashcardItem.sourceId]: a card whose source is already tracked is not
     * added again. Returns true when the deck was written.
     */
    fun addAutoCard(
        context: Context,
        deckId: String,
        card: FlashcardItem,
        deckTitle: String = "Revision Deck",
        deckSubject: String = "All"
    ): Boolean {
        val existing = loadDeck(context, deckId)
        if (card.sourceId != null && existing?.cards?.any { it.sourceId == card.sourceId } == true) {
            return false
        }
        val merged = (existing?.cards.orEmpty() + card.copy(deckId = deckId))
        val deck = RevisionDeck(
            deckId = deckId,
            title = existing?.title ?: deckTitle,
            subject = existing?.subject ?: deckSubject,
            cards = merged
        )
        saveDeck(context, deck)
        return true
    }

    /**
     * Adds [cards] to [deckId] with one deck load and one GZIP write, creating the
     * deck when absent. Dedupes on [FlashcardItem.sourceId] against cards already
     * in the deck and within the batch itself. Returns the number of cards added.
     */
    suspend fun addAutoCardsBatch(
        context: Context,
        deckId: String,
        cards: List<FlashcardItem>,
        deckTitle: String = "Revision Deck",
        deckSubject: String = "All"
    ): Int = withContext(Dispatchers.IO) {
        if (cards.isEmpty()) return@withContext 0
        val existing = loadDeck(context, deckId)
        val seenSourceIds = existing?.cards.orEmpty().mapNotNull { it.sourceId }.toMutableSet()
        val added = ArrayList<FlashcardItem>(cards.size)
        for (card in cards) {
            val sourceId = card.sourceId
            if (sourceId != null && !seenSourceIds.add(sourceId)) continue
            added += card.copy(deckId = deckId)
        }
        if (added.isEmpty()) return@withContext 0
        val deck = RevisionDeck(
            deckId = deckId,
            title = existing?.title ?: deckTitle,
            subject = existing?.subject ?: deckSubject,
            cards = existing?.cards.orEmpty() + added
        )
        saveDeck(context, deck)
        added.size
    }

    /**
     * Converts unresolved mistakes from [StudyHistoryStore.getAllFlaggedMistakes] into
     * `filesDir/revision-decks/mistakes.json.gz` without altering `isResolved` in StudyHistoryStore.
     * Preserves existing SM-2 scheduling state for already-tracked mistake cards.
     */
    fun syncMistakeRevisionDeck(
        context: Context,
        subjectFilter: String? = null
    ): RevisionDeck {
        val existing = loadDeck(context, MISTAKE_DECK_ID)
        val existingById = existing?.cards?.associateBy { it.id }.orEmpty()
        val summary = StudyHistoryStore.getAllFlaggedMistakes(context, subjectFilter = subjectFilter)
        val unresolved = summary.mistakes.filter { !it.isResolved }

        val mergedCards = unresolved.map { entry ->
            val cardId = "mistake_${entry.key.hashCode().toUInt()}"
            val prior = existingById[cardId]
            val parsed = splitMistakePromptAndAnswer(entry.note, entry.subject)
            prior?.copy(
                subject = entry.subject,
                front = parsed.first,
                back = parsed.second
            ) ?: FlashcardItem(
                id = cardId,
                deckId = MISTAKE_DECK_ID,
                subject = entry.subject,
                front = parsed.first,
                back = parsed.second,
                sourceTag = "Mistake Log • ${entry.dateKey}"
            )
        }
        val deck = RevisionDeck(
            deckId = MISTAKE_DECK_ID,
            title = if (subjectFilter.isNullOrBlank() || subjectFilter == "All") {
                "10-Min Mistake Revision"
            } else {
                "$subjectFilter Mistake Revision"
            },
            subject = subjectFilter ?: "All",
            cards = mergedCards
        )
        saveDeck(context, deck)
        return deck
    }

    /**
     * Builds or appends flashcards from selected Notebook items (text, cloze, formula, mindmap nodes)
     * into a subject revision deck.
     */
    fun createFlashcardsFromNotebookElements(
        context: Context,
        subject: String,
        elements: List<SharedStroke>,
        sourceNoteId: String? = null,
        sourcePageId: String? = null,
        sourceBlockId: String? = null
    ): RevisionDeck {
        val deckId = "notebook_${safeId(subject)}"
        val existing = loadDeck(context, deckId)
        val existingById = existing?.cards?.associateBy { it.id }?.toMutableMap() ?: mutableMapOf()
        val now = System.currentTimeMillis()
        val cleanNoteId = sourceNoteId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanPageId = sourcePageId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBlockId = sourceBlockId?.trim()?.takeIf { it.isNotEmpty() }

        elements.forEach { stroke ->
            val raw = stroke.text.trim()
            if (raw.isBlank()) return@forEach
            val cardId = "nb_${stroke.id}"
            val (front, back) = splitNotebookElementToCard(raw, stroke.shape, subject)
            if (!existingById.containsKey(cardId)) {
                val strokeIds = stroke.id.trim().takeIf { it.isNotEmpty() }?.let { listOf(it) }
                existingById[cardId] = FlashcardItem(
                    id = cardId,
                    deckId = deckId,
                    subject = subject,
                    front = front,
                    back = back,
                    sourceTag = "Notebook • ${stroke.shape.replaceFirstChar { it.uppercase() }}",
                    dueAtMs = now,
                    sourceNoteId = cleanNoteId,
                    sourcePageId = cleanPageId,
                    sourceBlockId = cleanBlockId,
                    sourceStrokeIds = strokeIds
                )
            }
        }

        val deck = RevisionDeck(
            deckId = deckId,
            title = "$subject Flashcards",
            subject = subject,
            cards = existingById.values.toList()
        )
        saveDeck(context, deck)
        return deck
    }

    /** Convenience card constructor aligned with RevisionDeckStore storage invariants. */
    fun newCard(
        deckId: String,
        subject: String,
        front: String,
        back: String,
        sourceTag: String = "Offline",
        sourceId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): FlashcardItem = app.omkar.lockedin.nativeui.study.OfflineStudyEngine.newCard(
        deckId = deckId,
        subject = subject,
        front = front,
        back = back,
        sourceTag = sourceTag,
        sourceId = sourceId,
        nowMs = nowMs
    )

    /** Appends generated offline cards (deduped by sourceId/front) to the subject notebook deck. */
    fun addOfflineCards(
        context: Context,
        subject: String,
        cards: List<FlashcardItem>
    ): Pair<RevisionDeck, Int> {
        val deckId = "notebook_${safeId(subject)}"
        val existing = loadDeck(context, deckId)
        val merged = existing?.cards?.toMutableList() ?: mutableListOf()
        val seenKeys = merged.mapNotNull { it.sourceId ?: it.front.lowercase() }.toMutableSet()
        var added = 0
        for (card in cards) {
            val key = card.sourceId ?: card.front.lowercase()
            if (seenKeys.add(key)) {
                merged.add(card.copy(deckId = deckId, subject = subject))
                added++
            }
        }
        val deck = RevisionDeck(
            deckId = deckId,
            title = "$subject Flashcards",
            subject = subject,
            cards = merged,
            updatedAtMs = System.currentTimeMillis()
        )
        saveDeck(context, deck)
        return deck to added
    }

    fun gradeCard(
        context: Context,
        deckId: String,
        cardId: String,
        grade: ReviewGrade,
        nowMs: Long = System.currentTimeMillis(),
        errorTag: ErrorReasonTag? = null
    ): RevisionDeck? {
        val deck = loadDeck(context, deckId) ?: return null
        val updatedCards = deck.cards.map { card ->
            if (card.id == cardId) {
                if (grade == ReviewGrade.AGAIN && errorTag != null) {
                    val tagged = ErrorTagSpacedReview.scheduleWrongCard(card, errorTag, nowMs)
                    ReviewScheduler.grade(tagged, grade, nowMs).copy(
                        errorTag = tagged.errorTag,
                        errorRetryStage = tagged.errorRetryStage
                    )
                } else {
                    ReviewScheduler.grade(card, grade, nowMs)
                }
            } else card
        }
        val updatedDeck = deck.copy(cards = updatedCards, updatedAtMs = nowMs)
        saveDeck(context, updatedDeck)
        return updatedDeck
    }

    private fun splitMistakePromptAndAnswer(note: String, subject: String): Pair<String, String> {
        val clean = note.trim()
        val separators = listOf("->", "=>", "::", "—", ":")
        for (sep in separators) {
            val idx = clean.indexOf(sep)
            if (idx > 4 && idx < clean.length - sep.length - 1) {
                val q = clean.substring(0, idx).trim()
                val a = clean.substring(idx + sep.length).trim()
                if (q.isNotBlank() && a.isNotBlank()) return q to a
            }
        }
        return "[$subject] Recall the fix / concept for:\n$clean" to clean
    }

    private fun splitNotebookElementToCard(raw: String, shape: String, subject: String): Pair<String, String> {
        if (shape == "cloze") {
            // Cloze items store "prompt || hidden" or "{{hidden}}"
            val parts = raw.split("||", limit = 2)
            if (parts.size == 2) {
                return "${parts[0].trim()} [ _____ ]" to parts[1].trim()
            }
        }
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (lines.size >= 2) {
            return lines.first() to lines.drop(1).joinToString("\n")
        }
        val eqIdx = raw.indexOf('=')
        if (eqIdx in 2 until raw.length - 1) {
            val lhs = raw.substring(0, eqIdx).trim()
            val rhs = raw.substring(eqIdx + 1).trim()
            return "$lhs = ?" to "$lhs = $rhs"
        }
        return "[$subject] Recall note:\n$raw" to raw
    }

    private fun serializeDeck(deck: RevisionDeck): JSONObject {
        val cardsArr = JSONArray()
        deck.cards.forEach { c ->
            cardsArr.put(JSONObject().apply {
                put("id", c.id)
                put("deckId", c.deckId)
                put("subject", c.subject)
                put("front", c.front)
                put("back", c.back)
                put("sourceTag", c.sourceTag)
                put("reps", c.reps)
                put("intervalMinutes", c.intervalMinutes)
                put("easeFactor", c.easeFactor)
                put("dueAtMs", c.dueAtMs)
                put("lastReviewedAtMs", c.lastReviewedAtMs)
                if (c.sourceId != null) put("sourceId", c.sourceId)
                if (c.sourceType != null) put("sourceType", c.sourceType)
                if (c.errorTag != null) put("errorTag", c.errorTag)
                if (c.errorRetryStage > 0) put("errorRetryStage", c.errorRetryStage)
                if (c.sourceNoteId != null) put("sourceNoteId", c.sourceNoteId)
                if (c.sourcePageId != null) put("sourcePageId", c.sourcePageId)
                if (c.sourceBlockId != null) put("sourceBlockId", c.sourceBlockId)
                if (!c.sourceStrokeIds.isNullOrEmpty()) {
                    val strokeIdsArr = JSONArray()
                    c.sourceStrokeIds.forEach { strokeIdsArr.put(it) }
                    put("sourceStrokeIds", strokeIdsArr)
                }
            })
        }
        return JSONObject().apply {
            put("deckId", deck.deckId)
            put("title", deck.title)
            put("subject", deck.subject)
            put("updatedAtMs", deck.updatedAtMs)
            put("cards", cardsArr)
        }
    }

    private fun deserializeDeck(jsonStr: String): RevisionDeck {
        val obj = JSONObject(jsonStr)
        val deckId = obj.optString("deckId", "default")
        val arr = obj.optJSONArray("cards") ?: JSONArray()
        val cards = buildList {
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                add(
                    FlashcardItem(
                        id = c.optString("id"),
                        deckId = c.optString("deckId", deckId),
                        subject = c.optString("subject", "General"),
                        front = c.optString("front"),
                        back = c.optString("back"),
                        sourceTag = c.optString("sourceTag", "Notebook"),
                        reps = c.optInt("reps", 0),
                        intervalMinutes = c.optLong("intervalMinutes", 0L),
                        easeFactor = c.optDouble("easeFactor", 2.5),
                        dueAtMs = c.optLong("dueAtMs", 0L),
                        lastReviewedAtMs = c.optLong("lastReviewedAtMs", 0L),
                        sourceId = c.optString("sourceId", "").ifBlank { null },
                        sourceType = c.optString("sourceType", "").ifBlank { null },
                        errorTag = c.optString("errorTag", "").ifBlank { null },
                        errorRetryStage = c.optInt("errorRetryStage", 0).coerceAtLeast(0),
                        sourceNoteId = c.optString("sourceNoteId", "").ifBlank { null },
                        sourcePageId = c.optString("sourcePageId", "").ifBlank { null },
                        sourceBlockId = c.optString("sourceBlockId", "").ifBlank { null },
                        sourceStrokeIds = c.optJSONArray("sourceStrokeIds")?.let { sArr ->
                            buildList {
                                for (j in 0 until sArr.length()) {
                                    val sid = sArr.optString(j, "").trim()
                                    if (sid.isNotEmpty()) add(sid)
                                }
                            }.ifEmpty { null }
                        }
                    )
                )
            }
        }
        return RevisionDeck(
            deckId = deckId,
            title = obj.optString("title", "Revision Deck"),
            subject = obj.optString("subject", "All"),
            cards = cards,
            updatedAtMs = obj.optLong("updatedAtMs", 0L)
        )
    }

    private fun writeGzipText(file: File, text: String) {
        deckWriteCount.incrementAndGet()
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmpFile = File(parent, "${file.name}.tmp")
        val bakFile = File(parent, "${file.name}.bak")
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        tmpFile.outputStream().use { fos ->
            fos.write(bos.toByteArray())
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        if (file.exists() && file.length() > 0L) {
            runCatching { file.copyTo(bakFile, overwrite = true) }
        }
        if (!tmpFile.renameTo(file)) {
            tmpFile.copyTo(file, overwrite = true)
            tmpFile.delete()
        }
    }

    private fun readGzipText(file: File): String {
        return try {
            GZIPInputStream(ByteArrayInputStream(file.readBytes())).use {
                it.bufferedReader(Charsets.UTF_8).readText()
            }
        } catch (primaryErr: Throwable) {
            val bakFile = File(file.parentFile, "${file.name}.bak")
            if (bakFile.exists() && bakFile.length() > 0L) {
                GZIPInputStream(ByteArrayInputStream(bakFile.readBytes())).use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                }
            } else {
                throw primaryErr
            }
        }
    }
}
