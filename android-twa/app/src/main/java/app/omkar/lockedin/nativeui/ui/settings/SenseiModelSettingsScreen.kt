package app.omkar.lockedin.nativeui.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ai.local.DeviceAiCapabilityDetector
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelStorage
import app.omkar.lockedin.nativeui.ai.local.SenseiModelManager
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.LockedInPalette
import kotlinx.coroutines.launch

/**
 * v3.6.0 G3: Dialog wrapper exposing transparent Sensei Local AI (LiteRT-LM v0.21.0) storage path,
 * exact file size, live download progress bar, and explicit fallback UI states.
 */
@Composable
fun SenseiModelSettingsDialog(
    palette: LockedInPalette,
    modelDownloadUrl: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) {
        val tier = DeviceAiCapabilityDetector.detect(context).tier
        val spec = LocalAiModelCatalog.specForTier(tier) ?: LocalAiModelCatalog.GEMMA_3_1B
        SenseiModelManager(
            modelsDirectory = LocalAiModelStorage.modelsDir(context),
            spec = spec
        )
    }
    val status by manager.status.collectAsState()

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sensei Local AI Model", fontWeight = FontWeight.Bold) },
        text = {
            SenseiModelSettingsContent(
                status = status,
                palette = palette,
                onStartDownload = {
                    val job = scope.launch {
                        manager.downloadFromManifestOrUrl(explicitUrl = modelDownloadUrl)
                    }
                    manager.attachDownloadJob(job)
                },
                onCancelDownload = { manager.cancelDownload() },
                onRetryDownload = {
                    val job = scope.launch {
                        manager.downloadFromManifestOrUrl(explicitUrl = modelDownloadUrl)
                    }
                    manager.attachDownloadJob(job)
                },
                onDeleteModel = { manager.deleteModel() },
                onRefresh = { manager.refresh() }
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Pure stateless Compose UI for Sensei AI transparency & management.
 * Supports direct ComposeTestRule testing across all 4 fallback states:
 * [SenseiModelStatus.ModelMissing], [SenseiModelStatus.Downloading],
 * [SenseiModelStatus.DownloadFailed], and [SenseiModelStatus.Ready].
 */
@Composable
fun SenseiModelSettingsContent(
    status: SenseiModelStatus,
    palette: LockedInPalette,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onDeleteModel: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inferenceAllowed = LocalAiModelStorage.canStartInference(status)
    val badgeLabel = when (status) {
        is SenseiModelStatus.ModelMissing -> "Model Missing"
        is SenseiModelStatus.Downloading -> "Downloading"
        is SenseiModelStatus.DownloadFailed -> "Download Failed"
        is SenseiModelStatus.Ready -> if (status.verifiedSha256) "Verified & Ready" else "Unverified File"
    }
    val badgeColor = when (status) {
        is SenseiModelStatus.ModelMissing -> AmberStreak
        is SenseiModelStatus.Downloading -> palette.primary
        is SenseiModelStatus.DownloadFailed -> CrimsonAlert
        is SenseiModelStatus.Ready -> if (status.verifiedSha256) EmeraldFocus else AmberStreak
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Runtime + Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = LocalAiModelStorage.RUNTIME_LABEL,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset.Zero }
                    .graphicsLayer { alpha = 1f }
                    .drawWithCache {
                        val corner = CornerRadius(999f, 999f)
                        val fill = badgeColor.copy(alpha = 0.18f)
                        onDrawBehind {
                            drawRoundRect(color = fill, cornerRadius = corner)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Exact Storage & Size Details Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(palette.surface2.copy(alpha = 0.55f))
                .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${status.spec.displayName} (${status.spec.quantization} · CPU XNNPACK default)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = "Storage path:",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = status.targetPath,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = palette.textPrimary
            )
            val diskLine = when (status) {
                is SenseiModelStatus.Ready ->
                    "On disk: ${LocalAiModelStorage.formatBytes(status.fileSizeBytes)} (expected ~${LocalAiModelStorage.formatBytes(status.spec.diskSizeBytes)})"
                is SenseiModelStatus.Downloading ->
                    "Downloaded: ${LocalAiModelStorage.formatBytes(status.bytesDownloaded)} / ${LocalAiModelStorage.formatBytes(status.totalBytes)}"
                else ->
                    "Required space: ${LocalAiModelStorage.formatBytes(status.spec.diskSizeBytes)}"
            }
            Text(
                text = diskLine,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }

        // State-specific UI & Progress Bar
        when (status) {
            is SenseiModelStatus.ModelMissing -> {
                Text(
                    text = "Sensei local weights are not installed yet. Cloud BYOK still works, and on-device inference stays locked until the model finishes downloading and passes SHA-256 verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onStartDownload
                ) {
                    Text("Download ${status.spec.displayName}")
                }
            }

            is SenseiModelStatus.Downloading -> {
                val pct = (status.progressFraction * 100f).toInt()
                Text(
                    text = "Downloading ${status.spec.displayName}… $pct%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                SenseiDownloadProgressBar(
                    progress = status.progressFraction,
                    trackColor = palette.surface2,
                    fillColor = palette.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .semantics { contentDescription = "Model download progress $pct percent" }
                )
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCancelDownload
                ) {
                    Text("Cancel Download")
                }
            }

            is SenseiModelStatus.DownloadFailed -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(CrimsonAlert.copy(alpha = 0.12f))
                        .border(1.dp, CrimsonAlert.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Download failed — local inference disabled",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonAlert
                    )
                    Text(
                        text = status.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onRetryDownload
                ) {
                    Text("Retry Download")
                }
            }

            is SenseiModelStatus.Ready -> {
                Text(
                    text = if (status.verifiedSha256) {
                        "Checksum verified on disk. Local Sensei Socratic hints are ready (thermal-gated)."
                    } else {
                        "A file exists at the storage path, but SHA-256 verification has not passed. Inference remains locked until verified or re-downloaded."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.verifiedSha256) EmeraldFocus else AmberStreak
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onRefresh
                    ) {
                        Text("Re-verify")
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDeleteModel
                    ) {
                        Text("Delete Model", color = CrimsonAlert)
                    }
                }
            }
        }

        Spacer(Modifier.height(2.dp))
        Text(
            text = if (inferenceAllowed) {
                "Inference Gate: UNLOCKED (verified on disk)"
            } else {
                "Inference Gate: LOCKED (model must be fully verified on disk)"
            },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (inferenceAllowed) EmeraldFocus else palette.textMuted
        )
    }
}

@Composable
private fun SenseiDownloadProgressBar(
    progress: Float,
    trackColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .offset { IntOffset.Zero }
            .graphicsLayer { clip = true }
            .drawWithCache {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                onDrawBehind {
                    drawRoundRect(color = trackColor, cornerRadius = corner)
                    if (clamped > 0f) {
                        drawRoundRect(
                            color = fillColor,
                            size = Size(width = size.width * clamped, height = size.height),
                            cornerRadius = corner
                        )
                    }
                }
            }
    )
}
