package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import app.omkar.lockedin.R
import java.io.File
import java.io.FileOutputStream

enum class ReportCardFormat(val width: Int, val height: Int, val label: String) {
    STORY(1080, 1920, "Story (9:16)"),
    SQUARE(1080, 1080, "Post (1:1)")
}

data class ReportCardLayout(
    val width: Int,
    val height: Int,
    val outerPadding: Float,
    val cardLeft: Float,
    val cardTop: Float,
    val cardRight: Float,
    val cardBottom: Float,
    val headerY: Float,
    val heroHoursText: String,
    val heroY: Float,
    val deltaText: String,
    val streakText: String,
    val bestSubjectText: String,
    val bestSubjectMinutesText: String,
    val subjectBarsTop: Float,
    val subjectRowHeight: Float,
    val maxSubjectsShown: Int,
    val footerTop: Float,
    val qrSize: Float,
    val appLinkText: String,
    val optionalName: String?
)

/**
 * Pure geometry and content calculator for the shareable weekly report card.
 * Kept free of Android framework graphics calls so JVM tests can verify both
 * 1080x1920 and 1080x1080 layouts have zero clipping.
 */
object ReportCardLayoutCalculator {
    const val APP_LINK = "github.com/omkar-107/locked-in-study"

    fun formatTotalHours(weekMinutes: Int): String {
        val safe = weekMinutes.coerceAtLeast(0)
        val hrs = safe / 60
        val mins = safe % 60
        return when {
            hrs == 0 -> "${mins}m"
            mins == 0 -> "${hrs}h"
            else -> "${hrs}h ${mins}m"
        }
    }

    fun compute(
        report: WeeklyReport,
        format: ReportCardFormat,
        optionalName: String? = null
    ): ReportCardLayout {
        val w = format.width.toFloat()
        val h = format.height.toFloat()
        val isStory = format == ReportCardFormat.STORY
        val outerPad = 64f
        val cardLeft = outerPad
        val cardTop = if (isStory) 140f else 64f
        val cardRight = w - outerPad
        val cardBottom = h - (if (isStory) 140f else 64f)

        val deltaPrefix = if (report.deltaMinutes >= 0) "+" else "-"
        val deltaShort = "$deltaPrefix${RetentionLogic.formatMinutesShort(kotlin.math.abs(report.deltaMinutes))}"
        val bestSub = report.subjectSplit.firstOrNull()
        val bestSubjectText = bestSub?.subject?.take(24) ?: "General Focus"
        val bestSubjectMinutesText = if (bestSub != null) {
            RetentionLogic.formatMinutesShort(bestSub.minutes)
        } else {
            "—"
        }

        val headerY = cardTop + (if (isStory) 110f else 84f)
        val heroY = headerY + (if (isStory) 220f else 155f)
        val subjectBarsTop = heroY + (if (isStory) 360f else 245f)
        val subjectRowHeight = if (isStory) 96f else 72f
        val maxSubjects = 3
        val qrSize = if (isStory) 136f else 110f
        val footerTop = cardBottom - qrSize - 56f

        return ReportCardLayout(
            width = format.width,
            height = format.height,
            outerPadding = outerPad,
            cardLeft = cardLeft,
            cardTop = cardTop,
            cardRight = cardRight,
            cardBottom = cardBottom,
            headerY = headerY,
            heroHoursText = formatTotalHours(report.weekMinutes),
            heroY = heroY,
            deltaText = "$deltaShort vs last week",
            streakText = "${report.streakDays}d streak",
            bestSubjectText = bestSubjectText,
            bestSubjectMinutesText = bestSubjectMinutesText,
            subjectBarsTop = subjectBarsTop,
            subjectRowHeight = subjectRowHeight,
            maxSubjectsShown = maxSubjects,
            footerTop = footerTop,
            qrSize = qrSize,
            appLinkText = APP_LINK,
            optionalName = optionalName?.trim()?.takeIf { it.isNotBlank() }?.take(32)
        )
    }
}

object WeeklyReportCardRenderer {

    fun renderToBitmap(
        report: WeeklyReport,
        format: ReportCardFormat,
        optionalName: String? = null
    ): Bitmap {
        val layout = ReportCardLayoutCalculator.compute(report, format, optionalName)
        val bitmap = Bitmap.createBitmap(layout.width, layout.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = layout.width.toFloat()
        val h = layout.height.toFloat()
        val isStory = format == ReportCardFormat.STORY

        // 1. Dark background matching LOCKED-IN palette
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(Color.parseColor("#070B14"), Color.parseColor("#0F172A"), Color.parseColor("#0B1120")),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Subtle emerald glow at top-right
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 16, 185, 129)
        }
        canvas.drawCircle(w * 0.85f, h * 0.14f, w * 0.34f, glowPaint)

        // 2. Main card surface
        val cardRect = RectF(layout.cardLeft, layout.cardTop, layout.cardRight, layout.cardBottom)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#1E293B")
        }
        canvas.drawRoundRect(cardRect, 44f, 44f, borderPaint)

        val innerLeft = layout.cardLeft + 56f
        val innerRight = layout.cardRight - 56f
        val innerWidth = innerRight - innerLeft

        // 3. Header: LOCKED-IN + optional student name
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10B981")
            textSize = if (isStory) 34f else 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        canvas.drawText("LOCKED-IN STUDY", innerLeft, layout.headerY, brandPaint)

        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = if (isStory) 28f else 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val subtitle = if (layout.optionalName != null) {
            "Weekly Report • ${layout.optionalName}"
        } else {
            "Weekly Study Report"
        }
        canvas.drawText(subtitle, innerLeft, layout.headerY + 44f, subHeaderPaint)

        // 4. Hero metric: Total hours this week
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textSize = if (isStory) 136f else 108f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(layout.heroHoursText, innerLeft, layout.heroY, heroPaint)

        val deltaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (report.deltaMinutes >= 0) Color.parseColor("#34D399") else Color.parseColor("#FBBF24")
            textSize = if (isStory) 32f else 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(layout.deltaText, innerLeft, layout.heroY + 54f, deltaPaint)

        // 5. Two stat pills: Streak length & Best subject
        val pillTop = layout.heroY + (if (isStory) 110f else 88f)
        val pillHeight = if (isStory) 160f else 124f
        val pillGap = 24f
        val pillWidth = (innerWidth - pillGap) / 2f

        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
        }
        val pillLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = if (isStory) 26f else 22f
        }
        val streakValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = if (isStory) 48f else 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bestValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textSize = if (isStory) 38f else 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val leftPill = RectF(innerLeft, pillTop, innerLeft + pillWidth, pillTop + pillHeight)
        canvas.drawRoundRect(leftPill, 28f, 28f, pillBgPaint)
        canvas.drawText("STREAK", leftPill.left + 28f, leftPill.top + 48f, pillLabelPaint)
        canvas.drawText(layout.streakText, leftPill.left + 28f, leftPill.top + (if (isStory) 114f else 94f), streakValuePaint)

        val rightPill = RectF(leftPill.right + pillGap, pillTop, innerRight, pillTop + pillHeight)
        canvas.drawRoundRect(rightPill, 28f, 28f, pillBgPaint)
        canvas.drawText("BEST SUBJECT", rightPill.left + 28f, rightPill.top + 48f, pillLabelPaint)
        canvas.drawText(
            trimToWidth(layout.bestSubjectText, bestValuePaint, pillWidth - 56f),
            rightPill.left + 28f,
            rightPill.top + (if (isStory) 104f else 88f),
            bestValuePaint
        )
        canvas.drawText(
            layout.bestSubjectMinutesText,
            rightPill.left + 28f,
            rightPill.top + (if (isStory) 140f else 114f),
            pillLabelPaint
        )

        // 6. Top subjects breakdown
        val subjects = report.subjectSplit.take(layout.maxSubjectsShown)
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = if (isStory) 28f else 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        if (subjects.isNotEmpty()) {
            canvas.drawText("TOP SUBJECTS", innerLeft, layout.subjectBarsTop - 28f, sectionTitlePaint)
            val maxMins = subjects.maxOf { it.minutes }.coerceAtLeast(1)
            val barColors = intArrayOf(
                Color.parseColor("#10B981"),
                Color.parseColor("#6366F1"),
                Color.parseColor("#38BDF8")
            )
            val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F8FAFC")
                textSize = if (isStory) 30f else 25f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val rowMinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = if (isStory) 28f else 24f
                textAlign = Paint.Align.RIGHT
            }
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
            }

            subjects.forEachIndexed { idx, item ->
                val rowTop = layout.subjectBarsTop + idx * layout.subjectRowHeight
                if (rowTop + 56f < layout.footerTop - 20f) {
                    canvas.drawText(
                        trimToWidth(item.subject, rowTextPaint, innerWidth * 0.65f),
                        innerLeft,
                        rowTop + 26f,
                        rowTextPaint
                    )
                    canvas.drawText(
                        RetentionLogic.formatMinutesShort(item.minutes),
                        innerRight,
                        rowTop + 26f,
                        rowMinPaint
                    )
                    val barTop = rowTop + 42f
                    val barBottom = barTop + 16f
                    canvas.drawRoundRect(RectF(innerLeft, barTop, innerRight, barBottom), 8f, 8f, trackPaint)
                    val fillW = (innerWidth * (item.minutes.toFloat() / maxMins.toFloat())).coerceAtLeast(20f)
                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = barColors[idx % barColors.size]
                    }
                    canvas.drawRoundRect(RectF(innerLeft, barTop, innerLeft + fillW, barBottom), 8f, 8f, fillPaint)
                }
            }
        }

        // 7. Footer: App badge + deterministic QR-style mark + link
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            strokeWidth = 2f
        }
        canvas.drawLine(innerLeft, layout.footerTop - 24f, innerRight, layout.footerTop - 24f, dividerPaint)

        val qrLeft = innerRight - layout.qrSize
        val qrTop = layout.footerTop
        drawMiniBadgeMatrix(canvas, qrLeft, qrTop, layout.qrSize)

        val footerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
            textSize = if (isStory) 34f else 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerLinkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#60A5FA")
            textSize = if (isStory) 24f else 21f
        }
        canvas.drawText("LOCKED-IN Study", innerLeft, qrTop + 46f, footerTitlePaint)
        canvas.drawText(
            trimToWidth(layout.appLinkText, footerLinkPaint, innerWidth - layout.qrSize - 32f),
            innerLeft,
            qrTop + 88f,
            footerLinkPaint
        )

        return bitmap
    }

    private fun drawMiniBadgeMatrix(canvas: Canvas, left: Float, top: Float, size: Float) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
        canvas.drawRoundRect(RectF(left, top, left + size, top + size), 16f, 16f, bg)

        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
        val pad = size * 0.12f
        val grid = 7
        val cell = (size - 2 * pad) / grid
        val pattern = arrayOf(
            "1110111",
            "1010101",
            "1110111",
            "0001000",
            "1111011",
            "1010110",
            "1110101"
        )
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                if (pattern[r][c] == '1') {
                    val x = left + pad + c * cell
                    val y = top + pad + r * cell
                    canvas.drawRect(x, y, x + cell - 1f, y + cell - 1f, dark)
                }
            }
        }
    }

    private fun trimToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }

    /**
     * Renders the report card to app cache and opens the Android share sheet.
     * Never uploads the image anywhere.
     */
    fun shareWeeklyReportCard(
        context: Context,
        report: WeeklyReport,
        format: ReportCardFormat,
        optionalName: String? = null
    ): Boolean {
        return runCatching {
            val bitmap = renderToBitmap(report, format, optionalName)
            val outFile = File(context.cacheDir, "lockedin-weekly-report-${format.name.lowercase()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bitmap.recycle()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, context.getString(R.string.weekly_report_share_text))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, context.getString(R.string.weekly_report_share_chooser))
            )
            true
        }.getOrDefault(false)
    }
}
