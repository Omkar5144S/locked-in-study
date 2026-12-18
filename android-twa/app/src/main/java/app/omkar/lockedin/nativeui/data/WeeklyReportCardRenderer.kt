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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ReportCardFormat(val width: Int, val height: Int, val label: String) {
    STORY(1080, 1920, "Story (9:16)"),
    SQUARE(1080, 1080, "Post (1:1)")
}

data class RecapExtras(
    val masteryDeltaText: String = "",
    val mockTrendText: String = "",
    val constellationNodes: List<Float> = emptyList(),
    val constellationSummary: String = "",
    val inviteCode: String = ""
)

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
    val insightsBandTop: Float,
    val footerTop: Float,
    val qrSize: Float,
    val appLinkText: String,
    val optionalName: String?,
    val extras: RecapExtras = RecapExtras()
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
        optionalName: String? = null,
        extras: RecapExtras = RecapExtras()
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
        val insightsBandTop = (subjectBarsTop + maxSubjects * subjectRowHeight + (if (isStory) 36f else 16f))
            .coerceAtMost(footerTop - (if (isStory) 180f else 120f))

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
            insightsBandTop = insightsBandTop,
            footerTop = footerTop,
            qrSize = qrSize,
            appLinkText = APP_LINK,
            optionalName = optionalName?.trim()?.takeIf { it.isNotBlank() }?.take(32),
            extras = extras
        )
    }
}

object WeeklyReportCardRenderer {

    fun renderToBitmap(
        report: WeeklyReport,
        format: ReportCardFormat,
        optionalName: String? = null,
        extras: RecapExtras = RecapExtras()
    ): Bitmap {
        val layout = ReportCardLayoutCalculator.compute(report, format, optionalName, extras)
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

        // 6b. R4 Insights band: Mastery delta, Mock trend, Mini Constellation snapshot
        val extras = layout.extras
        val hasInsights = extras.masteryDeltaText.isNotBlank() ||
            extras.mockTrendText.isNotBlank() ||
            extras.constellationNodes.isNotEmpty()
        if (hasInsights && layout.insightsBandTop + 88f < layout.footerTop - 28f) {
            val bandTop = layout.insightsBandTop
            val bandBottom = (layout.footerTop - 36f).coerceAtMost(bandTop + (if (isStory) 168f else 112f))
            val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111C30") }
            canvas.drawRoundRect(RectF(innerLeft, bandTop, innerRight, bandBottom), 18f, 18f, bandPaint)

            val miniGraphSize = (bandBottom - bandTop - 24f).coerceIn(56f, 120f)
            val textMaxW = innerWidth - miniGraphSize - 44f
            var textY = bandTop + (if (isStory) 42f else 34f)

            val insightHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#34D399")
                textSize = if (isStory) 24f else 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val insightBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
                textSize = if (isStory) 26f else 21f
            }
            if (extras.masteryDeltaText.isNotBlank()) {
                canvas.drawText(trimToWidth(extras.masteryDeltaText, insightHeadPaint, textMaxW), innerLeft + 18f, textY, insightHeadPaint)
                textY += if (isStory) 38f else 30f
            }
            if (extras.mockTrendText.isNotBlank() && textY < bandBottom - 14f) {
                canvas.drawText(trimToWidth(extras.mockTrendText, insightBodyPaint, textMaxW), innerLeft + 18f, textY, insightBodyPaint)
                textY += if (isStory) 36f else 28f
            }
            if (extras.constellationSummary.isNotBlank() && textY < bandBottom - 10f) {
                canvas.drawText(trimToWidth(extras.constellationSummary, insightBodyPaint, textMaxW), innerLeft + 18f, textY, insightBodyPaint)
            }

            if (extras.constellationNodes.isNotEmpty()) {
                drawMiniConstellation(
                    canvas = canvas,
                    nodes = extras.constellationNodes.take(8),
                    left = innerRight - miniGraphSize - 16f,
                    top = bandTop + 12f,
                    size = miniGraphSize
                )
            }
        }

        // 7. Footer: App badge + deterministic QR-style mark + link + invite code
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
        val linkLine = if (layout.extras.inviteCode.isNotBlank()) {
            "Invite code: ${layout.extras.inviteCode} • ${layout.appLinkText}"
        } else {
            layout.appLinkText
        }
        canvas.drawText(
            trimToWidth(linkLine, footerLinkPaint, innerWidth - layout.qrSize - 32f),
            innerLeft,
            qrTop + 88f,
            footerLinkPaint
        )

        return bitmap
    }

    private fun drawMiniConstellation(
        canvas: Canvas,
        nodes: List<Float>,
        left: Float,
        top: Float,
        size: Float
    ) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 96, 165, 250)
            strokeWidth = 2.5f
        }
        val cx = left + size / 2f
        val cy = top + size / 2f
        val radius = size * 0.36f
        val pts = nodes.mapIndexed { idx, _ ->
            val angle = (idx.toFloat() / nodes.size.coerceAtLeast(1)) * (2.0 * Math.PI) - (Math.PI / 2.0)
            Pair(cx + (Math.cos(angle) * radius).toFloat(), cy + (Math.sin(angle) * radius).toFloat())
        }
        for (i in pts.indices) {
            val next = pts[(i + 1) % pts.size]
            canvas.drawLine(pts[i].first, pts[i].second, next.first, next.second, linePaint)
            canvas.drawLine(cx, cy, pts[i].first, pts[i].second, linePaint)
        }
        val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#34D399") }
        canvas.drawCircle(cx, cy, 6f, centerPaint)
        pts.forEachIndexed { idx, (px, py) ->
            val strength = nodes[idx].coerceIn(0f, 1f)
            val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (strength >= 0.7f) Color.parseColor("#10B981")
                else if (strength >= 0.4f) Color.parseColor("#38BDF8")
                else Color.parseColor("#F59E0B")
            }
            canvas.drawCircle(px, py, 4.5f + strength * 3.5f, nodePaint)
        }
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

    suspend fun buildRecapExtras(context: Context): RecapExtras {
        val inviteCode = runCatching { ReferralRepository.getMyInviteCode(context) }.getOrDefault("")
        val statsMap = runCatching { PyqBankStore.getStats(context) }.getOrDefault(emptyMap())
        val chapters = runCatching {
            chapterAccuracyWithRepoFallback(context, withContext(Dispatchers.IO) { PyqBankStore.loadBundled(context) })
        }.getOrDefault(emptyList())
        val nodes = chapters.take(8).map { ch ->
            if (ch.attempted > 0) (ch.correct.toFloat() / ch.attempted.toFloat()).coerceIn(0f, 1f) else 0f
        }
        val masteryText = if (chapters.isNotEmpty()) {
            val strong = chapters.count { it.attempted > 0 && (it.correct * 100 / it.attempted) >= 70 }
            "Constellation: $strong/${chapters.size} chapters strong"
        } else {
            "Constellation: Ready to map"
        }
        val totalAttempted = statsMap.values.sumOf { it.attempted }
        val totalCorrect = statsMap.values.sumOf { it.correct }
        val pyqAccuracy = if (totalAttempted > 0) (totalCorrect * 100) / totalAttempted else 0
        val history = runCatching { CbtSessionStore.loadHistory(context) }.getOrDefault(emptyList())
        val scoredHistory = history.filter { it.accuracyPercent != null }
        val mockTrend = when {
            scoredHistory.size >= 2 -> {
                val latest = scoredHistory.first().accuracyPercent ?: 0
                val prev = scoredHistory[1].accuracyPercent ?: 0
                val delta = latest - prev
                val sign = if (delta >= 0) "+" else ""
                "Mock trend: $latest% ($sign$delta% vs prev)"
            }
            scoredHistory.size == 1 -> "Latest mock: ${scoredHistory.first().accuracyPercent ?: 0}%"
            else -> ""
        }
        return RecapExtras(
            masteryDeltaText = masteryText,
            mockTrendText = mockTrend,
            constellationNodes = nodes,
            constellationSummary = if (totalAttempted > 0) {
                "$totalAttempted PYQs • $pyqAccuracy% accuracy"
            } else "",
            inviteCode = inviteCode
        )
    }

    /**
     * Renders the report card to app cache and opens the Android share sheet.
     * Never uploads the image anywhere.
     */
    suspend fun shareWeeklyReportCard(
        context: Context,
        report: WeeklyReport,
        format: ReportCardFormat,
        optionalName: String? = null,
        extras: RecapExtras? = null
    ): Boolean {
        return runCatching {
            val resolvedExtras = extras ?: buildRecapExtras(context)
            val bitmap = renderToBitmap(report, format, optionalName, resolvedExtras)
            val outFile = File(context.cacheDir, "lockedin-weekly-report-${format.name.lowercase()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bitmap.recycle()

            val baseText = context.getString(R.string.weekly_report_share_text)
            val shareText = if (resolvedExtras.inviteCode.isNotBlank()) {
                "$baseText\n${ReferralLogic.buildShareMessage(resolvedExtras.inviteCode)}"
            } else {
                baseText
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, shareText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            app.omkar.lockedin.nativeui.audio.UiSoundPlayer.playSuccess(context)
            context.startActivity(
                Intent.createChooser(shareIntent, context.getString(R.string.weekly_report_share_chooser))
            )
            true
        }.getOrDefault(false)
    }
}
