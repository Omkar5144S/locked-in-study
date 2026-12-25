package app.omkar.lockedin.nativeui.data

import android.content.Context
import androidx.core.content.edit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Honest sync result & diagnostics snapshot (Group C2 & C3).
 * Never reports "Synced" when any write failed.
 */
data class SyncRunResult(
    val attempted: Int = 0,
    val succeeded: Int = 0,
    val failed: Int = 0,
    val lastErrorCode: String = "",
    val lastErrorMessage: String = "",
    val lastFailedCollection: String = "",
    val finishedAtMs: Long = 0L
)

data class CollectionDiagnosticResult(
    val collection: String,
    val status: String,
    val detail: String = ""
)

class CollectionSyncException(
    val collection: String,
    cause: Throwable
) : RuntimeException("[$collection] ${cause.message.orEmpty()}", cause)

object SyncDiagnostics {

    const val PREFS_NAME = "lockedin_sync_diagnostics"
    private const val KEY_ATTEMPTED = "last_attempted"
    private const val KEY_SUCCEEDED = "last_succeeded"
    private const val KEY_FAILED = "last_failed"
    private const val KEY_ERROR_CODE = "last_error_code"
    private const val KEY_ERROR_MSG = "last_error_msg"
    private const val KEY_FAILED_COLLECTION = "last_failed_collection"
    private const val KEY_FINISHED_AT = "last_finished_at"

    const val HINT_PERMISSION_DENIED =
        "Cloud sync is temporarily unavailable — your data is saved locally"

    const val HINT_PERMISSION_DENIED_DETAIL =
        "Sync permission denied. Most common cause: Firebase App Check is enforced but the app is not registered for App Check. Fix: Console → App Check → register this app, then either turn enforcement OFF or set up App Check init (deferred to a later patch)."

    const val LOCAL_WRITE_DEBOUNCE_MS = 5_000L
    const val RECONNECT_DEBOUNCE_MS = 2_000L

    fun hintForError(code: String, rawMessage: String): String {
        val upper = code.uppercase(Locale.US)
        return when {
            upper.contains("PERMISSION_DENIED") || rawMessage.contains("PERMISSION_DENIED", ignoreCase = true) ->
                HINT_PERMISSION_DENIED
            upper.contains("UNAVAILABLE") || rawMessage.contains("offline", ignoreCase = true) ->
                "Device offline — queued for retry on reconnect"
            upper.contains("UNAUTHENTICATED") ->
                "Sign out and sign back in to refresh auth token"
            rawMessage.isNotBlank() -> rawMessage.take(96)
            else -> "Unknown sync error"
        }
    }

    fun formatStatus(result: SyncRunResult): String = when {
        result.failed > 0 -> {
            val code = result.lastErrorCode.ifBlank { "ERROR" }
            val hint = hintForError(code, result.lastErrorMessage)
            if (code.contains("PERMISSION_DENIED", ignoreCase = true)) {
                "Sync paused · $hint"
            } else {
                "Sync paused: $hint"
            }
        }
        result.attempted == 0 -> "Nothing to sync · just now"
        else -> "Synced · ${result.succeeded} docs · just now"
    }

    fun extractErrorCode(throwable: Throwable): String {
        val msg = throwable.message.orEmpty()
        return when {
            msg.contains("PERMISSION_DENIED", ignoreCase = true) -> "PERMISSION_DENIED"
            msg.contains("UNAUTHENTICATED", ignoreCase = true) -> "UNAUTHENTICATED"
            msg.contains("UNAVAILABLE", ignoreCase = true) -> "UNAVAILABLE"
            msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) -> "DEADLINE_EXCEEDED"
            msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) -> "RESOURCE_EXHAUSTED"
            else -> throwable.javaClass.simpleName.ifBlank { "ERROR" }
        }
    }

    fun extractFailedCollection(throwable: Throwable): String {
        var cur: Throwable? = throwable
        while (cur != null) {
            if (cur is CollectionSyncException) return cur.collection
            cur = cur.cause
        }
        val msg = throwable.message.orEmpty()
        val match = Regex("""^\[([a-zA-Z0-9_]+)]""").find(msg)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }

    fun formatCollectionReport(results: List<CollectionDiagnosticResult>): String =
        results.joinToString("\n") { r ->
            if (r.detail.isBlank()) "${r.collection}: ${r.status}"
            else "${r.collection}: ${r.status} (${r.detail.take(80)})"
        }

    fun record(context: Context, result: SyncRunResult) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putInt(KEY_ATTEMPTED, result.attempted)
            putInt(KEY_SUCCEEDED, result.succeeded)
            putInt(KEY_FAILED, result.failed)
            putString(KEY_ERROR_CODE, result.lastErrorCode)
            putString(KEY_ERROR_MSG, result.lastErrorMessage.take(240))
            putString(KEY_FAILED_COLLECTION, result.lastFailedCollection)
            putLong(KEY_FINISHED_AT, result.finishedAtMs)
        }
    }

    fun read(context: Context): SyncRunResult {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SyncRunResult(
            attempted = p.getInt(KEY_ATTEMPTED, 0),
            succeeded = p.getInt(KEY_SUCCEEDED, 0),
            failed = p.getInt(KEY_FAILED, 0),
            lastErrorCode = p.getString(KEY_ERROR_CODE, "").orEmpty(),
            lastErrorMessage = p.getString(KEY_ERROR_MSG, "").orEmpty(),
            lastFailedCollection = p.getString(KEY_FAILED_COLLECTION, "").orEmpty(),
            finishedAtMs = p.getLong(KEY_FINISHED_AT, 0L)
        )
    }

    fun formatTimestamp(ms: Long): String {
        if (ms <= 0L) return "Never"
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))
    }
}
