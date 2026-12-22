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
    val finishedAtMs: Long = 0L
)

object SyncDiagnostics {

    const val PREFS_NAME = "lockedin_sync_diagnostics"
    private const val KEY_ATTEMPTED = "last_attempted"
    private const val KEY_SUCCEEDED = "last_succeeded"
    private const val KEY_FAILED = "last_failed"
    private const val KEY_ERROR_CODE = "last_error_code"
    private const val KEY_ERROR_MSG = "last_error_msg"
    private const val KEY_FINISHED_AT = "last_finished_at"

    const val HINT_PERMISSION_DENIED =
        "Likely App Check enforcement ON — check Firebase Console → App Check → Firestore"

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
            "Sync failed: $code — $hint"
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

    fun record(context: Context, result: SyncRunResult) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putInt(KEY_ATTEMPTED, result.attempted)
            putInt(KEY_SUCCEEDED, result.succeeded)
            putInt(KEY_FAILED, result.failed)
            putString(KEY_ERROR_CODE, result.lastErrorCode)
            putString(KEY_ERROR_MSG, result.lastErrorMessage.take(240))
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
            finishedAtMs = p.getLong(KEY_FINISHED_AT, 0L)
        )
    }

    fun formatTimestamp(ms: Long): String {
        if (ms <= 0L) return "Never"
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))
    }
}
