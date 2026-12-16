package app.omkar.lockedin.nativeui.ui.focus

import android.app.AppOpsManager
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Process
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.tabular
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class FocusReplaySegmentKind {
    FOCUS,
    PHONE_UNLOCKED,
    DISTRACTION
}

data class AppUsageWindow(
    val packageName: String,
    val appName: String,
    val startMs: Long,
    val endMs: Long
)

data class FocusReplaySegment(
    val startMs: Long,
    val endMs: Long,
    val kind: FocusReplaySegmentKind,
    val label: String
) {
    val durationMinutes: Int
        get() = ((endMs - startMs).coerceAtLeast(0L) / 60_000L).toInt()
}

data class FocusReplaySummary(
    val startMs: Long,
    val endMs: Long,
    val subjectTag: String,
    val focusedMinutes: Int,
    val distractedMinutes: Int,
    val segments: List<FocusReplaySegment>,
    val hasUsagePermission: Boolean
)

object FocusReplayCalculator {

    private const val MAX_DISPLAY_SEGMENTS = 8
    private const val MIN_SEGMENT_MS = 30_000L

    fun formatClockHm(epochMs: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMs))

    /**
     * Pure timeline builder for unit tests and UI rendering.
     * Never exposes app content — only app display names and durations.
     */
    fun buildTimeline(
        sessionStartMs: Long,
        sessionEndMs: Long,
        subjectTag: String,
        appSwitches: List<AppUsageWindow>,
        hasUsagePermission: Boolean,
        launcherPackages: Set<String> = emptySet()
    ): FocusReplaySummary {
        val safeStart = sessionStartMs.coerceAtMost(sessionEndMs)
        val safeEnd = sessionEndMs.coerceAtLeast(safeStart + 60_000L)
        val totalMinutes = ((safeEnd - safeStart) / 60_000L).toInt().coerceAtLeast(1)

        if (!hasUsagePermission || appSwitches.isEmpty()) {
            return FocusReplaySummary(
                startMs = safeStart,
                endMs = safeEnd,
                subjectTag = subjectTag,
                focusedMinutes = totalMinutes,
                distractedMinutes = 0,
                segments = listOf(
                    FocusReplaySegment(
                        startMs = safeStart,
                        endMs = safeEnd,
                        kind = FocusReplaySegmentKind.FOCUS,
                        label = "Focus"
                    )
                ),
                hasUsagePermission = hasUsagePermission
            )
        }

        // Clamp, filter noise, and sort windows inside [safeStart, safeEnd]
        val clamped = appSwitches
            .mapNotNull { w ->
                val s = w.startMs.coerceIn(safeStart, safeEnd)
                val e = w.endMs.coerceIn(safeStart, safeEnd)
                if (e - s < MIN_SEGMENT_MS) null else w.copy(startMs = s, endMs = e)
            }
            .sortedBy { it.startMs }

        val rawSegments = mutableListOf<FocusReplaySegment>()
        var cursor = safeStart

        for (win in clamped) {
            val winStart = win.startMs.coerceAtLeast(cursor)
            if (winStart >= win.endMs) continue

            if (winStart > cursor) {
                rawSegments.add(
                    FocusReplaySegment(
                        startMs = cursor,
                        endMs = winStart,
                        kind = FocusReplaySegmentKind.FOCUS,
                        label = "Focus"
                    )
                )
            }

            val isLauncher = win.packageName in launcherPackages
            val mins = ((win.endMs - winStart) / 60_000L).toInt().coerceAtLeast(1)
            val kind = if (isLauncher) {
                FocusReplaySegmentKind.PHONE_UNLOCKED
            } else {
                FocusReplaySegmentKind.DISTRACTION
            }
            val label = if (isLauncher) {
                "Phone unlocked"
            } else {
                val cleanName = win.appName.ifBlank { "App" }
                "$cleanName $mins min"
            }
            rawSegments.add(
                FocusReplaySegment(
                    startMs = winStart,
                    endMs = win.endMs,
                    kind = kind,
                    label = label
                )
            )
            cursor = win.endMs
        }

        if (cursor < safeEnd) {
            rawSegments.add(
                FocusReplaySegment(
                    startMs = cursor,
                    endMs = safeEnd,
                    kind = FocusReplaySegmentKind.FOCUS,
                    label = "Focus"
                )
            )
        }

        // Merge adjacent FOCUS segments
        val merged = mutableListOf<FocusReplaySegment>()
        for (seg in rawSegments) {
            val prev = merged.lastOrNull()
            if (prev != null && prev.kind == FocusReplaySegmentKind.FOCUS && seg.kind == FocusReplaySegmentKind.FOCUS) {
                merged[merged.lastIndex] = prev.copy(endMs = seg.endMs)
            } else {
                merged.add(seg)
            }
        }

        // Keep one-screen, no-scroll discipline by coalescing if > MAX_DISPLAY_SEGMENTS
        val bounded = if (merged.size <= MAX_DISPLAY_SEGMENTS) {
            merged
        } else {
            merged.take(MAX_DISPLAY_SEGMENTS - 1) + FocusReplaySegment(
                startMs = merged[MAX_DISPLAY_SEGMENTS - 1].startMs,
                endMs = safeEnd,
                kind = FocusReplaySegmentKind.FOCUS,
                label = "Focus (${merged.size - (MAX_DISPLAY_SEGMENTS - 1)} more)"
            )
        }

        val distractedMs = clamped
            .filter { it.packageName !in launcherPackages }
            .sumOf { it.endMs - it.startMs }
        val distractedMins = (distractedMs / 60_000L).toInt().coerceIn(0, totalMinutes)
        val focusedMins = (totalMinutes - distractedMins).coerceAtLeast(0)

        return FocusReplaySummary(
            startMs = safeStart,
            endMs = safeEnd,
            subjectTag = subjectTag,
            focusedMinutes = focusedMins,
            distractedMinutes = distractedMins,
            segments = bounded,
            hasUsagePermission = true
        )
    }
}

object FocusReplayRepository {

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun loadSessionReplay(
        context: Context,
        sessionStartMs: Long,
        sessionEndMs: Long,
        subjectTag: String
    ): FocusReplaySummary {
        val hasPerm = hasUsageAccess(context)
        if (!hasPerm) {
            return FocusReplayCalculator.buildTimeline(
                sessionStartMs = sessionStartMs,
                sessionEndMs = sessionEndMs,
                subjectTag = subjectTag,
                appSwitches = emptyList(),
                hasUsagePermission = false
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return FocusReplayCalculator.buildTimeline(
                sessionStartMs = sessionStartMs,
                sessionEndMs = sessionEndMs,
                subjectTag = subjectTag,
                appSwitches = emptyList(),
                hasUsagePermission = false
            )

        val selfPkg = context.packageName
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcherPackages = pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()

        val windows = mutableListOf<AppUsageWindow>()
        val activeStarts = mutableMapOf<String, Long>()
        val events = usm.queryEvents(sessionStartMs, sessionEndMs)
        val event = UsageEvents.Event()
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (pkg == selfPkg) continue
            val isResumed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val isPaused = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_PAUSED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
            }
            if (isResumed) {
                activeStarts[pkg] = event.timeStamp
            } else if (isPaused) {
                val start = activeStarts.remove(pkg) ?: continue
                if (event.timeStamp > start) {
                    windows.add(
                        AppUsageWindow(
                            packageName = pkg,
                            appName = resolveAppLabel(pm, pkg),
                            startMs = start,
                            endMs = event.timeStamp
                        )
                    )
                }
            }
        }
        activeStarts.forEach { (pkg, start) ->
            if (sessionEndMs > start) {
                windows.add(
                    AppUsageWindow(
                        packageName = pkg,
                        appName = resolveAppLabel(pm, pkg),
                        startMs = start,
                        endMs = sessionEndMs
                    )
                )
            }
        }

        return FocusReplayCalculator.buildTimeline(
            sessionStartMs = sessionStartMs,
            sessionEndMs = sessionEndMs,
            subjectTag = subjectTag,
            appSwitches = windows,
            hasUsagePermission = true,
            launcherPackages = launcherPackages
        )
    }

    private fun resolveAppLabel(pm: PackageManager, pkg: String): String = runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString()
    }.getOrDefault(pkg.substringAfterLast('.'))

    fun shareReplayImage(context: Context, summary: FocusReplaySummary): Result<File> = runCatching {
        val width = 1080
        val rowCount = summary.segments.size.coerceAtLeast(1)
        val height = (440 + rowCount * 68).coerceIn(640, 1350)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(android.graphics.Color.parseColor("#0B0E14"))

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#141923")
        }
        canvas.drawRoundRect(RectF(48f, 48f, width - 48f, height - 48f), 36f, 36f, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = android.graphics.Color.argb(30, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(48f, 48f, width - 48f, height - 48f), 36f, 36f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 28f
        }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#94A3B8")
            textSize = 26f
            typeface = Typeface.MONOSPACE
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 26f
        }
        val focusBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EmeraldFocus.toArgb()
        }
        val distractBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#F59E0B")
        }

        canvas.drawText("Focus Replay", 96f, 128f, titlePaint)
        val subjectText = summary.subjectTag.ifBlank { "Focus Session" }
        canvas.drawText(subjectText, 96f, 174f, subPaint)

        val totalSpan = (summary.endMs - summary.startMs).coerceAtLeast(60_000L).toFloat()
        var y = 240f
        for (seg in summary.segments) {
            val clock = FocusReplayCalculator.formatClockHm(seg.startMs)
            canvas.drawText(clock, 96f, y + 26f, timePaint)

            val ratio = ((seg.endMs - seg.startMs).toFloat() / totalSpan).coerceIn(0.06f, 1f)
            val barMaxW = 340f
            val barW = (barMaxW * ratio).coerceAtLeast(24f)
            val barPaint = if (seg.kind == FocusReplaySegmentKind.FOCUS) focusBarPaint else distractBarPaint
            canvas.drawRoundRect(RectF(210f, y + 4f, 210f + barW, y + 30f), 10f, 10f, barPaint)

            canvas.drawText(seg.label, 574f, y + 26f, labelPaint)
            y += 64f
        }

        val endClock = FocusReplayCalculator.formatClockHm(summary.endMs)
        canvas.drawText(endClock, 96f, height - 110f, timePaint)
        val footer = "Done · ${summary.focusedMinutes} min focused · ${summary.distractedMinutes} min distracted"
        canvas.drawText(footer, 210f, height - 110f, titlePaint.apply { textSize = 28f })

        val outFile = File(context.cacheDir, "lockedin-focus-replay-${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, stream)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share Focus Replay").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }
}

@Composable
fun FocusReplayDialog(
    summary: FocusReplaySummary,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val totalSpan = remember(summary) {
        (summary.endMs - summary.startMs).coerceAtLeast(60_000L).toFloat()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(palette.surface2)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(Dimens.radiusLg))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Focus Replay",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = summary.subjectTag.ifBlank { "Focus Session" },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            if (!summary.hasUsagePermission) {
                Text(
                    text = "Usage access not granted — showing session window only.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }

            // One-screen, no-scroll timeline
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.segments.forEach { seg ->
                    val ratio = ((seg.endMs - seg.startMs).toFloat() / totalSpan).coerceIn(0.08f, 1f)
                    val barColor = when (seg.kind) {
                        FocusReplaySegmentKind.FOCUS -> palette.success
                        FocusReplaySegmentKind.PHONE_UNLOCKED -> palette.textSecondary.copy(alpha = 0.45f)
                        FocusReplaySegmentKind.DISTRACTION -> AmberStreak
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = FocusReplayCalculator.formatClockHm(seg.startMs),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = palette.textSecondary,
                            modifier = Modifier.width(44.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.9f)
                                .height(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(barColor)
                            )
                        }
                        Text(
                            text = seg.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface1)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = FocusReplayCalculator.formatClockHm(summary.endMs),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = palette.textSecondary
                )
                Text(
                    text = "Done · ${summary.focusedMinutes} min focused · ${summary.distractedMinutes} min distracted",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text(stringResource(R.string.rooms_close))
                }
                Button(
                    onClick = { FocusReplayRepository.shareReplayImage(context, summary) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null, // decorative
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.referral_share_cta))
                }
            }
        }
    }
}
