package app.omkar.lockedin.nativeui.ui.usage

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object UsageExportManager {

    fun exportCsvAndShare(
        context: Context,
        csvContent: String,
        todayKey: String
    ): Result<File> = runCatching {
        val outFile = File(context.cacheDir, "lockedin-study-30d-$todayKey.csv")
        outFile.writeText(csvContent, Charsets.UTF_8)
        shareFile(
            context = context,
            file = outFile,
            mimeType = "text/csv",
            chooserTitle = "Share 30-day Study CSV"
        )
        outFile
    }

    fun exportMonthlyPdfAndShare(
        context: Context,
        heatmap: HeatmapData,
        bestTime: BestTimeStats,
        subjectBalance: SubjectBalanceReport,
        distractionScore: DistractionScoreReport,
        todayKey: String
    ): Result<File> = runCatching {
        val outFile = File(context.cacheDir, "lockedin-monthly-report-$todayKey.pdf")
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        drawMonthlyReport(
            canvas = canvas,
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            heatmap = heatmap,
            bestTime = bestTime,
            subjectBalance = subjectBalance,
            distractionScore = distractionScore,
            todayKey = todayKey
        )

        pdf.finishPage(page)
        FileOutputStream(outFile).use { stream ->
            pdf.writeTo(stream)
        }
        pdf.close()

        shareFile(
            context = context,
            file = outFile,
            mimeType = "application/pdf",
            chooserTitle = "Share Monthly Study Report"
        )
        outFile
    }

    private fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawMonthlyReport(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        heatmap: HeatmapData,
        bestTime: BestTimeStats,
        subjectBalance: SubjectBalanceReport,
        distractionScore: DistractionScoreReport,
        todayKey: String
    ) {
        val bgPaint = Paint().apply { color = Color.rgb(15, 18, 28) }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            isFakeBoldText = true
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14f
            isFakeBoldText = true
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 200, 220)
            textSize = 11f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(130, 142, 165)
            textSize = 10f
        }
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 29, 44)
        }

        val left = 36f
        val contentWidth = pageWidth - 72f
        var y = 48f

        canvas.drawText("LOCKED-IN Study — Monthly Insights Report", left, y, titlePaint)
        y += 18f
        canvas.drawText("Generated locally on $todayKey · 100% on-device", left, y, mutedPaint)
        y += 24f

        // 1. Heatmap section
        val heatmapCardTop = y
        val heatmapCardHeight = 140f
        canvas.drawRoundRect(
            RectF(left, heatmapCardTop, left + contentWidth, heatmapCardTop + heatmapCardHeight),
            12f, 12f, cardPaint
        )
        canvas.drawText("1. Study Consistency (${heatmap.totalDaysActive} active days · ${heatmap.currentStreak}d streak)", left + 16f, heatmapCardTop + 24f, sectionPaint)

        val cellSize = 7.5f
        val gap = 1.6f
        val gridLeft = left + 16f
        val gridTop = heatmapCardTop + 38f
        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (col in heatmap.columns.indices) {
            val column = heatmap.columns[col]
            for (row in column.indices) {
                val cell = column[row]
                if (!cell.isInRange) continue
                cellPaint.color = when (cell.intensity) {
                    0 -> Color.rgb(42, 49, 68)
                    1 -> Color.argb(90, 16, 185, 129)
                    2 -> Color.argb(145, 16, 185, 129)
                    3 -> Color.argb(200, 16, 185, 129)
                    else -> Color.rgb(16, 185, 129)
                }
                val cx = gridLeft + col * (cellSize + gap)
                val cy = gridTop + row * (cellSize + gap)
                canvas.drawRoundRect(RectF(cx, cy, cx + cellSize, cy + cellSize), 2f, 2f, cellPaint)
            }
        }
        y = heatmapCardTop + heatmapCardHeight + 18f

        // 2. Best Time of Day section
        val bestCardTop = y
        val bestCardHeight = 156f
        canvas.drawRoundRect(
            RectF(left, bestCardTop, left + contentWidth, bestCardTop + bestCardHeight),
            12f, 12f, cardPaint
        )
        canvas.drawText("2. Best Time of Day", left + 16f, bestCardTop + 24f, sectionPaint)
        canvas.drawText(bestTime.peakLabel, left + 16f, bestCardTop + 42f, bodyPaint)

        val maxAvg = (bestTime.hourlyAverageMinutes.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val barWidth = (contentWidth - 32f - 23 * 4f) / 24f
        val chartBottom = bestCardTop + 132f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        bestTime.hourlyAverageMinutes.forEachIndexed { hour, avg ->
            val ratio = if (bestTime.hasData) (avg / maxAvg).coerceIn(0f, 1f) else 0f
            val h = 6f + ratio * 66f
            val isPeak = bestTime.hasData && (hour == bestTime.peakStartHour || hour == (bestTime.peakStartHour + 1) % 24)
            barPaint.color = when {
                isPeak -> Color.rgb(129, 140, 248)
                avg > 0f -> Color.rgb(99, 102, 241)
                else -> Color.rgb(42, 49, 68)
            }
            val bx = left + 16f + hour * (barWidth + 4f)
            canvas.drawRoundRect(RectF(bx, chartBottom - h, bx + barWidth, chartBottom), 2f, 2f, barPaint)
        }
        canvas.drawText("00:00", left + 16f, bestCardTop + 146f, mutedPaint)
        canvas.drawText("12:00", left + contentWidth / 2f - 14f, bestCardTop + 146f, mutedPaint)
        canvas.drawText("23:00", left + contentWidth - 44f, bestCardTop + 146f, mutedPaint)
        y = bestCardTop + bestCardHeight + 18f

        // 3. Subject Balance section
        val subjCardTop = y
        val subjCardHeight = 164f
        canvas.drawRoundRect(
            RectF(left, subjCardTop, left + contentWidth, subjCardTop + subjCardHeight),
            12f, 12f, cardPaint
        )
        canvas.drawText("3. Subject Balance (Last 4 Weeks)", left + 16f, subjCardTop + 24f, sectionPaint)
        var sy = subjCardTop + 44f
        val segPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        subjectBalance.weeks.forEach { week ->
            canvas.drawText(week.weekLabel, left + 16f, sy + 10f, mutedPaint)
            val barLeft = left + 92f
            val barTotalW = contentWidth - 150f
            if (week.segments.isEmpty()) {
                segPaint.color = Color.rgb(42, 49, 68)
                canvas.drawRoundRect(RectF(barLeft, sy, barLeft + barTotalW, sy + 12f), 3f, 3f, segPaint)
            } else {
                var sx = barLeft
                week.segments.forEach { seg ->
                    val segW = (barTotalW * seg.fraction).coerceAtLeast(4f)
                    segPaint.color = seg.colorHex.toInt()
                    canvas.drawRect(sx, sy, (sx + segW).coerceAtMost(barLeft + barTotalW), sy + 12f, segPaint)
                    sx += segW
                }
            }
            canvas.drawText(
                String.format(Locale.US, "%.1fh", week.totalMinutes / 60f),
                left + contentWidth - 46f,
                sy + 10f,
                mutedPaint
            )
            sy += 24f
        }
        val neglectNote = if (subjectBalance.neglectedSubjects.isNotEmpty()) {
            "Low coverage (<10% for 2w): ${subjectBalance.neglectedSubjects.joinToString(", ")}"
        } else {
            "All active subjects balanced across recent weeks."
        }
        canvas.drawText(neglectNote, left + 16f, subjCardTop + subjCardHeight - 14f, bodyPaint)
        y = subjCardTop + subjCardHeight + 18f

        // 4. Distraction Score section
        val distCardTop = y
        val distCardHeight = 136f
        canvas.drawRoundRect(
            RectF(left, distCardTop, left + contentWidth, distCardTop + distCardHeight),
            12f, 12f, cardPaint
        )
        canvas.drawText("4. Distraction Score", left + 16f, distCardTop + 24f, sectionPaint)
        val bigScorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 185, 129)
            textSize = 32f
            isFakeBoldText = true
        }
        canvas.drawText("${distractionScore.score}/100", left + 16f, distCardTop + 66f, bigScorePaint)
        canvas.drawText(
            "${distractionScore.verdict} · Clean: ${distractionScore.cleanSessionsCount} · Early stops: ${distractionScore.earlyStoppedCount} · App opens: ${distractionScore.distractingOpensCount}",
            left + 16f,
            distCardTop + 90f,
            bodyPaint
        )
        canvas.drawText(distractionScore.nextAction, left + 16f, distCardTop + 114f, mutedPaint)
    }
}
