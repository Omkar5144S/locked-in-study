package app.omkar.lockedin.nativeui.ui.rooms

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class NotePage(
    val pageId: String = UUID.randomUUID().toString(),
    val strokes: List<SharedStroke> = emptyList(),
    val redoStack: List<SharedStroke> = emptyList()
)

data class NoteDeck(
    val id: String = UUID.randomUUID().toString(),
    val folderName: String,
    val title: String,
    val pages: List<NotePage> = listOf(NotePage()),
    val currentPageIndex: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val safePageIndex: Int
        get() = currentPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))

    val activePage: NotePage
        get() = pages.getOrElse(safePageIndex) { NotePage() }
}

object NotesStorage {
    val DEFAULT_FOLDERS = listOf("Physics", "Chemistry", "Maths", "Informatics Practices")
    private const val DIR_NAME = "notebooks"
    private const val MEDIA_DIR_NAME = "media"
    private const val FOLDERS_META = "_folders.json.gz"

    private fun notebooksDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    fun mediaDir(context: Context): File =
        File(notebooksDir(context), MEDIA_DIR_NAME).apply { if (!exists()) mkdirs() }

    /**
     * Copies a picked photo URI into app-private `filesDir/notebooks/media/` so
     * temporary SAF/GetContent URI permissions never expire across reboots.
     */
    fun cachePhotoAttachment(context: Context, sourceUri: Uri, maxDimensionPx: Int = 1280): String? {
        return runCatching {
            val destFile = File(mediaDir(context), "img_${UUID.randomUUID()}.jpg")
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
                        Bitmap.createScaledBitmap(decoded, w, h, true).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else {
                        decoded
                    }
                    destFile.outputStream().use { out ->
                        finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    finalBmp.recycle()
                    return@runCatching destFile.absolutePath
                }
            }
            // Fallback raw stream copy if BitmapFactory could not decode bounds
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { out -> input.copyTo(out) }
            }
            if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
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
                val uri = Uri.parse(pathOrUri)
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
                val uri = Uri.parse(pathOrUri)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, opts)
                }
            }
            bmp?.asImageBitmap()
        }.getOrNull()
    }

    private fun safeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "default" }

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

    fun loadDecksForFolder(context: Context, folderName: String): List<NoteDeck> {
        val dir = notebooksDir(context)
        val prefix = safeFileName(folderName) + "__"
        val files = dir.listFiles { f -> f.isFile && f.name.startsWith(prefix) && f.name.endsWith(".json.gz") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        val loaded = files.mapNotNull { file ->
            runCatching { deserializeDeck(readGzipText(file)) }.getOrNull()
        }
        if (loaded.isNotEmpty()) return loaded
        val starter = NoteDeck(
            folderName = folderName,
            title = "$folderName Notes",
            pages = listOf(NotePage())
        )
        saveDeck(context, starter)
        return listOf(starter)
    }

    fun saveDeck(context: Context, deck: NoteDeck) {
        val dir = notebooksDir(context)
        val file = File(dir, "${safeFileName(deck.folderName)}__${safeFileName(deck.id)}.json.gz")
        val updated = deck.copy(updatedAtMs = System.currentTimeMillis())
        writeGzipText(file, serializeDeck(updated).toString())
    }

    fun deleteDeck(context: Context, deck: NoteDeck) {
        val file = File(notebooksDir(context), "${safeFileName(deck.folderName)}__${safeFileName(deck.id)}.json.gz")
        if (file.exists()) file.delete()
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
        for (i in 0 until decksArr.length()) {
            val deckObj = decksArr.optJSONObject(i) ?: continue
            val deck = deserializeDeckObj(deckObj) ?: continue
            saveDeck(context, deck)
        }
    }

    fun serializeDeck(deck: NoteDeck): JSONObject {
        val pagesArr = JSONArray()
        for (page in deck.pages) {
            val strokesArr = JSONArray()
            for (s in page.strokes.takeLast(300)) {
                strokesArr.put(serializeStroke(s))
            }
            pagesArr.put(JSONObject().apply {
                put("pageId", page.pageId)
                put("strokes", strokesArr)
            })
        }
        return JSONObject().apply {
            put("schema", "lockedin_notebook_v1")
            put("id", deck.id)
            put("folderName", deck.folderName)
            put("title", deck.title)
            put("currentPageIndex", deck.safePageIndex)
            put("updatedAtMs", deck.updatedAtMs)
            put("pages", pagesArr)
        }
    }

    fun deserializeDeck(raw: String): NoteDeck? =
        runCatching { deserializeDeckObj(JSONObject(raw)) }.getOrNull()

    private fun deserializeDeckObj(obj: JSONObject): NoteDeck? {
        val folderName = obj.optString("folderName").trim().ifBlank { "Physics" }
        val title = obj.optString("title").trim().ifBlank { "$folderName Notes" }
        val id = obj.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
        val pagesArr = obj.optJSONArray("pages")
        val pages = if (pagesArr != null && pagesArr.length() > 0) {
            List(pagesArr.length()) { i ->
                val pObj = pagesArr.optJSONObject(i) ?: return@List NotePage()
                val pageId = pObj.optString("pageId").ifBlank { UUID.randomUUID().toString() }
                val strokesArr = pObj.optJSONArray("strokes")
                val strokes = if (strokesArr != null) {
                    (0 until strokesArr.length()).mapNotNull { j ->
                        strokesArr.optJSONObject(j)?.let(::deserializeStroke)
                    }
                } else emptyList()
                NotePage(pageId = pageId, strokes = strokes)
            }
        } else {
            listOf(NotePage())
        }
        return NoteDeck(
            id = id,
            folderName = folderName,
            title = title,
            pages = pages,
            currentPageIndex = obj.optInt("currentPageIndex", 0).coerceIn(0, pages.lastIndex),
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    private fun serializeStroke(s: SharedStroke): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("colorArgb", s.colorArgb)
        put("thickness", s.thickness.toDouble())
        put("isEraser", s.isEraser)
        put("authorUid", s.authorUid)
        put("epoch", s.epoch)
        put("createdAtMs", s.createdAtMs)
        put("shape", s.shape)
        put("isDashed", s.isDashed)
        put("alpha", s.alpha.toDouble())
        put("text", s.text)
        put("imageUri", s.imageUri)
        put("points", WhiteboardModel.encodePoints(s.points))
    }

    private fun deserializeStroke(obj: JSONObject): SharedStroke? {
        val id = obj.optString("id").trim().ifBlank { return null }
        val pts = WhiteboardModel.decodePoints(obj.optString("points"))
        if (pts.isEmpty()) return null
        return SharedStroke(
            id = id,
            colorArgb = obj.optLong("colorArgb", 0xFFFFFFFF),
            thickness = obj.optDouble("thickness", 4.0).toFloat().coerceAtLeast(0.5f),
            points = pts,
            isEraser = obj.optBoolean("isEraser", false),
            authorUid = obj.optString("authorUid", ""),
            epoch = obj.optInt("epoch", 0),
            createdAtMs = obj.optLong("createdAtMs", 0L),
            shape = obj.optString("shape", "freehand"),
            isDashed = obj.optBoolean("isDashed", false),
            alpha = obj.optDouble("alpha", 1.0).toFloat().coerceIn(0.1f, 1f),
            text = obj.optString("text", ""),
            imageUri = obj.optString("imageUri", "")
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
        file.writeBytes(gzipCompress(text))
    }

    private fun readGzipText(file: File): String = gzipDecompress(file.readBytes())
}

/**
 * Offline ML Kit Digital Ink Recognition (~20 MB on-demand model) + geometric shape snapping
 * for rough circles, rectangles, and lines/arrows.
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
        val handStrokes = strokes.filter { !it.isEraser && it.shape == "freehand" && it.points.size >= 2 }
        if (handStrokes.isEmpty()) {
            onStatus("Draw handwriting first to convert to text.")
            return
        }
        val id = modelIdentifier
        if (id == null) {
            onStatus("Digital Ink model unavailable on this device.")
            return
        }
        val model = DigitalInkRecognitionModel.builder(id).build()
        val remoteModelManager = RemoteModelManager.getInstance()
        remoteModelManager.isModelDownloaded(model)
            .addOnSuccessListener { downloaded ->
                if (downloaded) {
                    runRecognition(model, handStrokes, canvasWidthPx, canvasHeightPx, onStatus, onRecognized)
                } else {
                    onStatus("Downloading offline ML Kit Ink model (~20 MB)...")
                    remoteModelManager.download(model, DownloadConditions.Builder().build())
                        .addOnSuccessListener {
                            runRecognition(model, handStrokes, canvasWidthPx, canvasHeightPx, onStatus, onRecognized)
                        }
                        .addOnFailureListener { err ->
                            onStatus("Ink model download failed: ${err.localizedMessage ?: "network error"}")
                        }
                }
            }
            .addOnFailureListener { err ->
                onStatus("Ink recognition check failed: ${err.localizedMessage ?: "unknown"}")
            }
    }

    private fun runRecognition(
        model: DigitalInkRecognitionModel,
        strokes: List<SharedStroke>,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        onStatus: (String) -> Unit,
        onRecognized: (String) -> Unit
    ) {
        val inkBuilder = Ink.builder()
        val w = canvasWidthPx.coerceAtLeast(100f)
        val h = canvasHeightPx.coerceAtLeast(100f)
        var t = 0L
        for (s in strokes.takeLast(25)) {
            val sb = Ink.Stroke.builder()
            for (pt in s.points) {
                sb.addPoint(Ink.Point.create(pt.x * w, pt.y * h, t))
                t += 12L
            }
            inkBuilder.addStroke(sb.build())
        }
        val recognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
        recognizer.recognize(inkBuilder.build())
            .addOnSuccessListener { result ->
                val text = result.candidates.firstOrNull()?.text?.trim().orEmpty()
                if (text.isNotBlank()) {
                    onRecognized(text)
                } else {
                    onStatus("No handwriting text recognized.")
                }
            }
            .addOnFailureListener { err ->
                onStatus("Recognition failed: ${err.localizedMessage ?: "error"}")
            }
    }

    /**
     * Classifies a rough freehand stroke into crisp vector geometry ("circle", "rectangle", or "arrow")
     * when it closely matches a closed loop or straight segment. Returns null for regular handwriting.
     */
    fun snapRoughShape(stroke: SharedStroke): SharedStroke? {
        val pts = stroke.points
        if (pts.size < 8 || stroke.isEraser || stroke.shape != "freehand") return null

        var minX = 1f; var maxX = 0f; var minY = 1f; var maxY = 0f
        var pathLen = 0f
        for (i in pts.indices) {
            val p = pts[i]
            minX = min(minX, p.x); maxX = max(maxX, p.x)
            minY = min(minY, p.y); maxY = max(maxY, p.y)
            if (i > 0) {
                pathLen += hypot(p.x - pts[i - 1].x, p.y - pts[i - 1].y)
            }
        }
        val w = (maxX - minX).coerceAtLeast(0.01f)
        val h = (maxY - minY).coerceAtLeast(0.01f)
        val startEndDist = hypot(pts.last().x - pts.first().x, pts.last().y - pts.first().y)
        val diag = hypot(w, h)
        if (diag < 0.05f) return null

        // Straight segment / arrow snap
        if (pathLen > 0f && startEndDist / pathLen > 0.90f) {
            return stroke.copy(
                shape = "arrow",
                points = listOf(pts.first(), pts.last())
            )
        }

        // Closed loop -> Circle vs Rectangle
        if (startEndDist < diag * 0.28f) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = w * 0.5f
            val ry = h * 0.5f
            val radialErrors = pts.map { p ->
                val nx = (p.x - cx) / rx
                val ny = (p.y - cy) / ry
                abs(hypot(nx, ny) - 1f)
            }
            val avgRadialErr = radialErrors.average()
            val snappedShape = if (avgRadialErr < 0.22) "circle" else "rectangle"
            return stroke.copy(
                shape = snappedShape,
                points = listOf(NormalizedPoint(minX, minY), NormalizedPoint(maxX, maxY))
            )
        }
        return null
    }
}
