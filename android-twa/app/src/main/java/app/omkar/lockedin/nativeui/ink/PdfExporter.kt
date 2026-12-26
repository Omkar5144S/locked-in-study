package app.omkar.lockedin.nativeui.ink

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Aggregated entry shown on the Exam Eve cheat sheet and exported via [PdfExporter.exportCheatSheetToPdf].
 * Defined here in G2 so [PdfExporter.exportCheatSheetToPdf] has its final signature ahead of G6.
 */
data class CheatSheetEntry(
    val blockId: String,
    val type: String,
    val content: String,
    val subject: String? = null,
    val chapter: String? = null,
    val noteTitle: String = "",
    val deckId: String = "",
    val pageIndex: Int = 0,
    val imageUri: String? = null
)

/**
 * v3.4.1.5 G2: Print-ready PDF export via platform [PdfDocument] (zero extra dependencies).
 * Saves under app-specific `Documents/LockedIn/` and shares via existing [FileProvider].
 */
object PdfExporter {
    private const val TAG = "PdfExporter"
    const val A4_WIDTH_PT = 595
    const val A4_HEIGHT_PT = 842
    private const val MARGIN_PT = 36f
    private const val FOOTER_RESERVED_PT = 40f

    fun resolveExportDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
        return File(base, "LockedIn").apply { if (!exists()) mkdirs() }
    }

    private fun safeSlug(raw: String, fallback: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').ifBlank { fallback }.take(48)

    private fun formatTimestamp(nowMs: Long): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(nowMs))

    fun buildNoteFilename(noteTitle: String, nowMs: Long = System.currentTimeMillis()): String =
        "${safeSlug(noteTitle, "Note")}_${formatTimestamp(nowMs)}.pdf"

    fun buildFormulaSheetFilename(subject: String, nowMs: Long = System.currentTimeMillis()): String =
        "FormulaSheet_${safeSlug(subject, "All")}_${formatTimestamp(nowMs)}.pdf"

    fun buildCheatSheetFilename(subject: String, nowMs: Long = System.currentTimeMillis()): String =
        "CheatSheet_${safeSlug(subject, "All")}_${formatTimestamp(nowMs)}.pdf"

    fun isValidPdfHeader(bytes: ByteArray): Boolean =
        bytes.size >= 5 && String(bytes, 0, 5, Charsets.US_ASCII) == "%PDF-"

    fun exportNoteToPdf(
        context: Context,
        notePage: NotePage,
        outputFile: File,
        title: String = "Note"
    ): Boolean {
        val pdf = PdfDocument()
        return try {
            outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, 1).create()
            val page = pdf.startPage(pageInfo)
            try {
                drawNotePageContent(context, page.canvas, notePage, title)
            } finally {
                pdf.finishPage(page)
            }
            outputFile.outputStream().use { out -> pdf.writeTo(out) }
            outputFile.exists() && outputFile.length() > 0L
        } catch (t: Throwable) {
            Log.e(TAG, "exportNoteToPdf failed for ${outputFile.name}", t)
            runCatching { if (outputFile.exists()) outputFile.delete() }
            false
        } finally {
            runCatching { pdf.close() }
        }
    }

    /**
     * Multi-page deck PDF export consolidating the former [NotesStorage.exportDeckToPdf].
     * Single-page exports without a title page delegate directly to [exportNoteToPdf].
     */
    fun exportDeckToPdf(
        context: Context,
        deck: app.omkar.lockedin.nativeui.ui.rooms.NoteDeck,
        options: app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.PdfExportOptions =
            app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.PdfExportOptions()
    ): File? {
        val exportsDir = resolveExportDir(context)
        val outFile = File(
            exportsDir,
            app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.exportFileName(
                deck.folderName,
                deck.title,
                System.currentTimeMillis()
            )
        )
        val hydrated = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.hydrateAllPages(deck)
        val allPages = hydrated.pages.ifEmpty { listOf(NotePage()) }
        val range = app.omkar.lockedin.nativeui.ui.rooms.NotesStorage.resolveExportRange(allPages.size, options)
        val selected = allPages.subList(range.first, range.last + 1)

        if (selected.size == 1 && !options.includeTitlePage) {
            val ok = exportNoteToPdf(context, selected.first(), outFile, deck.title)
            return if (ok) outFile else null
        }

        val pdf = PdfDocument()
        return try {
            var pageNumber = 1
            if (options.includeTitlePage) {
                val titlePage = pdf.startPage(
                    PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
                )
                try {
                    val c = titlePage.canvas
                    c.drawColor(Color.WHITE)
                    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(15, 23, 42)
                        textSize = 26f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(71, 85, 105)
                        textSize = 13f
                    }
                    c.drawText(deck.title.take(60), MARGIN_PT, 180f, titlePaint)
                    c.drawText(deck.folderName.uppercase(Locale.US), MARGIN_PT, 212f, metaPaint)
                    val dateText = SimpleDateFormat("d MMMM yyyy", Locale.US).format(Date(deck.updatedAtMs))
                    c.drawText("Exported $dateText • ${selected.size} page(s)", MARGIN_PT, 240f, metaPaint)
                } finally {
                    pdf.finishPage(titlePage)
                }
                pageNumber++
            }
            selected.forEachIndexed { offset, notePage ->
                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create()
                val pdfPage = pdf.startPage(pageInfo)
                try {
                    val effectivePage = if (options.includeRuledBackground && notePage.template == "BLANK") {
                        notePage.copy(template = PageTemplate.RULED.name)
                    } else notePage
                    drawNotePageContent(context, pdfPage.canvas, effectivePage, deck.title)
                    if (options.includePageNumbers) {
                        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(100, 116, 139)
                            textSize = 9f
                            textAlign = Paint.Align.RIGHT
                        }
                        pdfPage.canvas.drawText(
                            "${range.first + offset + 1} / ${allPages.size}",
                            A4_WIDTH_PT - MARGIN_PT * 0.5f,
                            A4_HEIGHT_PT - 14f,
                            footerPaint
                        )
                    }
                } finally {
                    pdf.finishPage(pdfPage)
                }
                pageNumber++
            }
            outFile.outputStream().use { out -> pdf.writeTo(out) }
            if (outFile.exists() && outFile.length() > 0L) outFile else null
        } catch (t: Throwable) {
            Log.e(TAG, "exportDeckToPdf failed for ${outFile.name}", t)
            runCatching { if (outFile.exists()) outFile.delete() }
            null
        } finally {
            runCatching { pdf.close() }
        }
    }

    private fun drawNotePageContent(
        context: Context,
        canvas: Canvas,
        notePage: NotePage,
        title: String
    ) {
        val w = A4_WIDTH_PT.toFloat()
        val h = A4_HEIGHT_PT.toFloat()
        canvas.drawColor(Color.WHITE)
        val template = PageTemplate.fromStorageName(notePage.template)
        drawTemplateOnCanvas(canvas, template, w, h)
        if (title.isNotBlank()) {
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(180, 51, 65, 85)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(title.take(80), MARGIN_PT * 0.5f, 18f, headerPaint)
        }
        for (stroke in notePage.strokes) {
            if (stroke.isEraser || stroke.points.isEmpty()) continue
            drawStrokeOnCanvas(canvas, stroke, w, h)
        }
        for (block in notePage.extraBlocks) {
            drawExtraBlockOnCanvas(context, canvas, block, w, h)
        }
    }

    fun exportFormulaSheetToPdf(
        context: Context,
        formulas: List<ExtraBlock.FormulaBlock>,
        outputFile: File,
        subject: String = "All Subjects"
    ): Boolean {
        val pdf = PdfDocument()
        return try {
            outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val contentWidth = (A4_WIDTH_PT - (MARGIN_PT * 2f)).toInt().coerceAtLeast(100)
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 10f
            }
            val formulaTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
                typeface = Typeface.MONOSPACE
            }
            val refPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 9f
            }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create())
            var canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            fun drawHeader(sheetSubject: String, pageNo: Int): Float {
                val heading = "Formula Sheet — ${sheetSubject.ifBlank { "All Subjects" }}"
                canvas.drawText(heading.take(72), MARGIN_PT, MARGIN_PT + 18f, titlePaint)
                canvas.drawText("Page $pageNo", A4_WIDTH_PT - MARGIN_PT - 42f, MARGIN_PT + 18f, subPaint)
                val lineY = MARGIN_PT + 28f
                canvas.drawLine(MARGIN_PT, lineY, A4_WIDTH_PT - MARGIN_PT, lineY, dividerPaint)
                return lineY + 16f
            }

            var y = drawHeader(subject, pageNumber)

            if (formulas.isEmpty()) {
                val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(100, 116, 139)
                    textSize = 12f
                }
                canvas.drawText("No formulas found.", MARGIN_PT, y + 18f, emptyPaint)
            } else {
                for (formula in formulas) {
                    val expr = formula.displayLatex.ifBlank { formula.latex }.trim()
                    if (expr.isEmpty()) continue
                    val layout = StaticLayout.Builder
                        .obtain(expr, 0, expr.length, formulaTextPaint, contentWidth - 20)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(2f, 1.15f)
                        .build()
                    val ref = listOfNotNull(
                        formula.subject?.takeIf { it.isNotBlank() },
                        formula.chapter?.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    val refHeight = if (ref.isNotEmpty()) 14f else 0f
                    val cardHeight = layout.height + refHeight + 20f

                    if (y + cardHeight > A4_HEIGHT_PT - FOOTER_RESERVED_PT) {
                        pdf.finishPage(page)
                        pageNumber++
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create())
                        canvas = page.canvas
                        canvas.drawColor(Color.WHITE)
                        y = drawHeader(subject, pageNumber)
                    }

                    val rect = RectF(MARGIN_PT, y, A4_WIDTH_PT - MARGIN_PT, y + cardHeight)
                    canvas.drawRoundRect(rect, 6f, 6f, cardBgPaint)
                    canvas.drawRoundRect(rect, 6f, 6f, cardBorderPaint)

                    canvas.save()
                    canvas.translate(MARGIN_PT + 10f, y + 10f)
                    layout.draw(canvas)
                    canvas.restore()

                    if (ref.isNotEmpty()) {
                        canvas.drawText(ref.take(90), MARGIN_PT + 10f, y + cardHeight - 7f, refPaint)
                    }
                    y += cardHeight + 10f
                }
            }
            pdf.finishPage(page)
            outputFile.outputStream().use { out -> pdf.writeTo(out) }
            outputFile.exists() && outputFile.length() > 0L
        } catch (t: Throwable) {
            Log.e(TAG, "exportFormulaSheetToPdf failed for ${outputFile.name}", t)
            runCatching { if (outputFile.exists()) outputFile.delete() }
            false
        } finally {
            runCatching { pdf.close() }
        }
    }

    /**
     * v3.4.1.5 G6: Exports Exam Eve cheat sheet entries grouped by chapter to an A4 print-ready PDF.
     */
    fun exportCheatSheetToPdf(
        context: Context,
        cheatsheetEntries: List<CheatSheetEntry>,
        outputFile: File,
        subject: String = "All Subjects"
    ): Boolean {
        val pdf = PdfDocument()
        return try {
            outputFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val contentWidth = (A4_WIDTH_PT - (MARGIN_PT * 2f)).toInt().coerceAtLeast(100)
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 10f
            }
            val chapterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11f
            }
            val formulaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11.5f
                typeface = Typeface.MONOSPACE
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8.5f
            }
            val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }

            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create())
            var canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            fun drawHeader(label: String, pageNo: Int): Float {
                val heading = "Exam Eve — ${label.ifBlank { "All Subjects" }}"
                canvas.drawText(heading.take(72), MARGIN_PT, MARGIN_PT + 18f, titlePaint)
                canvas.drawText("Page $pageNo", A4_WIDTH_PT - MARGIN_PT - 42f, MARGIN_PT + 18f, subPaint)
                val lineY = MARGIN_PT + 28f
                canvas.drawLine(MARGIN_PT, lineY, A4_WIDTH_PT - MARGIN_PT, lineY, divider)
                return lineY + 18f
            }

            fun newPageIfNeeded(currentY: Float, requiredHeight: Float): Float {
                if (currentY + requiredHeight <= A4_HEIGHT_PT - FOOTER_RESERVED_PT) return currentY
                pdf.finishPage(page)
                pageNumber++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNumber).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                return drawHeader(subject, pageNumber)
            }

            var y = drawHeader(subject, pageNumber)
            val grouped = CheatSheetLogic.groupByChapter(cheatsheetEntries)
            if (grouped.isEmpty()) {
                canvas.drawText("No items starred for revision sheet.", MARGIN_PT, y + 18f, subPaint)
            } else {
                for ((chapter, items) in grouped) {
                    y = newPageIfNeeded(y, 26f)
                    canvas.drawText(chapter.take(80), MARGIN_PT, y + 14f, chapterPaint)
                    y += 22f
                    for (entry in items) {
                        val ref = "${entry.subject.orEmpty().ifBlank { "Notes" }} · ${entry.noteTitle.ifBlank { "Note" }} (p.${entry.pageIndex + 1})"
                        when (entry.type) {
                            ExtraBlock.TYPE_IMAGE -> {
                                val bmp = entry.imageUri?.let { decodeBitmapForPdf(context, it, 640) }
                                val imgH = if (bmp != null) 120f else 28f
                                val cardH = imgH + 28f
                                y = newPageIfNeeded(y, cardH + 8f)
                                val rect = RectF(MARGIN_PT, y, A4_WIDTH_PT - MARGIN_PT, y + cardH)
                                canvas.drawRoundRect(rect, 6f, 6f, cardBg)
                                canvas.drawRoundRect(rect, 6f, 6f, cardBorder)
                                if (bmp != null) {
                                    try {
                                        val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.4f, 3.0f)
                                        val drawH = imgH
                                        val drawW = (drawH * aspect).coerceAtMost(contentWidth - 20f)
                                        val dst = RectF(MARGIN_PT + 10f, y + 8f, MARGIN_PT + 10f + drawW, y + 8f + drawH)
                                        canvas.drawBitmap(bmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                                    } finally {
                                        bmp.recycle()
                                    }
                                } else {
                                    canvas.drawText("[Image] ${entry.content.take(70)}", MARGIN_PT + 10f, y + 20f, bodyPaint)
                                }
                                canvas.drawText(ref.take(90), MARGIN_PT + 10f, y + cardH - 7f, metaPaint)
                                y += cardH + 8f
                            }
                            else -> {
                                val isFormula = entry.type == ExtraBlock.TYPE_FORMULA
                                val text = entry.content.ifBlank { "(empty)" }
                                val tp = if (isFormula) formulaPaint else bodyPaint
                                val layout = StaticLayout.Builder
                                    .obtain(text, 0, text.length, tp, contentWidth - 20)
                                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                                    .setLineSpacing(2f, 1.15f)
                                    .build()
                                val cardH = layout.height + 30f
                                y = newPageIfNeeded(y, cardH + 8f)
                                val rect = RectF(MARGIN_PT, y, A4_WIDTH_PT - MARGIN_PT, y + cardH)
                                canvas.drawRoundRect(rect, 6f, 6f, cardBg)
                                canvas.drawRoundRect(rect, 6f, 6f, cardBorder)
                                canvas.save()
                                canvas.translate(MARGIN_PT + 10f, y + 9f)
                                layout.draw(canvas)
                                canvas.restore()
                                canvas.drawText(ref.take(90), MARGIN_PT + 10f, y + cardH - 7f, metaPaint)
                                y += cardH + 8f
                            }
                        }
                    }
                    y += 8f
                }
            }
            pdf.finishPage(page)
            outputFile.outputStream().use { out -> pdf.writeTo(out) }
            outputFile.exists() && outputFile.length() > 0L
        } catch (t: Throwable) {
            Log.e(TAG, "exportCheatSheetToPdf failed for ${outputFile.name}", t)
            runCatching { if (outputFile.exists()) outputFile.delete() }
            false
        } finally {
            runCatching { pdf.close() }
        }
    }

    fun sharePdfWithFeedback(
        context: Context,
        pdfFile: File,
        title: String,
        view: View? = null
    ): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Toast.makeText(
                context,
                context.getString(R.string.pdf_export_saved_shared, pdfFile.name),
                Toast.LENGTH_SHORT
            ).show()
            true
        }.getOrElse { t ->
            Log.e(TAG, "sharePdfWithFeedback failed for ${pdfFile.absolutePath}", t)
            handleExportFailure(context, view)
            false
        }
    }

    fun handleExportFailure(context: Context, view: View? = null) {
        if (view != null) {
            Haptics.warn(view)
        }
        Toast.makeText(
            context,
            context.getString(R.string.pdf_export_failed),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun drawTemplateOnCanvas(
        canvas: Canvas,
        template: PageTemplate,
        widthPt: Float,
        heightPt: Float
    ) {
        if (template == PageTemplate.BLANK) return
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 100, 116, 139)
            strokeWidth = 0.75f
            style = Paint.Style.STROKE
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 71, 85, 105)
            strokeWidth = 1.2f
            style = Paint.Style.STROKE
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(64, 100, 116, 139)
            style = Paint.Style.FILL
        }
        val commands = PageTemplateGeometry.computeCommands(
            template = template,
            widthPx = widthPt,
            heightPx = heightPt,
            density = 1f
        )
        for (cmd in commands) {
            when (cmd) {
                is TemplateDrawCommand.Line -> canvas.drawLine(
                    cmd.x1,
                    cmd.y1,
                    cmd.x2,
                    cmd.y2,
                    if (cmd.isAccent) accentPaint else basePaint
                )
                is TemplateDrawCommand.Dot -> canvas.drawCircle(
                    cmd.cx,
                    cmd.cy,
                    cmd.radiusPx.coerceAtLeast(0.8f),
                    dotPaint
                )
            }
        }
    }

    private fun drawStrokeOnCanvas(
        canvas: Canvas,
        stroke: SharedStroke,
        widthPt: Float,
        heightPt: Float
    ) {
        val rawArgb = stroke.colorArgb.toInt()
        val penType = PenType.fromId(stroke.penStyle)
        val styleAlpha = when (penType) {
            PenType.HIGHLIGHTER -> 0.35f
            PenType.PENCIL -> 0.85f
            else -> stroke.alpha.coerceIn(0.05f, 1f)
        }
        val effectiveAlpha = ((Color.alpha(rawArgb) / 255f) * styleAlpha).coerceIn(0.05f, 1f)
        val paintColor = if (rawArgb == 0 || (Color.red(rawArgb) > 235 && Color.green(rawArgb) > 235 && Color.blue(rawArgb) > 235)) {
            // Ensure light-on-dark strokes stay legible on white print PDFs
            Color.argb((effectiveAlpha * 255f).toInt(), 30, 41, 59)
        } else {
            Color.argb((effectiveAlpha * 255f).toInt(), Color.red(rawArgb), Color.green(rawArgb), Color.blue(rawArgb))
        }
        val strokeWidthPt = (stroke.thickness * 0.55f).coerceIn(0.8f, 24f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paintColor
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPt
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val pts = stroke.points
        if (pts.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(pts[0].x * widthPt, pts[0].y * heightPt, strokeWidthPt * 0.55f, paint)
            return
        }

        val path = Path()
        val x0 = pts[0].x * widthPt
        val y0 = pts[0].y * heightPt
        path.moveTo(x0, y0)
        if (pts.size == 2) {
            path.lineTo(pts[1].x * widthPt, pts[1].y * heightPt)
        } else {
            for (i in 1 until pts.size - 1) {
                val currX = pts[i].x * widthPt
                val currY = pts[i].y * heightPt
                val nextX = pts[i + 1].x * widthPt
                val nextY = pts[i + 1].y * heightPt
                val midX = (currX + nextX) * 0.5f
                val midY = (currY + nextY) * 0.5f
                path.quadTo(currX, currY, midX, midY)
            }
            val last = pts.last()
            path.lineTo(last.x * widthPt, last.y * heightPt)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawExtraBlockOnCanvas(
        context: Context,
        canvas: Canvas,
        block: ExtraBlock,
        pageWidthPt: Float,
        pageHeightPt: Float
    ) {
        val left = (block.x * pageWidthPt).coerceIn(0f, pageWidthPt - 24f)
        val top = (block.y * pageHeightPt).coerceIn(0f, pageHeightPt - 16f)
        val blockW = (block.width * pageWidthPt).coerceIn(36f, pageWidthPt - left)
        val blockH = (block.height * pageHeightPt).coerceIn(20f, pageHeightPt - top)
        val dst = RectF(left, top, left + blockW, top + blockH)

        when (block) {
            is ExtraBlock.TextBlock -> {
                if (block.content.isBlank()) return
                val rawArgb = block.colorHex.toInt()
                val textColor = if (Color.red(rawArgb) > 230 && Color.green(rawArgb) > 230 && Color.blue(rawArgb) > 230) {
                    Color.rgb(15, 23, 42)
                } else {
                    rawArgb
                }
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = (block.fontSizeSp * 0.72f).coerceIn(8f, 22f)
                }
                val layout = StaticLayout.Builder
                    .obtain(block.content, 0, block.content.length, tp, blockW.toInt().coerceAtLeast(24))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                canvas.save()
                canvas.translate(left, top)
                layout.draw(canvas)
                canvas.restore()
            }
            is ExtraBlock.ImageBlock -> {
                val bmp = decodeBitmapForPdf(context, block.uri, 1024) ?: return
                try {
                    val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(bmp, null, dst, imgPaint)
                } finally {
                    bmp.recycle()
                }
            }
            is ExtraBlock.FormulaBlock -> {
                val text = block.displayLatex.ifBlank { block.latex }.trim()
                if (text.isEmpty()) return
                val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(241, 245, 249)
                    style = Paint.Style.FILL
                }
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(100, 116, 139)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f
                }
                canvas.drawRoundRect(dst, 4f, 4f, bg)
                canvas.drawRoundRect(dst, 4f, 4f, border)
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(15, 23, 42)
                    textSize = 10.5f
                    typeface = Typeface.MONOSPACE
                }
                val layout = StaticLayout.Builder
                    .obtain(text, 0, text.length, tp, (blockW - 12f).toInt().coerceAtLeast(20))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                canvas.save()
                canvas.translate(left + 6f, top + 6f)
                layout.draw(canvas)
                canvas.restore()
            }
            else -> Unit
        }
    }

    private fun decodeBitmapForPdf(context: Context, pathOrUri: String, maxDimPx: Int): android.graphics.Bitmap? {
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
            while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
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
}
