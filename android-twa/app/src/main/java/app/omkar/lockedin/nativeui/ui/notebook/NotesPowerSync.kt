package app.omkar.lockedin.nativeui.ui.notebook

import android.content.Context
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs

enum class NotesSyncState { SYNCED, SYNCING, OFFLINE, CONFLICT }

data class NotesSyncStatus(
    val state: NotesSyncState = NotesSyncState.OFFLINE,
    val lastSyncedAtMs: Long = 0L,
    val message: String = ""
)

data class PageMergeDecision(
    val pageId: String,
    val winner: String,
    val localStamp: Long,
    val remoteStamp: Long
)

data class DeckMergeResult(
    val pages: List<NotePage>,
    val decisions: List<PageMergeDecision>,
    val conflicts: Int
)

/**
 * Notebook cloud sync via Google Drive appDataFolder REST (no Drive SDK).
 *
 * All logic in the "pure" section below is stdlib-only and safe to call from a
 * local JVM unit test. Network/Context work lives exclusively in the suspend
 * transport functions, which are exercised on-device only. Debouncing is the
 * caller's (ViewModel's) responsibility.
 */
object NotesPowerSync {

    private const val NEAR_SIMULTANEOUS_WINDOW_MS = 2000L
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    // ---------- pure state + merge (stdlib only) ----------

    /** Sanitized appDataFolder file name for one deck. */
    fun syncFileName(deckId: String): String {
        val safeId = deckId.filter { c ->
            c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '_' || c == '-'
        }
        return "notes_sync_${safeId.ifEmpty { "unknown" }}.json.gz"
    }

    /** Effective per-page write stamp; legacy pages fall back to their deck stamp. */
    private fun effectiveStamp(page: NotePage, deck: NoteDeck): Long =
        if (page.updatedAtMs != 0L) page.updatedAtMs else deck.updatedAtMs

    /**
     * Last-write-wins per page keyed by [NotePage.pageId]. Local page order is
     * preserved; remote-only pages are appended after. Ties go to local.
     */
    fun mergeDecks(local: NoteDeck, remote: NoteDeck): DeckMergeResult {
        val remoteById = remote.pages.associateBy { it.pageId }
        val localIds = local.pages.map { it.pageId }.toSet()
        val merged = mutableListOf<NotePage>()
        val decisions = mutableListOf<PageMergeDecision>()
        var conflicts = 0

        for (localPage in local.pages) {
            val remotePage = remoteById[localPage.pageId]
            if (remotePage == null) {
                merged.add(localPage)
                continue
            }
            val localStamp = effectiveStamp(localPage, local)
            val remoteStamp = effectiveStamp(remotePage, remote)
            val remoteWins = remoteStamp > localStamp
            merged.add(if (remoteWins) remotePage else localPage)
            decisions.add(
                PageMergeDecision(
                    pageId = localPage.pageId,
                    winner = if (remoteWins) "remote" else "local",
                    localStamp = localStamp,
                    remoteStamp = remoteStamp
                )
            )
            if (localPage.updatedAtMs != 0L &&
                remotePage.updatedAtMs != 0L &&
                localPage.updatedAtMs != remotePage.updatedAtMs &&
                abs(localPage.updatedAtMs - remotePage.updatedAtMs) <= NEAR_SIMULTANEOUS_WINDOW_MS
            ) {
                conflicts++
            }
        }

        for (remotePage in remote.pages) {
            if (remotePage.pageId !in localIds) merged.add(remotePage)
        }

        return DeckMergeResult(pages = merged, decisions = decisions, conflicts = conflicts)
    }

    /** True only for a signed-in (non-guest) user with a cached Drive token. */
    fun isSyncAvailable(context: Context): Boolean =
        AccountMigrationManager.getSignedInEmail(context).isNotBlank() &&
            !AccountMigrationManager.isGuestMode(context) &&
            AccountMigrationManager.getCachedDriveAccessToken(context).isNotBlank()

    fun conflictSummary(result: DeckMergeResult): String =
        "${result.decisions.size} page(s) merged automatically; " +
            "${result.conflicts} near-simultaneous conflict(s)"

    fun statusLabel(state: NotesSyncState): String = when (state) {
        NotesSyncState.SYNCED -> "Synced"
        NotesSyncState.SYNCING -> "Syncing…"
        NotesSyncState.OFFLINE -> "Offline"
        NotesSyncState.CONFLICT -> "Conflicts"
    }

    /** Exact status label surfacing failure reason when offline/failed. */
    fun statusLabel(status: NotesSyncStatus): String = when (status.state) {
        NotesSyncState.OFFLINE -> status.message.trim().ifBlank { "Offline" }
        else -> statusLabel(status.state)
    }

    /**
     * Pure error classifier surfacing exact failure reasons instead of silent "Offline".
     * Inspects the full cause chain (cycle-safe, max depth 8) so wrapped IOExceptions
     * (e.g. `RuntimeException(UnknownHostException(...))`) return "Network unavailable".
     */
    fun classifySyncError(
        throwable: Throwable? = null,
        httpCode: Int = -1,
        authExpired: Boolean = false
    ): String {
        if (authExpired || httpCode == 401) return "Auth expired"
        if (httpCode == 403) return "PERMISSION_DENIED"
        var cur: Throwable? = throwable
        var depth = 0
        while (cur != null && depth < 8) {
            if (cur is java.net.UnknownHostException ||
                cur is java.net.ConnectException ||
                cur is java.net.SocketTimeoutException ||
                cur is java.net.NoRouteToHostException ||
                cur is java.io.IOException
            ) {
                return "Network unavailable"
            }
            val next = cur.cause
            if (next === cur) break
            cur = next
            depth++
        }
        cur = throwable
        depth = 0
        while (cur != null && depth < 8) {
            val lower = cur.message?.trim()?.lowercase().orEmpty()
            when {
                "401" in lower || "auth expired" in lower || "session expired" in lower ||
                    "unauthenticated" in lower || "re-authorize" in lower ||
                    "authorization required" in lower -> return "Auth expired"
                "403" in lower || "permission_denied" in lower || "permission denied" in lower ||
                    "forbidden" in lower -> return "PERMISSION_DENIED"
                "unable to resolve host" in lower || "network unavailable" in lower ||
                    "timeout" in lower || "timed out" in lower || "connection refused" in lower ||
                    "no address associated" in lower || "network is unreachable" in lower -> return "Network unavailable"
            }
            val next = cur.cause
            if (next === cur) break
            cur = next
            depth++
        }
        val msg = throwable?.message?.trim().orEmpty()
        return if (msg.isNotBlank()) msg.take(64) else "Sync unavailable"
    }

    /** Explains why [isSyncAvailable] returned false instead of generic "Offline / guest". */
    fun diagnoseUnavailableReason(context: Context): String = when {
        AccountMigrationManager.isGuestMode(context) -> "Guest mode"
        AccountMigrationManager.getSignedInEmail(context).isBlank() -> "Auth expired"
        AccountMigrationManager.getCachedDriveAccessToken(context).isBlank() -> "Auth expired"
        else -> "Sync unavailable"
    }

    // ---------- Drive transport (suspend, device-only) ----------

    private fun driveToken(context: Context): String =
        AccountMigrationManager.getCachedDriveAccessToken(context).trim()

    private fun unauthorized(context: Context): Nothing {
        AccountMigrationManager.clearDriveAccessToken(context)
        error("Auth expired (HTTP 401)")
    }

    private fun forbidden(): Nothing {
        error("PERMISSION_DENIED (HTTP 403)")
    }

    /** Newest matching file id in appDataFolder, or null when none exists. */
    private fun findDriveFileId(token: String, name: String, context: Context): String? {
        val listUrl = "$DRIVE_FILES_URL?spaces=appDataFolder&q=name%3D%27$name%27" +
            "&orderBy=modifiedTime%20desc&pageSize=1"
        val conn = (URL(listUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $token")
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = CONNECT_TIMEOUT_MS
        }
        return try {
            val code = conn.responseCode
            if (code == 401) unauthorized(context)
            if (code == 403) forbidden()
            if (code !in 200..299) error("Cloud notebook list failed (HTTP $code)")
            val json = JSONObject(conn.inputStream.bufferedReader(Charsets.UTF_8).readText())
            val files = json.optJSONArray("files")
            if (files != null && files.length() > 0) {
                files.optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    /** PATCH an existing file when present, otherwise create via multipart upload. */
    suspend fun uploadDeck(context: Context, deck: NoteDeck): Result<NotesSyncStatus> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = driveToken(context)
                if (token.isBlank()) error("Auth expired")
                val name = syncFileName(deck.id)
                val gzBytes = NotesStorage.gzipCompress(NotesStorage.serializeDeck(deck).toString())
                val existingId = findDriveFileId(token, name, context)

                if (existingId != null) {
                    val conn = (URL("$DRIVE_UPLOAD_URL/$existingId?uploadType=media").openConnection() as HttpURLConnection).apply {
                        requestMethod = "PATCH"
                        doOutput = true
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Content-Type", "application/octet-stream")
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                    }
                    try {
                        conn.outputStream.use { it.write(gzBytes) }
                        val code = conn.responseCode
                        if (code == 401) unauthorized(context)
                        if (code == 403) forbidden()
                        if (code !in 200..299) error("Cloud notebook upload failed (HTTP $code)")
                    } finally {
                        conn.disconnect()
                    }
                } else {
                    val boundary = "lockedin_notes_${System.currentTimeMillis()}"
                    val metadata = JSONObject().apply {
                        put("name", name)
                        put("parents", JSONArray(listOf("appDataFolder")))
                    }.toString()
                    val payload = ByteArrayOutputStream().apply {
                        write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n".toByteArray(Charsets.UTF_8))
                        write("--$boundary\r\nContent-Type: application/octet-stream\r\n\r\n".toByteArray(Charsets.UTF_8))
                        write(gzBytes)
                        write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                    }.toByteArray()
                    val conn = (URL("$DRIVE_UPLOAD_URL?uploadType=multipart").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        doOutput = true
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = READ_TIMEOUT_MS
                    }
                    try {
                        conn.outputStream.use { it.write(payload) }
                        val code = conn.responseCode
                        if (code == 401) unauthorized(context)
                        if (code == 403) forbidden()
                        if (code !in 200..299) error("Cloud notebook upload failed (HTTP $code)")
                    } finally {
                        conn.disconnect()
                    }
                }
                NotesSyncStatus(
                    state = NotesSyncState.SYNCED,
                    lastSyncedAtMs = System.currentTimeMillis(),
                    message = "Notebook synced to Cloud."
                )
            }
        }

    /** Download the newest matching archive; null when the file does not exist. */
    suspend fun downloadDeck(context: Context, deckId: String): Result<NoteDeck?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = driveToken(context)
                if (token.isBlank()) error("Auth expired")
                val fileId = findDriveFileId(token, syncFileName(deckId), context)
                    ?: return@runCatching null
                val conn = (URL("$DRIVE_FILES_URL/$fileId?alt=media").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                }
                val gzBytes = try {
                    val code = conn.responseCode
                    if (code == 401) unauthorized(context)
                    if (code == 403) forbidden()
                    if (code !in 200..299) error("Cloud notebook download failed (HTTP $code)")
                    conn.inputStream.readBytes()
                } finally {
                    conn.disconnect()
                }
                NotesStorage.deserializeDeck(NotesStorage.gzipDecompress(gzBytes))
            }
        }

    /** Three-way-free LWW convergence: merge remote into local, then push result. */
    suspend fun mergeFromCloud(context: Context, local: NoteDeck): Result<DeckMergeResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val remote = downloadDeck(context, local.id).getOrThrow()
                val result = if (remote == null) {
                    DeckMergeResult(pages = local.pages, decisions = emptyList(), conflicts = 0)
                } else {
                    mergeDecks(local, remote)
                }
                val converged = local.copy(
                    pages = result.pages,
                    updatedAtMs = System.currentTimeMillis()
                )
                uploadDeck(context, converged).getOrThrow()
                result
            }
        }

    /** Upload every deck in order; stop at the first failure. */
    suspend fun syncAllDecks(
        context: Context,
        decks: List<NoteDeck>
    ): Result<List<Pair<String, NotesSyncStatus>>> = withContext(Dispatchers.IO) {
        runCatching {
            val statuses = mutableListOf<Pair<String, NotesSyncStatus>>()
            for (deck in decks) {
                statuses.add(deck.id to uploadDeck(context, deck).getOrThrow())
            }
            statuses.toList()
        }
    }
}
