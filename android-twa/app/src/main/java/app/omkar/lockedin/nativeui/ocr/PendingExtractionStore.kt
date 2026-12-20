package app.omkar.lockedin.nativeui.ocr

import android.content.Context
import java.util.UUID
import androidx.core.content.edit

/**
 * Persists raw OCR text locally when the user is offline or has no BYOK key,
 * so nothing is lost and zero fake questions are ever generated.
 */
object PendingExtractionStore {
    private const val PREFS_NAME = "doc_import_pending_v1"
    private const val KEY_ITEMS = "pending_items_json"
    private const val MAX_ITEMS = 25

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun list(context: Context): List<PendingExtractionItem> =
        DocumentImportLogic.parsePendingItems(prefs(context).getString(KEY_ITEMS, null))
            .sortedByDescending { it.createdAtMs }

    fun enqueue(
        context: Context,
        purpose: DocumentImportPurpose,
        sourceLabel: String,
        rawOcrText: String,
        subjectHint: String,
        photoPath: String? = null
    ): PendingExtractionItem {
        val cleanText = DocumentImportLogic.normalizeOcrText(rawOcrText)
        val item = PendingExtractionItem(
            id = "pending_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            createdAtMs = System.currentTimeMillis(),
            purpose = purpose,
            sourceLabel = sourceLabel.trim().ifBlank { "Document" }.take(60),
            rawOcrText = cleanText,
            subjectHint = subjectHint.trim().ifBlank { "General" },
            photoPath = photoPath
        )
        val updated = (listOf(item) + list(context)).take(MAX_ITEMS)
        prefs(context).edit().putString(KEY_ITEMS, DocumentImportLogic.serializePendingItems(updated)).apply()
        return item
    }

    fun remove(context: Context, id: String) {
        val updated = list(context).filterNot { it.id == id }
        prefs(context).edit().putString(KEY_ITEMS, DocumentImportLogic.serializePendingItems(updated)).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit { remove(KEY_ITEMS) }
    }
}
