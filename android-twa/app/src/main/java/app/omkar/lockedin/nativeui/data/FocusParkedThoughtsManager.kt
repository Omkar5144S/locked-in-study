package app.omkar.lockedin.nativeui.data

import android.content.Context
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.FocusParkedThoughtEntity
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * v3.6.6 G2: Room-backed persistence & review workflow for Focus Timer parked thoughts.
 *
 * Thoughts are written immediately to `focus_parked_thoughts` so they survive app kill,
 * timer completion, and device reboot. They are NEVER synced to Firestore until the user
 * explicitly reviews and moves one into a note.
 */
object FocusParkedThoughtsManager {

    const val MAX_THOUGHT_LENGTH = 240

    fun formatAsMarkdownBullet(text: String): String = "- ${text.trim()}"

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMs))
    }

    suspend fun parkThought(
        db: AppDatabase,
        sessionId: String,
        text: String,
        noteId: String? = null,
        nowMs: Long = System.currentTimeMillis(),
        id: String = UUID.randomUUID().toString()
    ): FocusParkedThoughtEntity? {
        val cleanText = text.trim().take(MAX_THOUGHT_LENGTH)
        val cleanSession = sessionId.trim().ifBlank { "default_session" }
        if (cleanText.isEmpty()) return null
        val entity = FocusParkedThoughtEntity(
            id = id,
            sessionId = cleanSession,
            noteId = noteId,
            text = cleanText,
            createdAt = nowMs,
            status = FocusParkedThoughtEntity.STATUS_UNREVIEWED
        )
        db.focusParkedThoughtDao().insert(entity)
        return entity
    }

    suspend fun loadUnreviewedForSession(
        db: AppDatabase,
        sessionId: String
    ): List<FocusParkedThoughtEntity> =
        db.focusParkedThoughtDao().getUnreviewedForSession(sessionId.ifBlank { "default_session" })

    suspend fun loadAllUnreviewed(db: AppDatabase): List<FocusParkedThoughtEntity> =
        db.focusParkedThoughtDao().getAllUnreviewed()

    suspend fun countUnreviewed(db: AppDatabase): Int =
        db.focusParkedThoughtDao().countUnreviewed()

    suspend fun loadInbox(db: AppDatabase): List<FocusParkedThoughtEntity> =
        db.focusParkedThoughtDao().getInbox()

    /**
     * Marks a thought as moved into a note and appends it as a Markdown bullet on the active
     * (or most recently updated) note deck page. Creates an "Inbox" note if none exists.
     */
    suspend fun moveToCurrentNote(
        context: Context,
        db: AppDatabase,
        thought: FocusParkedThoughtEntity,
        targetDeckId: String? = null
    ): String = withContext(Dispatchers.IO) {
        val bullet = formatAsMarkdownBullet(thought.text)
        val allDecks = runCatching {
            NotesStorage.loadAllExistingDecks(context, hydrateAllPages = false)
                .sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())

        val targetDeck = (targetDeckId?.let { id -> allDecks.firstOrNull { it.id == id } }
            ?: thought.noteId?.let { id -> allDecks.firstOrNull { it.id == id } }
            ?: allDecks.firstOrNull())
            ?: NotesStorage.createDeck(context, folderName = "Physics", title = "Focus Thought Inbox")

        val hydrated = NotesStorage.hydrateDeckPage(targetDeck, targetDeck.safePageIndex)
        val page = hydrated.activePage
        val bulletBlock = ExtraBlock.TextBlock(
            x = 0.08f,
            y = (0.12f + (page.extraBlocks.size.coerceAtMost(8) * 0.09f)).coerceAtMost(0.84f),
            width = 0.84f,
            height = 0.08f,
            content = bullet
        )
        val updatedPage = page.copy(extraBlocks = page.extraBlocks + bulletBlock)
        val updatedPages = hydrated.pages.toMutableList().apply {
            set(hydrated.safePageIndex, updatedPage)
        }
        val updatedDeck = hydrated.copy(
            pages = updatedPages,
            updatedAtMs = System.currentTimeMillis()
        )
        NotesStorage.saveDeck(context, updatedDeck)
        db.focusParkedThoughtDao().updateStatus(
            id = thought.id,
            status = FocusParkedThoughtEntity.STATUS_MOVED_TO_NOTE,
            noteId = updatedDeck.id
        )
        updatedDeck.id
    }

    suspend fun keepForLater(db: AppDatabase, thoughtId: String) {
        db.focusParkedThoughtDao().updateStatus(
            id = thoughtId,
            status = FocusParkedThoughtEntity.STATUS_INBOX
        )
    }

    suspend fun discard(db: AppDatabase, thoughtId: String) {
        db.focusParkedThoughtDao().updateStatus(
            id = thoughtId,
            status = FocusParkedThoughtEntity.STATUS_DISCARDED
        )
    }
}
