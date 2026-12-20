package app.omkar.lockedin.nativeui.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.CrashLogger
import app.omkar.lockedin.nativeui.data.CrashFreeLogic
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Milestone H12: App Health / Crash-Free Dashboard (F14) in Insights Overview.
 */
@Composable
fun CrashFreeSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val summary by produceState(
        initialValue = CrashFreeLogic.Summary(0, 0, null, null, "No crashes recorded"),
        key1 = context
    ) {
        value = withContext(Dispatchers.IO) {
            val timestamps = runCatching {
                val dir = CrashLogger.getCrashDir(context)
                dir?.listFiles()?.filter { it.isFile }?.map { it.lastModified() }.orEmpty()
            }.getOrDefault(emptyList())
            CrashFreeLogic.compute(timestamps)
        }
    }

    val lastCrashText = summary.lastCrashTimestampMs?.let { ts ->
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ts))
    } ?: "Never"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "App Health",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Text(
                text = summary.statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (summary.crashesLast7Days == 0) EmeraldFocus else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            text = "Last 7d: ${summary.crashesLast7Days} · Last 30d: ${summary.crashesLast30Days} · Last crash: $lastCrashText",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}
