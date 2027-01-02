package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import app.omkar.lockedin.nativeui.security.LockedNoteAtRestCodec
import app.omkar.lockedin.nativeui.ui.math.MathExpressionEvaluator
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONArray
import org.json.JSONObject
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri

enum class NotebookCanvasFormat(val id: String, val label: String, val aspectRatio: Float?) {
    A4_PORTRAIT("a4_portrait", "A4 Portrait", 595f / 842f),
    A4_LANDSCAPE("a4_landscape", "A4 Landscape", 842f / 595f),
    A5_PORTRAIT("a5_portrait", "A5 Portrait", 420f / 595f),
    A5_LANDSCAPE("a5_landscape", "A5 Landscape", 595f / 420f),
    LETTER_PORTRAIT("letter_portrait", "Letter Portrait", 612f / 792f),
    LETTER_LANDSCAPE("letter_landscape", "Letter Landscape", 792f / 612f),
    LECTURE_16_9("lecture_16_9", "16:9 Lecture", 16f / 9f),
    FLASHCARD_COMPACT("flashcard_compact", "Compact Flashcard", 3f / 2f),
    INFINITE_BOARD("infinite_board", "Infinite Canvas Board", null);

    companion object {
        fun fromId(id: String): NotebookCanvasFormat =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: A4_PORTRAIT
    }
}

data class NotebookUserPreferences(
    val smartInkRefinement: Boolean = true,
    val autoConvertShapes: Boolean = false,
    val autoSolveMathEnabled: Boolean = true,
    val barrelPrimaryAction: String = "Eraser",
    val barrelHoldAction: String = "Lasso",
    val barrelSecondaryAction: String = "Pen ↔ Eraser",
    val barrelExtraAction: String = "Undo",
    val barrelDoubleTapAction: String = "Pen ↔ Eraser",
    val handsScrollPanOnly: Boolean = false,
    val defaultGridMode: WhiteboardGridMode = WhiteboardGridMode.DOTS,
    val defaultPaperBackgroundArgb: Long = 0L,
    val defaultStrokeThickness: Float = 4f,
    val defaultPalmGuard: Boolean = false,
    val customColorSwatches: List<Long> = emptyList()
)

data class SubjectFolderSummary(
    val name: String,
    val notebookCount: Int,
    val lastEditedMs: Long
)

data class NotePage(
    val pageId: String = UUID.randomUUID().toString(),
    val strokes: List<SharedStroke> = emptyList(),
    val redoStack: List<SharedStroke> = emptyList(),
    val isHydrated: Boolean = true,
    val rawJson: String? = null,
    /** R3 Step 2: handwriting recognition result cached for library search. Additive (old files default to ""). */
    val recognizedText: String = "",
    /** R3 Step 7: per-page write stamp used for last-write-wins merge. Additive (0 = legacy). */
    val updatedAtMs: Long = 0L,
    /** R3 Step 3: page audio attachment (path in mediaDir) and metadata. Additive. */
    val audioPath: String = "",
    val audioRecordedAtMs: Long = 0L,
    val audioDurationMs: Long = 0L,
    /** v3.4.1.1 G2: per-page template name (BLANK, RULED, GRID_SMALL, GRID_LARGE, DOT_GRID, CORNELL). */
    val template: String = "BLANK",
    /** v3.4.1.2 G2: typed mixed-mode overlay blocks (text, image, formula). Additive (old files default to empty). */
    val extraBlocks: List<ExtraBlock> = emptyList(),
    /** v3.6.3 G3/G4: extracted PDF text and timestamped audio transcript segments (no 3h cap). Additive. */
    val pdfExtractedText: String = "",
    val transcriptSegments: List<app.omkar.lockedin.nativeui.ui.notebook.TranscriptSegment> = emptyList(),
    /** v3.6.4 G3: Studio auto-format/meeting brief outputs stored separately with sourceHash. Additive. */
    val studioOutputs: Map<String, app.omkar.lockedin.nativeui.study.StudioPresetOutput> = emptyMap()
)

data class NoteDeck(
    val id: String = UUID.randomUUID().toString(),
    val folderName: String,
    val title: String,
    val pages: List<NotePage> = listOf(NotePage()),
    val currentPageIndex: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val coverAccentArgb: Long = 0xFF6366F1,
    val canvasFormat: NotebookCanvasFormat = NotebookCanvasFormat.A4_PORTRAIT,
    val defaultGridMode: WhiteboardGridMode = WhiteboardGridMode.DOTS,
    val paperBackgroundArgb: Long = 0L,
    val smartInkRefinement: Boolean = true,
    /** R2 Step 2 library fields (serde defaults keep old files readable). */
    val isFavourite: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAtMs: Long = 0L,
    val librarySortOrder: Int = 0,
    /** Transient (never serialized): on-disk .json.gz size filled by loaders. */
    val fileSizeBytes: Long = 0L,
    /** v3.6.3 G1/G2/G3: unlimited tags, lock flag, offline cover template, closure folder node id. Additive. */
    val tags: List<String> = emptyList(),
    val isLocked: Boolean = false,
    val coverTemplate: String = "AUTO",
    val coverImageUri: String = "",
    val folderNodeId: String = ""
) {
    val safePageIndex: Int
        get() = currentPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

    val activePage: NotePage
        get() = pages.getOrElse(safePageIndex) { NotePage() }

    val isInfiniteCanvas: Boolean
        get() = canvasFormat == NotebookCanvasFormat.INFINITE_BOARD
}

/** R2 Step 2: library deck ordering modes. Favourites always pin to the top. */
enum class LibrarySortMode { RECENT, NAME, SIZE, CUSTOM }

object NotesStorage {

    /** R2 Step 2: soft-deleted decks are purged after 30 days in trash. */
    const val TRASH_RETENTION_MS: Long = 30L * 24L * 60L * 60L * 1000L

    fun isTrashExpired(deck: NoteDeck, nowMs: Long): Boolean =
        deck.isTrashed && deck.trashedAtMs > 0L && (nowMs - deck.trashedAtMs) >= TRASH_RETENTION_MS

    /** Favourites first (pinned), then the requested mode ordering within each group. */
    fun sortDecksForLibrary(decks: List<NoteDeck>, mode: LibrarySortMode): List<NoteDeck> {
        val comparator = when (mode) {
            LibrarySortMode.RECENT -> compareByDescending<NoteDeck> { it.updatedAtMs }
            LibrarySortMode.NAME -> compareBy<NoteDeck> { it.title.lowercase() }
            LibrarySortMode.SIZE -> compareByDescending<NoteDeck> { it.fileSizeBytes }
            LibrarySortMode.CUSTOM -> compareBy<NoteDeck> { it.librarySortOrder }
                .thenByDescending { it.updatedAtMs }
        }
        val (favourites, rest) = decks.partition { it.isFavourite }
        return favourites.sortedWith(comparator) + rest.sortedWith(comparator)
    }
    val DEFAULT_FOLDERS = listOf("Physics", "Chemistry", "Maths", "Biology", "Informatics Practices")
    private const val DIR_NAME = "notebooks"
    private const val MEDIA_DIR_NAME = "media"
    private const val FOLDERS_META = "_folders.json.gz"
    private const val PREFS_NAME = "lockedin_notebook_prefs_v1"
    private const val KEY_SMART_INK = "smart_ink_refinement"
    private const val KEY_AUTO_CONVERT_SHAPES = "auto_convert_shapes"
    private const val KEY_AUTO_SOLVE_MATH = "auto_solve_math_enabled"
    private const val KEY_BARREL_PRIMARY = "barrel_primary_action"
    private const val KEY_BARREL_HOLD = "barrel_hold_action"
    private const val KEY_BARREL_SECONDARY = "barrel_secondary_action"
    private const val KEY_BARREL_EXTRA = "barrel_extra_action"
    private const val KEY_BARREL_DOUBLE_TAP = "barrel_double_tap_action"
    private const val KEY_HANDS_SCROLL_PAN_ONLY = "hands_scroll_pan_only"
    private const val KEY_DEFAULT_GRID = "default_grid_mode"
    private const val KEY_DEFAULT_PAPER_BG = "default_paper_background_argb"
    private const val KEY_DEFAULT_THICKNESS = "default_stroke_thickness"
    private const val KEY_DEFAULT_PALM_GUARD = "default_palm_guard"
    private const val KEY_CUSTOM_SWATCHES = "custom_color_swatches"

    fun loadNotebookPreferences(context: Context): NotebookUserPreferences {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val gridName = prefs.getString(KEY_DEFAULT_GRID, WhiteboardGridMode.DOTS.name) ?: WhiteboardGridMode.DOTS.name
        val gridMode = WhiteboardGridMode.entries.firstOrNull { it.name == gridName } ?: WhiteboardGridMode.DOTS
        val rawSwatches = prefs.getString(KEY_CUSTOM_SWATCHES, "") ?: ""
        val swatches = rawSwatches.split(',').mapNotNull { it.trim().toLongOrNull() }.distinct().take(12)
        val doubleTap = prefs.getString(KEY_BARREL_DOUBLE_TAP, "Pen ↔ Eraser") ?: "Pen ↔ Eraser"
        val hasAutoConvertKey = prefs.contains(KEY_AUTO_CONVERT_SHAPES)
        val autoConvertShapes = if (hasAutoConvertKey) {
            prefs.getBoolean(KEY_AUTO_CONVERT_SHAPES, false).also { saved ->
                if (saved) android.util.Log.d("NotesStorage", "auto_convert_shapes kept enabled from existing pref")
            }
        } else {
            false
        }
        return NotebookUserPreferences(
            smartInkRefinement = prefs.getBoolean(KEY_SMART_INK, true),
            autoConvertShapes = autoConvertShapes,
            autoSolveMathEnabled = prefs.getBoolean(KEY_AUTO_SOLVE_MATH, true),
            barrelPrimaryAction = prefs.getString(KEY_BARREL_PRIMARY, "Eraser") ?: "Eraser",
            barrelHoldAction = prefs.getString(KEY_BARREL_HOLD, "Lasso") ?: "Lasso",
            barrelSecondaryAction = prefs.getString(KEY_BARREL_SECONDARY, "Pen ↔ Eraser") ?: "Pen ↔ Eraser",
            barrelExtraAction = prefs.getString(KEY_BARREL_EXTRA, "Undo") ?: "Undo",
            barrelDoubleTapAction = doubleTap,
            handsScrollPanOnly = prefs.getBoolean(KEY_HANDS_SCROLL_PAN_ONLY, false),
            defaultGridMode = gridMode,
            defaultPaperBackgroundArgb = prefs.getLong(KEY_DEFAULT_PAPER_BG, 0L),
            defaultStrokeThickness = prefs.getFloat(KEY_DEFAULT_THICKNESS, 4f).coerceIn(1f, 24f),
            defaultPalmGuard = prefs.getBoolean(KEY_DEFAULT_PALM_GUARD, false),
            customColorSwatches = swatches
        )
    }

    fun saveNotebookPreferences(context: Context, prefsData: NotebookUserPreferences) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SMART_INK, prefsData.smartInkRefinement)
            .putBoolean(KEY_AUTO_CONVERT_SHAPES, prefsData.autoConvertShapes)
            .putBoolean(KEY_AUTO_SOLVE_MATH, prefsData.autoSolveMathEnabled)
            .putString(KEY_BARREL_PRIMARY, prefsData.barrelPrimaryAction)
            .putString(KEY_BARREL_HOLD, prefsData.barrelHoldAction)
            .putString(KEY_BARREL_SECONDARY, prefsData.barrelSecondaryAction)
            .putString(KEY_BARREL_EXTRA, prefsData.barrelExtraAction)
            .putString(KEY_BARREL_DOUBLE_TAP, prefsData.barrelDoubleTapAction)
            .putBoolean(KEY_HANDS_SCROLL_PAN_ONLY, prefsData.handsScrollPanOnly)
            .putString(KEY_DEFAULT_GRID, prefsData.defaultGridMode.name)
            .putLong(KEY_DEFAULT_PAPER_BG, prefsData.defaultPaperBackgroundArgb)
            .putFloat(KEY_DEFAULT_THICKNESS, prefsData.defaultStrokeThickness.coerceIn(1f, 24f))
            .putBoolean(KEY_DEFAULT_PALM_GUARD, prefsData.defaultPalmGuard)
            .putString(KEY_CUSTOM_SWATCHES, prefsData.customColorSwatches.take(12).joinToString(","))
            .apply()
    }

    private fun notebooksDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    fun mediaDir(context: Context): File =
        File(notebooksDir(context), MEDIA_DIR_NAME).apply { if (!exists()) mkdirs() }

    /**
     * Copies a picked photo URI into app-private `filesDir/notebooks/media/` so
     * temporary SAF/GetContent URI permissions never expire across reboots.
     */
    fun cachePhotoAttachment(context: Context, sourceUri: Uri, maxDimensionPx: Int = 1280): String? {
        val destFile = File(mediaDir(context), "img_${UUID.randomUUID()}.jpg")
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxDimensionPx * 2 ||
                    bounds.outHeight / sampleSize > maxDimensionPx * 2
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOpts)
                }
                if (decoded != null) {
                    val scale = min(
                        1f,
                        maxDimensionPx.toFloat() / max(decoded.width, decoded.height).coerceAtLeast(1)
                    )
                    val finalBmp = if (scale < 0.99f) {
                        val w = (decoded.width * scale).toInt().coerceAtLeast(1)
                        val h = (decoded.height * scale).toInt().coerceAtLeast(1)
                        decoded.scale(w, h, true).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else {
                        decoded
                    }
                    try {
                        destFile.outputStream().use { out ->
                            finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                        }
                    } finally {
                        finalBmp.recycle()
                    }
                    if (destFile.exists() && destFile.length() > 0L) {
                        return@runCatching destFile.absolutePath
                    }
                    destFile.delete()
                    return@runCatching null
                }
            }
            // Fallback raw stream copy if BitmapFactory could not decode bounds
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { out -> input.copyTo(out) }
            }
            if (destFile.exists() && destFile.length() > 0L) {
                destFile.absolutePath
            } else {
                destFile.delete()
                null
            }
        }.onFailure {
            if (destFile.exists()) destFile.delete()
        }.getOrNull()
    }

    /** Loads a downsampled ImageBitmap from a cached media file path (or fallback URI). */
    fun loadDownsampledImageBitmap(
        context: Context,
        pathOrUri: String,
        maxDimensionPx: Int = 640
    ): ImageBitmap? {
        if (pathOrUri.isBlank()) return null
        return runCatching {
            val file = File(pathOrUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (file.exists() && file.isFile) {
                BitmapFactory.decodeFile(file.absolutePath, bounds)
            } else {
                val uri = pathOrUri.toUri()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, bounds)
                }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimensionPx * 2 ||
                bounds.outHeight / sampleSize > maxDimensionPx * 2
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = if (file.exists() && file.isFile) {
                BitmapFactory.decodeFile(file.absolutePath, opts)
            } else {
                val uri = pathOrUri.toUri()
                context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, opts)
                }
            }
            bmp?.asImageBitmap()
        }.getOrNull()
    }

    private fun safeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }

    /** v3.6.13 G2: Reads deck archive, transparently decrypting locked-note envelopes at rest. */
    private fun readDeckText(context: Context, file: File): String {
        val raw = readGzipText(file)
        return if (LockedNoteAtRestCodec.isLockedEnvelope(raw)) {
            LockedNoteAtRestCodec.open(context, raw)
        } else {
            raw
        }
    }

    fun loadFolders(context: Context): List<String> {
        val dir = notebooksDir(context)
        val metaFile = File(dir, FOLDERS_META)
        val custom = if (metaFile.exists()) {
            runCatching {
                val json = readGzipText(metaFile)
                val arr = JSONArray(json)
                List(arr.length()) { i -> arr.optString(i).trim() }.filter { it.isNotBlank() }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return (DEFAULT_FOLDERS + custom).distinct()
    }

    fun addFolder(context: Context, folderName: String): List<String> {
        val clean = folderName.trim().take(32)
        if (clean.isBlank()) return loadFolders(context)
        val existing = loadFolders(context)
        if (clean in existing) return existing
        val updated = existing + clean
        val customOnly = updated.filterNot { it in DEFAULT_FOLDERS }
        val arr = JSONArray(customOnly)
        writeGzipText(File(notebooksDir(context), FOLDERS_META), arr.toString())
        return updated
    }

    fun countSavedNotebooks(context: Context): Int {
        val dir = notebooksDir(context)
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".json.gz") && f.name != FOLDERS_META }?.size ?: 0
    }

    fun loadFolderSummaries(context: Context): List<SubjectFolderSummary> {
        val dir = notebooksDir(context)
        val folders = loadFolders(context)
        return folders.map { folder ->
            val prefix = safeFileName(folder) + "__"
            val files = dir.listFiles { f -> f.isFile && f.name.startsWith(prefix) && f.name.endsWith(".json.gz") }
                .orEmpty()
            // R2 Step 2: trashed decks don't count toward the shelf.
            val liveFiles = files.filter { file ->
                runCatching { deserializeDeckActivePageOnly(readDeckText(context, file)) }.getOrNull()?.isTrashed != true
            }
            val count = if (liveFiles.isEmpty()) 1 else liveFiles.size
            val lastEdited = liveFiles.maxOfOrNull { it.lastModified() } ?: 0L
            SubjectFolderSummary(
                name = folder,
                notebookCount = count,
                lastEditedMs = lastEdited
            )
        }
    }

    fun createDeck(
        context: Context,
        folderName: String,
        title: String,
        coverAccentArgb: Long = 0xFF6366F1,
        canvasFormat: NotebookCanvasFormat = NotebookCanvasFormat.A4_PORTRAIT,
        defaultGridMode: WhiteboardGridMode = WhiteboardGridMode.DOTS,
        paperBackgroundArgb: Long = 0L,
        smartInkRefinement: Boolean = true
    ): NoteDeck {
        val cleanTitle = title.trim().ifBlank { "$folderName Notebook" }.take(48)
        val deck = NoteDeck(
            folderName = folderName,
            title = cleanTitle,
            pages = listOf(NotePage()),
            currentPageIndex = 0,
            updatedAtMs = System.currentTimeMillis(),
            coverAccentArgb = coverAccentArgb,
            canvasFormat = canvasFormat,
            defaultGridMode = defaultGridMode,
            paperBackgroundArgb = paperBackgroundArgb,
            smartInkRefinement = smartInkRefinement
        )
        saveDeck(context, deck)
        return deck
    }

    fun loadDecksForFolder(context: Context, folderName: String): List<NoteDeck> {
        val dir = notebooksDir(context)
        val prefix = safeFileName(folderName) + "__"
        val files = dir.listFiles { f -> f.isFile && f.name.startsWith(prefix) && f.name.endsWith(".json.gz") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        val loaded = files.mapNotNull { file ->
            runCatching { deserializeDeckActivePageOnly(readDeckText(context, file)) }.getOrNull()
                ?.copy(fileSizeBytes = file.length())
        }
        if (loaded.isNotEmpty()) {
            // R2 Step 2: purge expired trash; hide (but keep) recently trashed decks.
            // A folder whose decks are all trashed returns empty (no starter) so the
            // library can show its empty state / trash view.
            val nowMs = System.currentTimeMillis()
            loaded.filter { isTrashExpired(it, nowMs) }.forEach { deleteDeck(context, it) }
            return loaded.filterNot { it.isTrashed }
        }
        if (files.isNotEmpty()) {
            // Every archive failed to deserialize: starter recovery below.
        } else {
            val starter = NoteDeck(
                folderName = folderName,
                title = "$folderName Notes",
                pages = listOf(NotePage())
            )
            // Starter recovery: persist a fresh starter deck so the folder is usable.
            // The new random UUID never collides with (and therefore never
            // overwrites) any corrupt archive already on disk.
            saveDeck(context, starter)
            return listOf(starter)
        }
        val starter = NoteDeck(
            folderName = folderName,
            title = "$folderName Notes",
            pages = listOf(NotePage())
        )
        saveDeck(context, starter)
        return listOf(starter)
    }

    /** R2 Step 2: decks currently in trash for a folder (expired ones purged on load). */
    fun loadTrashedDecksForFolder(context: Context, folderName: String): List<NoteDeck> {
        val dir = notebooksDir(context)
        val prefix = safeFileName(folderName) + "__"
        val files = dir.listFiles { f -> f.isFile && f.name.startsWith(prefix) && f.name.endsWith(".json.gz") }
            .orEmpty()
        val loaded = files.mapNotNull { file ->
            runCatching { deserializeDeckActivePageOnly(readDeckText(context, file)) }.getOrNull()
                ?.copy(fileSizeBytes = file.length())
        }
        val nowMs = System.currentTimeMillis()
        loaded.filter { isTrashExpired(it, nowMs) }.forEach { deleteDeck(context, it) }
        return loaded.filter { it.isTrashed && !isTrashExpired(it, nowMs) }
            .sortedByDescending { it.trashedAtMs }
    }

    fun saveDeck(context: Context, deck: NoteDeck) {
        val dir = notebooksDir(context)
        val file = File(dir, "${safeFileName(deck.folderName)}__${safeFileName(deck.id)}.json.gz")
        val updated = deck.copy(updatedAtMs = System.currentTimeMillis())
        val json = serializeDeck(updated).toString()
        // v3.6.13 G2: locked decks are encrypted at rest before touching disk.
        val diskJson = if (updated.isLocked) {
            LockedNoteAtRestCodec.seal(context, updated.id, json)
        } else {
            json
        }
        // Atomic gzip swap happens first; the R3 hooks below run only against
        // the committed file so they can never corrupt the notebook write.
        writeGzipText(file, diskJson)
        runCatching { NotesPowerStore.updateIndexForDeck(context, updated) }
        if (updated.isLocked) {
            // Purge any legacy plaintext version snapshots for newly-locked notes.
            runCatching {
                val versionsDir = File(context.filesDir, "versions/${safeFileName(updated.id)}")
                if (versionsDir.exists()) versionsDir.deleteRecursively()
            }
        } else {
            runCatching { NotesPowerStore.snapshotDeck(context, updated, json) }
        }
        runCatching { onDeckSavedForSearch?.invoke(updated) }
    }

    /**
     * v3.6.9 G1 / v3.6.16 G2.2: Optional search-index callbacks wired by [NotebookViewModel]
     * to durable Room FTS5 (`NoteSearchFts5Store`) so `NotesStorage` never writes to the
     * deprecated RAM index.
     */
    @Volatile
    var onDeckSavedForSearch: ((NoteDeck) -> Unit)? = null

    @Volatile
    var onDeckDeletedForSearch: ((String) -> Unit)? = null

    @Volatile
    var onNotebooksClearedForSearch: (() -> Unit)? = null

    /**
     * v3.6.16 G4.1: Pre-seeds a single sample study note once on fresh install (Notion starter
     * pattern) so the library, editor, and search never open completely empty.
     */
    fun seedStarterNoteIfFirstLaunch(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(app.omkar.lockedin.nativeui.ui.notebook.StarterSampleNoteFactory.PREF_KEY_SAMPLE_SEEDED, false)) {
            return false
        }
        val existing = loadAllExistingDecks(context, hydrateAllPages = false)
        if (existing.isNotEmpty()) {
            prefs.edit()
                .putBoolean(app.omkar.lockedin.nativeui.ui.notebook.StarterSampleNoteFactory.PREF_KEY_SAMPLE_SEEDED, true)
                .apply()
            return false
        }
        val starter = app.omkar.lockedin.nativeui.ui.notebook.StarterSampleNoteFactory.buildStarterDeck()
        saveDeck(context, starter)
        prefs.edit()
            .putBoolean(app.omkar.lockedin.nativeui.ui.notebook.StarterSampleNoteFactory.PREF_KEY_SAMPLE_SEEDED, true)
            .apply()
        return true
    }

    /**
     * Read-only loader returning all non-trashed decks across every folder without creating
     * starter decks for empty folders. Used by lazy FTS5 indexing and cheat-sheet scans.
     */
    fun loadAllExistingDecks(context: Context, hydrateAllPages: Boolean = false): List<NoteDeck> {
        val dir = notebooksDir(context)
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".json.gz") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        val nowMs = System.currentTimeMillis()
        return files.mapNotNull { file ->
            runCatching {
                val raw = readDeckText(context, file)
                val deck = if (hydrateAllPages) deserializeDeck(raw) else deserializeDeckMetadataOnly(raw)
                deck?.takeIf { !it.isTrashed && !isTrashExpired(it, nowMs) }
            }.getOrNull()
        }
    }

    /**
     * Deletes every local notebook (deck files, folders meta, media contents) and resets the
     * search index. Used only by account deletion's explicit local-data tick.
     */
    fun clearAllNotebooks(context: Context) {
        val dir = notebooksDir(context)
        dir.listFiles()?.forEach { file ->
            when {
                file.isDirectory -> file.deleteRecursively()
                file.isFile -> file.delete()
            }
        }
        runCatching { NotesPowerStore.saveIndex(context, emptyList()) }
        runCatching { onNotebooksClearedForSearch?.invoke() }
        runCatching {
            val versionsDir = File(context.filesDir, "versions")
            if (versionsDir.exists()) versionsDir.deleteRecursively()
        }
    }

    fun deleteDeck(context: Context, deck: NoteDeck) {
        val file = File(notebooksDir(context), "${safeFileName(deck.folderName)}__${safeFileName(deck.id)}.json.gz")
        if (file.exists()) file.delete()
        runCatching {
            NotesPowerStore.saveIndex(
                context,
                NotesPowerStore.removeDeckEntries(NotesPowerStore.loadIndex(context), deck.id)
            )
        }
        runCatching { onDeckDeletedForSearch?.invoke(deck.id) }
        pruneOrphanedMedia(context)
    }

    /**
     * Garbage-collects unreferenced `.jpg` media files in `filesDir/notebooks/media/`
     * after a deck is deleted so orphaned photos and DPP pages do not leak storage.
     */
    fun pruneOrphanedMedia(context: Context): Int {
        val dir = notebooksDir(context)
        val media = mediaDir(context)
        val referenced = HashSet<String>()
        dir.listFiles { f -> f.isFile && f.name.endsWith(".json.gz") && f.name != FOLDERS_META }
            ?.forEach { deckFile ->
                runCatching { deserializeDeck(readDeckText(context, deckFile)) }.getOrNull()?.pages?.forEach { page ->
                    page.strokes.forEach { stroke ->
                        if (stroke.imageUri.isNotBlank()) {
                            referenced.add(stroke.imageUri)
                            referenced.add(File(stroke.imageUri).name)
                        }
                    }
                }
            }
        var deleted = 0
        media.listFiles { f -> f.isFile && f.extension.equals("jpg", ignoreCase = true) }?.forEach { file ->
            if (file.absolutePath !in referenced && file.name !in referenced) {
                if (file.delete()) deleted++
            }
        }
        return deleted
    }

    /**
     * Renders all pages of [deck] onto crisp A4 pages (595x842 pts) at 2x resolution
     * (`1190x1684` px) and writes the resulting PDF into `cacheDir/exports/`.
     */
    /** R2 Step 3: shareable PDF export options (0-based inclusive page range). */
    data class PdfExportOptions(
        val firstPage: Int = 0,
        val lastPage: Int = Int.MAX_VALUE,
        val includeTitlePage: Boolean = true,
        val includeRuledBackground: Boolean = false,
        val includePageNumbers: Boolean = true
    )

    /** R2 Step 3: coerces the requested page range into the deck's bounds. */
    fun resolveExportRange(totalPages: Int, options: PdfExportOptions): IntRange {
        val total = totalPages.coerceAtLeast(1)
        val first = options.firstPage.coerceIn(0, total - 1)
        val last = options.lastPage.coerceIn(first, total - 1)
        return first..last
    }

    /** R2 Step 3: `Physics-Electrostatics-2026-12-12.pdf` style export filename. */
    fun exportFileName(folderName: String, title: String, dateMs: Long): String {
        fun slug(raw: String): String =
            raw.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-')
        val folder = slug(folderName).ifBlank { "Notebook" }
        val name = slug(title).ifBlank { folder }
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(dateMs))
        return "$folder-$name-$date.pdf"
    }

    private fun renderPageToBitmap(
        context: Context,
        bmp: Bitmap,
        deck: NoteDeck,
        page: NotePage,
        pageIndex: Int,
        totalPages: Int,
        includePageNumbers: Boolean = true,
        includeRuledBackground: Boolean = false
    ) {
        val canvas = Canvas(bmp)
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        val bgColor = if (deck.paperBackgroundArgb != 0L) deck.paperBackgroundArgb.toInt() else "#101722".toColorInt()
        canvas.drawColor(bgColor)
        val luminance = (0.299f * Color.red(bgColor) + 0.587f * Color.green(bgColor) + 0.114f * Color.blue(bgColor)) / 255f
        val isLightPaper = luminance > 0.55f
        val gridRgb = if (isLightPaper) Color.rgb(40, 48, 66) else Color.rgb(255, 255, 255)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isLightPaper) 44 else 36, Color.red(gridRgb), Color.green(gridRgb), Color.blue(gridRgb))
            strokeWidth = 1.8f
        }
        when (deck.defaultGridMode) {
            WhiteboardGridMode.NONE -> Unit
            WhiteboardGridMode.DOTS -> {
                val step = 48f
                var gx = step
                while (gx < w) {
                    var gy = step
                    while (gy < h) {
                        canvas.drawCircle(gx, gy, 2.2f, gridPaint)
                        gy += step
                    }
                    gx += step
                }
            }
            WhiteboardGridMode.RULED -> {
                val step = 56f
                var gy = step * 1.5f
                while (gy < h) {
                    canvas.drawLine(0f, gy, w, gy, gridPaint)
                    gy += step
                }
            }
            WhiteboardGridMode.CORNELL -> {
                val headerY = h * 0.10f
                val summaryY = h * 0.84f
                val cueX = w * 0.27f
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(110, 239, 68, 68)
                    strokeWidth = 2.4f
                }
                canvas.drawLine(0f, headerY, w, headerY, accentPaint)
                canvas.drawLine(cueX, headerY, cueX, summaryY, accentPaint)
                canvas.drawLine(0f, summaryY, w, summaryY, accentPaint)
                val step = 52f
                var gy = headerY + step
                while (gy < summaryY) {
                    canvas.drawLine(cueX + 12f, gy, w - 16f, gy, gridPaint)
                    gy += step
                }
            }
            WhiteboardGridMode.SQUARE -> {
                val step = 48f
                var gx = step
                while (gx < w) {
                    canvas.drawLine(gx, 0f, gx, h, gridPaint)
                    gx += step
                }
                var gy = step
                while (gy < h) {
                    canvas.drawLine(0f, gy, w, gy, gridPaint)
                    gy += step
                }
            }
            WhiteboardGridMode.ISOMETRIC -> {
                val step = 56f
                val dy = (step * kotlin.math.tan(Math.toRadians(30.0))).toFloat()
                var gy = -h
                while (gy < h * 2f) {
                    canvas.drawLine(0f, gy, w, gy + w * kotlin.math.tan(Math.toRadians(30.0)).toFloat(), gridPaint)
                    canvas.drawLine(0f, gy, w, gy - w * kotlin.math.tan(Math.toRadians(30.0)).toFloat(), gridPaint)
                    gy += dy * 2f
                }
                var gx = step
                while (gx < w) {
                    canvas.drawLine(gx, 0f, gx, h, gridPaint)
                    gx += step
                }
            }
        }

        // Header watermark
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLightPaper) Color.argb(170, 55, 65, 81) else Color.argb(170, 200, 210, 230)
            textSize = 24f
        }
        canvas.drawText(
            "${deck.folderName} • ${deck.title} (Page ${pageIndex + 1}/$totalPages)",
            36f,
            38f,
            headerPaint
        )

        // R2 Step 3: consistent content margins. Strokes/photos/text below render
        // inside an inset box via a scaled transform (their *w/*h math is unchanged);
        // background grid + header above stay full-bleed.
        val marginX = 72f
        val marginTop = 64f
        val marginBottom = 72f
        val savedState = canvas.save()
        canvas.translate(marginX, marginTop)
        canvas.scale((w - marginX * 2f) / w, (h - marginTop - marginBottom) / h)
        if (includeRuledBackground) {
            val ruledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(if (isLightPaper) 44 else 36, Color.red(gridRgb), Color.green(gridRgb), Color.blue(gridRgb))
                strokeWidth = 1.8f
            }
            var ry = 56f
            while (ry < h) {
                canvas.drawLine(0f, ry, w, ry, ruledPaint)
                ry += 56f
            }
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()

        for (s in page.strokes) {
            val pts = s.points
            if (pts.isEmpty()) continue
            val baseColor = if (s.isEraser) bgColor else WhiteboardModel.calibrateInkColorForPaper(s.colorArgb, isLightPaper).toInt()
            val alphaInt = ((if (s.isEraser) 1f else s.alpha) * 255f).toInt().coerceIn(25, 255)
            val strokeColor = Color.argb(alphaInt, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            val widthPx = (s.thickness * 2.2f).coerceAtLeast(2f)

            if (s.shape == "photo" && s.imageUri.isNotBlank()) {
                val p = pts.first()
                val rx = p.x * w
                val ry = p.y * h
                val photoBmp = loadRawBitmapForPdf(context, s.imageUri, maxDimensionPx = 1400)
                if (photoBmp != null) {
                    val targetW = if (pts.size >= 2) {
                        ((pts.last().x - p.x).let { kotlin.math.abs(it) } * w).coerceAtLeast(160f)
                    } else {
                        (w * 0.65f).coerceIn(240f, w * 0.88f)
                    }
                    val aspect = photoBmp.height.toFloat() / photoBmp.width.coerceAtLeast(1).toFloat()
                    val targetH = (targetW * aspect).coerceIn(120f, h * 0.85f)
                    canvas.drawBitmap(photoBmp, null, RectF(rx, ry, rx + targetW, ry + targetH), Paint(Paint.FILTER_BITMAP_FLAG))
                    photoBmp.recycle()
                }
                continue
            }

            // R3 Step 4 — tape is an opaque band in PDF export as well.
            if (s.isTape || s.shape == "tape") {
                if (pts.size >= 2) {
                    val a = pts.first()
                    val b = pts.last()
                    fillPaint.color = strokeColor
                    fillPaint.alpha = 255
                    canvas.drawRect(
                        RectF(
                            minOf(a.x, b.x) * w, minOf(a.y, b.y) * h,
                            maxOf(a.x, b.x) * w, maxOf(a.y, b.y) * h
                        ),
                        fillPaint
                    )
                    fillPaint.alpha = 255
                }
                continue
            }

            if (s.shape == "text") {
                val p = pts.first()
                fillPaint.color = strokeColor
                fillPaint.textSize = (widthPx * 3.8f).coerceIn(30f, 64f)
                canvas.drawText(s.text, p.x * w, p.y * h, fillPaint)
                continue
            }

            if (s.shape == "plot") {
                val p0 = pts.first()
                val p1 = if (pts.size >= 2) pts.last() else NormalizedPoint(
                    (p0.x + 0.48f).coerceAtMost(0.96f),
                    (p0.y + 0.34f).coerceAtMost(0.94f)
                )
                val left = min(p0.x, p1.x) * w
                val top = min(p0.y, p1.y) * h
                val right = max(p0.x, p1.x) * w
                val bottom = max(p0.y, p1.y) * h
                val rect = RectF(left, top, right, bottom)

                fillPaint.color = Color.argb(220, 15, 22, 36)
                canvas.drawRoundRect(rect, 18f, 18f, fillPaint)
                strokePaint.pathEffect = null
                strokePaint.color = Color.argb(140, 129, 140, 248)
                strokePaint.strokeWidth = 2.5f
                canvas.drawRoundRect(rect, 18f, 18f, strokePaint)

                val midX = (left + right) * 0.5f
                val midY = (top + bottom) * 0.5f
                strokePaint.color = Color.argb(95, 203, 213, 225)
                strokePaint.strokeWidth = 1.8f
                canvas.drawLine(left + 12f, midY, right - 12f, midY, strokePaint)
                canvas.drawLine(midX, top + 12f, midX, bottom - 12f, strokePaint)

                val expr = s.text.ifBlank { "sin(x)" }
                val compiled = MathExpressionEvaluator.compile(expr)
                if (compiled != null && right - left > 20f && bottom - top > 20f) {
                    val plotPath = Path()
                    var started = false
                    val samples = 120
                    val minX = -5f
                    val maxX = 5f
                    val minY = -4f
                    val maxY = 4f
                    for (i in 0..samples) {
                        val wx = minX + (i.toFloat() / samples) * (maxX - minX)
                        val wy = compiled(wx.toDouble()).toFloat()
                        if (!wy.isFinite() || wy < minY * 3f || wy > maxY * 3f) {
                            started = false
                            continue
                        }
                        val sx = left + ((wx - minX) / (maxX - minX)) * (right - left)
                        val sy = (bottom - ((wy - minY) / (maxY - minY)) * (bottom - top)).coerceIn(top + 4f, bottom - 4f)
                        if (!started) {
                            plotPath.moveTo(sx, sy)
                            started = true
                        } else {
                            plotPath.lineTo(sx, sy)
                        }
                    }
                    strokePaint.color = strokeColor
                    strokePaint.strokeWidth = 3.5f
                    canvas.drawPath(plotPath, strokePaint)
                }

                fillPaint.color = Color.argb(230, 248, 250, 252)
                fillPaint.textSize = 22f
                canvas.drawText("y = $expr", left + 14f, top + 28f, fillPaint)
                continue
            }

            if (s.shape == "cloze") {
                val p0 = pts.first()
                val p1 = if (pts.size >= 2) pts.last() else NormalizedPoint(
                    (p0.x + 0.24f).coerceAtMost(0.96f),
                    (p0.y + 0.08f).coerceAtMost(0.94f)
                )
                val left = min(p0.x, p1.x) * w
                val top = min(p0.y, p1.y) * h
                val rw = (kotlin.math.abs(p1.x - p0.x) * w).coerceAtLeast(160f)
                val rh = (kotlin.math.abs(p1.y - p0.y) * h).coerceAtLeast(54f)
                val rect = RectF(left, top, left + rw, top + rh)
                fillPaint.color = Color.argb(65, 99, 102, 241)
                canvas.drawRoundRect(rect, 16f, 16f, fillPaint)
                strokePaint.pathEffect = null
                strokePaint.color = Color.argb(200, 129, 140, 248)
                strokePaint.strokeWidth = 2.5f
                canvas.drawRoundRect(rect, 16f, 16f, strokePaint)
                fillPaint.color = Color.argb(245, 248, 250, 252)
                fillPaint.textSize = 24f
                canvas.drawText(s.text.ifBlank { "[Cloze]" }, left + 16f, top + rh * 0.62f, fillPaint)
                continue
            }

            if (s.shape == "mindmap_hub" || s.shape == "mindmap_branch") {
                val p = pts.first()
                val label = s.text.ifBlank { if (s.shape == "mindmap_hub") "Hub" else "Branch" }
                fillPaint.textSize = if (s.shape == "mindmap_hub") 28f else 23f
                val textW = fillPaint.measureText(label)
                val padX = 22f
                val padY = 16f
                val bx = p.x * w - padX
                val by = p.y * h - fillPaint.textSize - padY
                val rect = RectF(bx, by, bx + textW + padX * 2f, by + fillPaint.textSize + padY * 2f)
                fillPaint.color = Color.argb(220, 17, 23, 38)
                canvas.drawRoundRect(rect, 22f, 22f, fillPaint)
                strokePaint.pathEffect = null
                strokePaint.color = strokeColor
                strokePaint.strokeWidth = if (s.shape == "mindmap_hub") 3.8f else 2.4f
                canvas.drawRoundRect(rect, 22f, 22f, strokePaint)
                fillPaint.color = strokeColor
                canvas.drawText(label, bx + padX, by + padY + fillPaint.textSize * 0.85f, fillPaint)
                continue
            }

            strokePaint.color = strokeColor
            strokePaint.strokeWidth = widthPx
            strokePaint.pathEffect = if (s.isDashed || s.shape == "dashed_line") {
                DashPathEffect(floatArrayOf(24f, 16f), 0f)
            } else null

            if (pts.size == 1) {
                fillPaint.color = strokeColor
                canvas.drawCircle(pts.first().x * w, pts.first().y * h, widthPx * 0.55f, fillPaint)
                continue
            }

            when (s.shape) {
                "line", "dashed_line", "arrow" -> {
                    val x0 = pts.first().x * w
                    val y0 = pts.first().y * h
                    val x1 = pts.last().x * w
                    val y1 = pts.last().y * h
                    canvas.drawLine(x0, y0, x1, y1, strokePaint)
                    if (s.shape == "arrow") {
                        val dx = (x1 - x0).toDouble()
                        val dy = (y1 - y0).toDouble()
                        if (hypot(dx, dy) > 6.0) {
                            val angle = kotlin.math.atan2(dy, dx)
                            val headLen = (widthPx * 3.2f).coerceIn(18f, 44f)
                            val wing = Math.toRadians(28.0)
                            val ax1 = x1 - (headLen * kotlin.math.cos(angle - wing)).toFloat()
                            val ay1 = y1 - (headLen * kotlin.math.sin(angle - wing)).toFloat()
                            val ax2 = x1 - (headLen * kotlin.math.cos(angle + wing)).toFloat()
                            val ay2 = y1 - (headLen * kotlin.math.sin(angle + wing)).toFloat()
                            canvas.drawLine(x1, y1, ax1, ay1, strokePaint)
                            canvas.drawLine(x1, y1, ax2, ay2, strokePaint)
                        }
                    }
                }
                "rectangle" -> {
                    val left = min(pts.first().x, pts.last().x) * w
                    val top = min(pts.first().y, pts.last().y) * h
                    val right = max(pts.first().x, pts.last().x) * w
                    val bottom = max(pts.first().y, pts.last().y) * h
                    canvas.drawRect(left, top, right, bottom, strokePaint)
                }
                "circle" -> {
                    val left = min(pts.first().x, pts.last().x) * w
                    val top = min(pts.first().y, pts.last().y) * h
                    val right = max(pts.first().x, pts.last().x) * w
                    val bottom = max(pts.first().y, pts.last().y) * h
                    canvas.drawOval(RectF(left, top, right, bottom), strokePaint)
                }
                "triangle" -> {
                    if (pts.size >= 3) {
                        path.reset()
                        path.moveTo(pts[0].x * w, pts[0].y * h)
                        path.lineTo(pts[1].x * w, pts[1].y * h)
                        path.lineTo(pts[2].x * w, pts[2].y * h)
                        path.close()
                        canvas.drawPath(path, strokePaint)
                    }
                }
                else -> {
                    path.reset()
                    path.moveTo(pts.first().x * w, pts.first().y * h)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val cur = pts[i]
                        val mx = ((prev.x + cur.x) * 0.5f) * w
                        val my = ((prev.y + cur.y) * 0.5f) * h
                        path.quadTo(prev.x * w, prev.y * h, mx, my)
                    }
                    path.lineTo(pts.last().x * w, pts.last().y * h)
                    canvas.drawPath(path, strokePaint)
                }
            }
        }

        canvas.restoreToCount(savedState)

        // R2 Step 3: centered footer page number (original notebook page index).
        if (includePageNumbers) {
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isLightPaper) Color.argb(170, 55, 65, 81) else Color.argb(170, 200, 210, 230)
                textSize = 26f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("${pageIndex + 1}", w * 0.5f, h - 28f, footerPaint)
        }
    }

    /**
     * R3 Step 8 — split view reuses the exact same page renderer as PDF export,
     * so the notes pane and the exported page never diverge.
     */
    fun renderNotePageToBitmap(
        context: Context,
        deck: NoteDeck,
        pageIndex: Int,
        widthPx: Int = 720,
        heightPx: Int = 1020
    ): ImageBitmap? = runCatching {
        val hydrated = hydrateDeckPage(deck, pageIndex)
        val idx = pageIndex.coerceIn(0, hydrated.pages.lastIndex)
        val page = hydrated.pages.getOrNull(idx) ?: return@runCatching null
        val bmp = createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        renderPageToBitmap(
            context = context,
            bmp = bmp,
            deck = hydrated,
            page = page,
            pageIndex = idx,
            totalPages = hydrated.pages.size,
            includePageNumbers = false
        )
        bmp.asImageBitmap()
    }.getOrNull()

    private fun loadRawBitmapForPdf(context: Context, pathOrUri: String, maxDimensionPx: Int): Bitmap? {
        return runCatching {
            val file = File(pathOrUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (file.exists() && file.isFile) {
                BitmapFactory.decodeFile(file.absolutePath, bounds)
            } else {
                context.contentResolver.openInputStream(pathOrUri.toUri())?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / sample > maxDimensionPx * 2 || bounds.outHeight / sample > maxDimensionPx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            if (file.exists() && file.isFile) {
                BitmapFactory.decodeFile(file.absolutePath, opts)
            } else {
                context.contentResolver.openInputStream(pathOrUri.toUri())?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        }.getOrNull()
    }

    fun sharePdfFile(context: Context, pdfFile: File, title: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share $title PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    /** Returns the number of pages in a picked PDF document, or 0 if unreadable. */
    fun getPdfPageCount(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val renderer = PdfRenderer(pfd)
                try {
                    renderer.pageCount
                } finally {
                    renderer.close()
                }
            } ?: 0
        }.getOrDefault(0)
    }

    /**
     * Renders a selected PDF page (0-indexed) from a coaching DPP / textbook PDF via `PdfRenderer`
     * into a high-resolution `.jpg` inside `filesDir/notebooks/media/` for offline canvas annotation.
     */
    fun importPdfPageAsMedia(
        context: Context,
        uri: Uri,
        pageIndex: Int,
        maxDimensionPx: Int = 1600
    ): String? {
        val destFile = File(mediaDir(context), "dpp_${UUID.randomUUID()}.jpg")
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val renderer = PdfRenderer(pfd)
                try {
                    if (renderer.pageCount <= 0) return@runCatching null
                    val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    val page = renderer.openPage(safeIdx)
                    try {
                        val scale = maxDimensionPx.toFloat() / max(page.width, page.height).coerceAtLeast(1)
                        val targetW = (page.width * scale).toInt().coerceAtLeast(1)
                        val targetH = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        try {
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            destFile.outputStream().use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                            }
                        } finally {
                            bmp.recycle()
                        }
                    } finally {
                        page.close()
                    }
                } finally {
                    renderer.close()
                }
            }
            if (destFile.exists() && destFile.length() > 0L) {
                destFile.absolutePath
            } else {
                destFile.delete()
                null
            }
        }.onFailure {
            if (destFile.exists()) destFile.delete()
        }.getOrNull()
    }

    fun exportAllDecksJson(context: Context): JSONObject {
        val folders = loadFolders(context)
        val decksArr = JSONArray()
        for (folder in folders) {
            for (deck in loadDecksForFolder(context, folder)) {
                decksArr.put(serializeDeck(deck))
            }
        }
        return JSONObject().apply {
            put("folders", JSONArray(folders))
            put("decks", decksArr)
        }
    }

    fun importAllDecksJson(context: Context, obj: JSONObject) {
        val foldersArr = obj.optJSONArray("folders")
        if (foldersArr != null) {
            for (i in 0 until foldersArr.length()) {
                val f = foldersArr.optString(i).trim()
                if (f.isNotBlank()) addFolder(context, f)
            }
        }
        val decksArr = obj.optJSONArray("decks") ?: return
        val dir = notebooksDir(context)
        val seenDeckIds = mutableSetOf<String>()
        for (i in 0 until decksArr.length()) {
            val deckObj = decksArr.optJSONObject(i) ?: continue
            val imported = deserializeDeckObj(deckObj) ?: continue
            // Collision-safe import: re-importing an existing backup (or a payload
            // containing duplicate deck ids) must duplicate, never overwrite, the
            // deck already on disk, because saveDeck names files by deck id.
            val collidesOnDisk = dir.listFiles { f ->
                f.isFile && f.name.endsWith("__${safeFileName(imported.id)}.json.gz")
            }?.isNotEmpty() == true
            val collidesInBatch = imported.id in seenDeckIds
            val deck = if (collidesOnDisk || collidesInBatch) {
                imported.copy(
                    id = UUID.randomUUID().toString(),
                    pages = imported.pages.map { page ->
                        page.copy(pageId = UUID.randomUUID().toString())
                    }
                )
            } else {
                imported
            }
            seenDeckIds.add(deck.id)
            saveDeck(context, deck)
        }
    }

    internal fun serializePageObj(page: NotePage): JSONObject {
        if (!page.isHydrated && !page.rawJson.isNullOrBlank()) {
            val rawObj = runCatching { JSONObject(page.rawJson) }.getOrNull()
            if (rawObj != null) return rawObj
        }
        val strokesArr = JSONArray()
        for (s in page.strokes) {
            strokesArr.put(serializeStroke(s))
        }
        val redoArr = JSONArray()
        for (s in page.redoStack) {
            redoArr.put(serializeStroke(s))
        }
        return JSONObject().apply {
            put("pageId", page.pageId)
            put("strokes", strokesArr)
            put("redoStack", redoArr)
            // R3: additive fields — absent in old files, all default on read.
            if (page.recognizedText.isNotEmpty()) put("recognizedText", page.recognizedText)
            if (page.pdfExtractedText.isNotEmpty()) put("pdfExtractedText", page.pdfExtractedText)
            if (page.transcriptSegments.isNotEmpty()) {
                put("transcriptSegments", app.omkar.lockedin.nativeui.ui.notebook.AudioTranscriptPolicy.toJsonArray(page.transcriptSegments))
            }
            if (page.studioOutputs.isNotEmpty()) {
                put("studioOutputs", app.omkar.lockedin.nativeui.study.StudioPresetOutput.mapToJson(page.studioOutputs))
            }
            if (page.updatedAtMs != 0L) put("updatedAtMs", page.updatedAtMs)
            if (page.audioPath.isNotEmpty()) {
                put("audioPath", page.audioPath)
                put("audioRecordedAtMs", page.audioRecordedAtMs)
                put("audioDurationMs", page.audioDurationMs)
            }
            if (page.template.isNotBlank() && page.template != "BLANK") {
                put("template", page.template)
            }
            if (page.extraBlocks.isNotEmpty()) {
                put("extraBlocks", ExtraBlock.listToJson(page.extraBlocks))
            }
        }
    }

    /** v3.4.1.4 G3 + v3.5.0 G1: Additive per-page snapshot wrappers stamped with OIIX snapshotVersion. */
    fun snapshotPage(context: Context, page: NotePage, force: Boolean = false) {
        val json = serializePageObj(page)
            .put("snapshotVersion", app.omkar.lockedin.nativeui.ink.OiiXBinding.SNAPSHOT_SCHEMA_VERSION)
            .toString()
        app.omkar.lockedin.nativeui.ink.NoteVersionSnapshotStore.snapshot(
            filesDir = context.filesDir,
            pageId = page.pageId,
            pageJson = json,
            force = force
        )
    }

    fun getPageSnapshots(context: Context, pageId: String): List<app.omkar.lockedin.nativeui.ink.PageSnapshot> =
        app.omkar.lockedin.nativeui.ink.NoteVersionSnapshotStore.getSnapshots(context.filesDir, pageId)

    fun restorePageSnapshot(context: Context, pageId: String, timestampMs: Long): NotePage? {
        val raw = app.omkar.lockedin.nativeui.ink.NoteVersionSnapshotStore
            .restoreSnapshot(context.filesDir, pageId, timestampMs)
            ?: return null
        return runCatching { deserializePageObj(JSONObject(raw)) }.getOrNull()
    }

    fun serializeDeck(deck: NoteDeck): JSONObject {
        val pagesArr = JSONArray()
        for (page in deck.pages) {
            pagesArr.put(serializePageObj(page))
        }
        return JSONObject().apply {
            put("schema", "lockedin_notebook_v1")
            put("id", deck.id)
            put("folderName", deck.folderName)
            put("title", deck.title)
            put("currentPageIndex", deck.safePageIndex)
            put("updatedAtMs", deck.updatedAtMs)
            put("coverAccentArgb", deck.coverAccentArgb)
            put("canvasFormat", deck.canvasFormat.id)
            put("defaultGridMode", deck.defaultGridMode.name)
            put("paperBackgroundArgb", deck.paperBackgroundArgb)
            put("smartInkRefinement", deck.smartInkRefinement)
            if (deck.isFavourite) put("isFavourite", true)
            if (deck.isTrashed) {
                put("isTrashed", true)
                put("trashedAtMs", deck.trashedAtMs)
            }
            if (deck.librarySortOrder != 0) put("librarySortOrder", deck.librarySortOrder)
            if (deck.tags.isNotEmpty()) put("tags", JSONArray(deck.tags))
            if (deck.isLocked) put("isLocked", true)
            if (deck.coverTemplate != "AUTO" && deck.coverTemplate.isNotBlank()) put("coverTemplate", deck.coverTemplate)
            if (deck.coverImageUri.isNotBlank()) put("coverImageUri", deck.coverImageUri)
            if (deck.folderNodeId.isNotBlank()) put("folderNodeId", deck.folderNodeId)
            put("pages", pagesArr)
        }
    }

    fun deserializeDeck(raw: String): NoteDeck? =
        runCatching { deserializeDeckObj(JSONObject(raw), hydrateOnlyIndex = null) }.getOrNull()

    /**
     * Metadata-only deck loader (v3.4.1.6 G1): parses page metadata (`extraBlocks`,
     * `recognizedText`, `template`, `updatedAtMs`) while skipping `strokes` and `redoStack`.
     */
    fun deserializeDeckMetadataOnly(raw: String): NoteDeck? =
        runCatching { deserializeDeckObj(JSONObject(raw), hydrateOnlyIndex = -1, metadataOnly = true) }.getOrNull()

    fun deserializeDeckActivePageOnly(raw: String): NoteDeck? =
        runCatching {
            val obj = JSONObject(raw)
            val pagesArr = obj.optJSONArray("pages")
            val activeIdx = if (pagesArr != null && pagesArr.length() > 0) {
                obj.optInt("currentPageIndex", 0).coerceIn(0, pagesArr.length() - 1)
            } else 0
            deserializeDeckObj(obj, hydrateOnlyIndex = activeIdx)
        }.getOrNull()

    fun hydratePage(page: NotePage): NotePage {
        if (page.isHydrated || page.rawJson.isNullOrBlank()) return page
        val pObj = runCatching { JSONObject(page.rawJson) }.getOrNull() ?: return page.copy(isHydrated = true, rawJson = null)
        return deserializePageObj(pObj)
    }

    fun hydrateDeckPage(deck: NoteDeck, pageIndex: Int): NoteDeck {
        if (pageIndex !in deck.pages.indices) return deck
        val target = deck.pages[pageIndex]
        if (target.isHydrated) return deck
        val hydrated = hydratePage(target)
        val nextPages = deck.pages.mapIndexed { idx, p -> if (idx == pageIndex) hydrated else p }
        return deck.copy(pages = nextPages)
    }

    fun hydrateAllPages(deck: NoteDeck): NoteDeck {
        if (deck.pages.all { it.isHydrated }) return deck
        return deck.copy(pages = deck.pages.map(::hydratePage))
    }

    private fun deserializePageObj(pObj: JSONObject): NotePage {
        val pageId = pObj.optString("pageId").ifBlank { UUID.randomUUID().toString() }
        val strokesArr = pObj.optJSONArray("strokes")
        val strokes = if (strokesArr != null) {
            (0 until strokesArr.length()).mapNotNull { j ->
                strokesArr.optJSONObject(j)?.let(::deserializeStroke)
            }
        } else emptyList()
        val redoArr = pObj.optJSONArray("redoStack")
        val redoStack = if (redoArr != null) {
            (0 until redoArr.length()).mapNotNull { j ->
                redoArr.optJSONObject(j)?.let(::deserializeStroke)
            }
        } else emptyList()
        return NotePage(
            pageId = pageId,
            strokes = strokes,
            redoStack = redoStack,
            isHydrated = true,
            rawJson = null,
            recognizedText = pObj.optString("recognizedText", ""),
            updatedAtMs = pObj.optLong("updatedAtMs", 0L),
            audioPath = pObj.optString("audioPath", ""),
            audioRecordedAtMs = pObj.optLong("audioRecordedAtMs", 0L),
            audioDurationMs = pObj.optLong("audioDurationMs", 0L),
            template = pObj.optString("template", "BLANK").ifBlank { "BLANK" },
            extraBlocks = ExtraBlock.listFromJson(pObj.optJSONArray("extraBlocks"), legacyStrokes = strokes),
            pdfExtractedText = pObj.optString("pdfExtractedText", ""),
            transcriptSegments = app.omkar.lockedin.nativeui.ui.notebook.AudioTranscriptPolicy.fromJsonArray(
                pObj.optJSONArray("transcriptSegments")
            ),
            studioOutputs = app.omkar.lockedin.nativeui.study.StudioPresetOutput.mapFromJson(
                pObj.optJSONObject("studioOutputs")
            )
        )
    }

    private fun deserializePageMetadataOnly(pObj: JSONObject): NotePage {
        val pageId = pObj.optString("pageId").ifBlank { UUID.randomUUID().toString() }
        return NotePage(
            pageId = pageId,
            strokes = emptyList(),
            redoStack = emptyList(),
            isHydrated = false,
            rawJson = pObj.toString(),
            recognizedText = pObj.optString("recognizedText", ""),
            updatedAtMs = pObj.optLong("updatedAtMs", 0L),
            template = pObj.optString("template", "BLANK").ifBlank { "BLANK" },
            extraBlocks = ExtraBlock.listFromJson(pObj.optJSONArray("extraBlocks")),
            pdfExtractedText = pObj.optString("pdfExtractedText", ""),
            transcriptSegments = app.omkar.lockedin.nativeui.ui.notebook.AudioTranscriptPolicy.fromJsonArray(
                pObj.optJSONArray("transcriptSegments")
            ),
            studioOutputs = app.omkar.lockedin.nativeui.study.StudioPresetOutput.mapFromJson(
                pObj.optJSONObject("studioOutputs")
            )
        )
    }

    private fun deserializeDeckObj(
        obj: JSONObject,
        hydrateOnlyIndex: Int? = null,
        metadataOnly: Boolean = false
    ): NoteDeck? {
        val folderName = obj.optString("folderName").trim().ifBlank { "Physics" }
        val title = obj.optString("title").trim().ifBlank { "$folderName Notes" }
        val id = obj.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
        val pagesArr = obj.optJSONArray("pages")
        val pages = if (pagesArr != null && pagesArr.length() > 0) {
            List(pagesArr.length()) { i ->
                val pObj = pagesArr.optJSONObject(i) ?: return@List NotePage()
                when {
                    metadataOnly -> deserializePageMetadataOnly(pObj)
                    hydrateOnlyIndex != null && i != hydrateOnlyIndex -> {
                        val pageId = pObj.optString("pageId").ifBlank { UUID.randomUUID().toString() }
                        NotePage(pageId = pageId, isHydrated = false, rawJson = pObj.toString())
                    }
                    else -> deserializePageObj(pObj)
                }
            }
        } else {
            listOf(NotePage())
        }
        val gridName = obj.optString("defaultGridMode", WhiteboardGridMode.DOTS.name)
        val gridMode = WhiteboardGridMode.entries.firstOrNull { it.name == gridName } ?: WhiteboardGridMode.DOTS
        return NoteDeck(
            id = id,
            folderName = folderName,
            title = title,
            pages = pages,
            currentPageIndex = obj.optInt("currentPageIndex", 0).coerceIn(0, pages.lastIndex),
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
            coverAccentArgb = obj.optLong("coverAccentArgb", 0xFF6366F1),
            canvasFormat = NotebookCanvasFormat.fromId(obj.optString("canvasFormat", NotebookCanvasFormat.A4_PORTRAIT.id)),
            defaultGridMode = gridMode,
            paperBackgroundArgb = obj.optLong("paperBackgroundArgb", 0L),
            smartInkRefinement = obj.optBoolean("smartInkRefinement", true),
            isFavourite = obj.optBoolean("isFavourite", false),
            isTrashed = obj.optBoolean("isTrashed", false),
            trashedAtMs = obj.optLong("trashedAtMs", 0L),
            librarySortOrder = obj.optInt("librarySortOrder", 0),
            tags = obj.optJSONArray("tags")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).trim().takeIf { it.isNotEmpty() } }
            }.orEmpty(),
            isLocked = obj.optBoolean("isLocked", false),
            coverTemplate = obj.optString("coverTemplate", "AUTO").ifBlank { "AUTO" },
            coverImageUri = obj.optString("coverImageUri", ""),
            folderNodeId = obj.optString("folderNodeId", "")
        )
    }

    private fun serializeStroke(s: SharedStroke): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("colorArgb", s.colorArgb)
        put("thickness", s.thickness.toDouble())
        if (s.isEraser) put("isEraser", true)
        if (s.isTape || s.shape == "tape") put("isTape", true)
        if (s.authorUid.isNotEmpty()) put("authorUid", s.authorUid)
        if (s.epoch != 0) put("epoch", s.epoch)
        if (s.createdAtMs != 0L) put("createdAtMs", s.createdAtMs)
        put("shape", s.shape)
        if (s.isDashed) put("isDashed", true)
        if (kotlin.math.abs(s.alpha - 1f) > 1e-4f) put("alpha", s.alpha.toDouble())
        if (s.text.isNotEmpty()) put("text", s.text)
        if (s.imageUri.isNotEmpty()) put("imageUri", s.imageUri)
        put("penStyle", s.penStyle)
        put("points", WhiteboardModel.compactFormatPoints(s.points))
        if (s.pointWidths.isNotEmpty()) {
            put("pointWidths", JSONArray(s.pointWidths.map { kotlin.math.round(it * 100.0) / 100.0 }))
        }
        if (s.rawPoints.isNotEmpty()) {
            put("rawPointsCompact", WhiteboardModel.encodeRawPointsCompact(s.rawPoints))
        }
    }

    private fun deserializeStroke(obj: JSONObject): SharedStroke? {
        val id = app.omkar.lockedin.nativeui.ink.OiiXBinding.migrateStrokeId(obj.optString("id"))
        val pts = WhiteboardModel.decodePoints(obj.optString("points"))
        if (pts.isEmpty()) return null
        val widthsJson = obj.optJSONArray("pointWidths")
        val widths = if (widthsJson == null) emptyList() else List(widthsJson.length()) { widthsJson.optDouble(it, Double.NaN).toFloat() }.filter { it.isFinite() }
        val compactRaw = obj.optString("rawPointsCompact")
        val raw = if (compactRaw.isNotBlank()) {
            WhiteboardModel.decodeRawPointsCompact(compactRaw)
        } else {
            val rawJson = obj.optJSONArray("rawPoints")
            if (rawJson == null) pts.mapIndexed { i, p -> InkPoint(p.x, p.y, timeMs = i.toLong()) }
            else List(rawJson.length()) { i -> rawJson.optJSONObject(i)?.let { p ->
                InkPoint(p.optDouble("x", Double.NaN).toFloat(), p.optDouble("y", Double.NaN).toFloat(),
                    p.optDouble("pressure", 1.0).toFloat(), p.optDouble("tilt", 0.0).toFloat(), p.optLong("timeMs", i.toLong()))
            } }.filterNotNull()
        }
        return SharedStroke(
            id = id,
            colorArgb = obj.optLong("colorArgb", 0xFFFFFFFF),
            thickness = obj.optDouble("thickness", 4.0).toFloat().coerceAtLeast(0.5f),
            points = pts,
            isEraser = obj.optBoolean("isEraser", false),
            isTape = obj.optBoolean("isTape", false) || obj.optString("shape", "") == "tape",
            authorUid = obj.optString("authorUid", ""),
            epoch = obj.optInt("epoch", 0),
            createdAtMs = obj.optLong("createdAtMs", 0L),
            shape = obj.optString("shape", "freehand"),
            isDashed = obj.optBoolean("isDashed", false),
            alpha = obj.optDouble("alpha", 1.0).toFloat().coerceIn(0.1f, 1f),
            text = obj.optString("text", ""),
            imageUri = obj.optString("imageUri", ""),
            penStyle = obj.optString("penStyle", "fountain"),
            pointWidths = widths,
            rawPoints = raw
        )
    }

    fun gzipCompress(text: String): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return bos.toByteArray()
    }

    fun gzipDecompress(bytes: ByteArray): String {
        GZIPInputStream(ByteArrayInputStream(bytes)).use { gis ->
            return gis.bufferedReader(Charsets.UTF_8).readText()
        }
    }

    private fun writeGzipText(file: File, text: String) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmpFile = File(parent, "${file.name}.tmp")
        val bakFile = File(parent, "${file.name}.bak")
        val compressed = gzipCompress(text)
        tmpFile.outputStream().use { fos ->
            fos.write(compressed)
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
            gzipDecompress(file.readBytes())
        } catch (primaryErr: Throwable) {
            val bakFile = File(file.parentFile, "${file.name}.bak")
            if (bakFile.exists() && bakFile.length() > 0L) {
                gzipDecompress(bakFile.readBytes())
            } else {
                throw primaryErr
            }
        }
    }
}

/**
 * Offline ML Kit Digital Ink Recognition (~20 MB on-demand model), ML Kit Text Recognition OCR
 * for imported DPP PDFs/images, and geometric fallback for offline handwriting & shapes.
 */
object DigitalInkAndShapeHelper {
    private val modelIdentifier: DigitalInkRecognitionModelIdentifier? by lazy {
        runCatching { DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US") }.getOrNull()
    }

    fun ensureModelAndRecognize(
        strokes: List<SharedStroke>,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        onStatus: (String) -> Unit,
        onRecognized: (String) -> Unit
    ) {
        recognizeInkWithMetadata(
            strokes = strokes,
            canvasWidthPx = canvasWidthPx,
            canvasHeightPx = canvasHeightPx,
            onStatus = onStatus,
            onRecognized = { text, _, _ -> onRecognized(text) }
        )
    }

    fun recognizeInkWithMetadata(
        strokes: List<SharedStroke>,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        onStatus: (String) -> Unit,
        onRecognized: (text: String, convertedIds: List<String>, bounds: WhiteboardModel.NormalizedBounds) -> Unit
    ) {
        val handStrokes = strokes
            .filter { !it.isEraser && it.shape == "freehand" && it.points.size >= 2 }
            .takeLast(32)
        if (handStrokes.isEmpty()) {
            onStatus("Draw handwriting first to convert to text.")
            return
        }
        val convertedIds = handStrokes.map { it.id }
        val bounds = WhiteboardModel.computeInkBounds(handStrokes)
            ?: WhiteboardModel.NormalizedBounds(0.12f, 0.16f, 0.45f, 0.25f)

        val id = modelIdentifier
        if (id == null) {
            runRasterizedOcrOrGeometricFallback(handStrokes, convertedIds, bounds, onStatus, onRecognized)
            return
        }
        val model = DigitalInkRecognitionModel.builder(id).build()
        val remoteModelManager = RemoteModelManager.getInstance()
        remoteModelManager.isModelDownloaded(model)
            .addOnSuccessListener { downloaded ->
                if (downloaded) {
                    runDigitalInkRecognition(model, handStrokes, convertedIds, bounds, canvasWidthPx, canvasHeightPx, onStatus, onRecognized)
                } else {
                    onStatus("Downloading offline ML Kit Ink model (~20 MB)...")
                    remoteModelManager.download(model, DownloadConditions.Builder().build())
                        .addOnSuccessListener {
                            runDigitalInkRecognition(model, handStrokes, convertedIds, bounds, canvasWidthPx, canvasHeightPx, onStatus, onRecognized)
                        }
                        .addOnFailureListener {
                            runRasterizedOcrOrGeometricFallback(handStrokes, convertedIds, bounds, onStatus, onRecognized)
                        }
                }
            }
            .addOnFailureListener {
                runRasterizedOcrOrGeometricFallback(handStrokes, convertedIds, bounds, onStatus, onRecognized)
            }
    }

    private fun runDigitalInkRecognition(
        model: DigitalInkRecognitionModel,
        strokes: List<SharedStroke>,
        convertedIds: List<String>,
        bounds: WhiteboardModel.NormalizedBounds,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        onStatus: (String) -> Unit,
        onRecognized: (text: String, convertedIds: List<String>, bounds: WhiteboardModel.NormalizedBounds) -> Unit
    ) {
        val inkBuilder = Ink.builder()
        val w = canvasWidthPx.coerceAtLeast(100f)
        val h = canvasHeightPx.coerceAtLeast(100f)
        var strokeBaseTimeMs = 0L
        for (s in strokes) {
            val sb = Ink.Stroke.builder()
            if (s.rawPoints.isNotEmpty()) {
                var lastT = strokeBaseTimeMs - 1L
                for (pt in s.rawPoints) {
                    val sampleT = (strokeBaseTimeMs + pt.timeMs.coerceAtLeast(0L)).coerceAtLeast(lastT + 1L)
                    sb.addPoint(Ink.Point.create(pt.x * w, pt.y * h, sampleT))
                    lastT = sampleT
                }
                strokeBaseTimeMs = lastT + 24L
            } else {
                var t = strokeBaseTimeMs
                for (pt in s.points) {
                    sb.addPoint(Ink.Point.create(pt.x * w, pt.y * h, t))
                    t += 12L
                }
                strokeBaseTimeMs = t + 24L
            }
            inkBuilder.addStroke(sb.build())
        }
        val recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
        recognizer.recognize(inkBuilder.build())
            .addOnSuccessListener { result ->
                val text = result.candidates.firstOrNull()?.text?.trim().orEmpty()
                if (text.isNotBlank()) {
                    onRecognized(text, convertedIds, bounds)
                } else {
                    runRasterizedOcrOrGeometricFallback(strokes, convertedIds, bounds, onStatus, onRecognized)
                }
            }
            .addOnFailureListener {
                runRasterizedOcrOrGeometricFallback(strokes, convertedIds, bounds, onStatus, onRecognized)
            }
    }

    /**
     * Offline fallback when Digital Ink model is unavailable/offline:
     * 1) Rasterize strokes and run ML Kit Text Recognition OCR;
     * 2) Fall back to clean deterministic geometric symbol recognition (`○`, `□`, `△`, `→`, `=`, `+`, `—`).
     */
    private fun runRasterizedOcrOrGeometricFallback(
        strokes: List<SharedStroke>,
        convertedIds: List<String>,
        bounds: WhiteboardModel.NormalizedBounds,
        onStatus: (String) -> Unit,
        onRecognized: (text: String, convertedIds: List<String>, bounds: WhiteboardModel.NormalizedBounds) -> Unit
    ) {
        val bmpW = 720
        val bmpH = 420
        val bmp = createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 7f
        }
        val spanW = (bounds.right - bounds.left).coerceAtLeast(0.05f)
        val spanH = (bounds.bottom - bounds.top).coerceAtLeast(0.05f)
        val pad = 36f
        val drawW = bmpW - pad * 2f
        val drawH = bmpH - pad * 2f
        val path = Path()
        for (s in strokes) {
            if (s.points.size < 2) continue
            path.reset()
            val p0 = s.points.first()
            path.moveTo(
                pad + ((p0.x - bounds.left) / spanW) * drawW,
                pad + ((p0.y - bounds.top) / spanH) * drawH
            )
            for (i in 1 until s.points.size) {
                val p = s.points[i]
                path.lineTo(
                    pad + ((p.x - bounds.left) / spanW) * drawW,
                    pad + ((p.y - bounds.top) / spanH) * drawH
                )
            }
            canvas.drawPath(path, paint)
        }
        val image = InputImage.fromBitmap(bmp, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                bmp.recycle()
                val text = visionText.text.trim()
                if (text.isNotBlank()) {
                    onRecognized(text, convertedIds, bounds)
                } else {
                    val geo = geometricInkFallback(strokes)
                    if (geo != null) {
                        onRecognized(geo, convertedIds, bounds)
                    } else {
                        onStatus("Offline: connect once to download Ink model, or draw clearer block letters.")
                    }
                }
            }
            .addOnFailureListener {
                bmp.recycle()
                val geo = geometricInkFallback(strokes)
                if (geo != null) {
                    onRecognized(geo, convertedIds, bounds)
                } else {
                    onStatus("Offline: Ink model unavailable for this stroke.")
                }
            }
    }

    /** Clean deterministic geometric fallback for basic math/diagram symbols when completely offline. */
    fun geometricInkFallback(strokes: List<SharedStroke>): String? {
        if (strokes.isEmpty()) return null
        if (strokes.size == 1) {
            val pts = strokes.first().points
            val snapped = WhiteboardModel.classifyHoldToSnapShape(
                pts,
                unrestricted = pts.any { it.x !in 0f..1f || it.y !in 0f..1f }
            )
            return when (snapped?.first) {
                "circle" -> "○"
                "rectangle" -> "□"
                "triangle" -> "△"
                "arrow" -> "→"
                "line" -> {
                    val p0 = pts.first()
                    val p1 = pts.last()
                    val dx = abs(p1.x - p0.x)
                    val dy = abs(p1.y - p0.y)
                    when {
                        dx > dy * 2.5f -> "—"
                        dy > dx * 2.5f -> "|"
                        else -> "/"
                    }
                }
                else -> null
            }
        }
        if (strokes.size == 2) {
            val s0 = WhiteboardModel.classifyHoldToSnapShape(
                strokes[0].points,
                unrestricted = strokes[0].points.any { it.x !in 0f..1f || it.y !in 0f..1f }
            )
            val s1 = WhiteboardModel.classifyHoldToSnapShape(
                strokes[1].points,
                unrestricted = strokes[1].points.any { it.x !in 0f..1f || it.y !in 0f..1f }
            )
            if (s0?.first == "line" && s1?.first == "line") {
                val p0a = strokes[0].points.first()
                val p0b = strokes[0].points.last()
                val p1a = strokes[1].points.first()
                val p1b = strokes[1].points.last()
                val horiz0 = abs(p0b.x - p0a.x) > abs(p0b.y - p0a.y) * 2.2f
                val horiz1 = abs(p1b.x - p1a.x) > abs(p1b.y - p1a.y) * 2.2f
                val vert0 = abs(p0b.y - p0a.y) > abs(p0b.x - p0a.x) * 2.2f
                val vert1 = abs(p1b.y - p1a.y) > abs(p1b.x - p1a.x) * 2.2f
                return when {
                    horiz0 && horiz1 -> "="
                    (horiz0 && vert1) || (vert0 && horiz1) -> "+"
                    else -> "×"
                }
            }
        }
        return null
    }

    /**
     * Runs on-device ML Kit Text Recognition OCR on an imported DPP PDF page or attached image.
     */
    fun recognizeTextFromImageFile(
        context: Context,
        imagePathOrUri: String,
        onStatus: (String) -> Unit,
        onRecognized: (String) -> Unit
    ) {
        if (imagePathOrUri.isBlank()) {
            onStatus("No image or DPP page selected for OCR.")
            return
        }
        val bmp = loadBitmapForOcr(context, imagePathOrUri, maxDimensionPx = 1600)
        if (bmp == null) {
            onStatus("Unable to decode image for OCR.")
            return
        }
        onStatus("Scanning DPP / image with ML Kit OCR...")
        val image = InputImage.fromBitmap(bmp, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                bmp.recycle()
                val extracted = visionText.text.trim()
                if (extracted.isNotBlank()) {
                    onRecognized(extracted)
                } else {
                    onStatus("No readable text detected in this DPP / image.")
                }
            }
            .addOnFailureListener { err ->
                bmp.recycle()
                onStatus("OCR failed: ${err.localizedMessage ?: "unavailable"}")
            }
    }

    private fun loadBitmapForOcr(context: Context, pathOrUri: String, maxDimensionPx: Int): Bitmap? {
        return runCatching {
            val file = File(pathOrUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (file.exists() && file.isFile) {
                BitmapFactory.decodeFile(file.absolutePath, bounds)
            } else {
                context.contentResolver.openInputStream(pathOrUri.toUri())?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / sample > maxDimensionPx * 2 || bounds.outHeight / sample > maxDimensionPx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            if (file.exists() && file.isFile) {
                BitmapFactory.decodeFile(file.absolutePath, opts)
            } else {
                context.contentResolver.openInputStream(pathOrUri.toUri())?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        }.getOrNull()
    }

    /**
     * Classifies a rough freehand stroke into crisp vector geometry ("line", "arrow", "circle",
     * "triangle", or "rectangle") when it closely matches a closed loop or straight segment.
     */
    fun snapRoughShape(stroke: SharedStroke): SharedStroke? {
        if (stroke.isEraser || stroke.shape != "freehand") return null
        val (snappedShape, snappedPts) = WhiteboardModel.classifyHoldToSnapShape(
            stroke.points,
            unrestricted = stroke.points.any { it.x !in 0f..1f || it.y !in 0f..1f }
        ) ?: return null
        return stroke.copy(shape = snappedShape, points = snappedPts)
    }
}
