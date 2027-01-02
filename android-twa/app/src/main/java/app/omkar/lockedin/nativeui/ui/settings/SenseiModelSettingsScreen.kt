package app.omkar.lockedin.nativeui.ui.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ai.local.DeviceAiCapabilityDetector
import app.omkar.lockedin.nativeui.ai.local.DownloadRoutingPolicy
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelCatalog
import app.omkar.lockedin.nativeui.ai.local.LocalAiModelStorage
import app.omkar.lockedin.nativeui.ai.local.LocalModelSpec
import app.omkar.lockedin.nativeui.ai.local.ResumableModelDownloader
import app.omkar.lockedin.nativeui.ai.local.SenseiModelManager
import app.omkar.lockedin.nativeui.ai.local.SenseiModelStatus
import app.omkar.lockedin.nativeui.ai.local.SenseiSelfTestResult
import app.omkar.lockedin.nativeui.ui.components.DownloadDidYouKnowTipCard
import app.omkar.lockedin.nativeui.ui.components.DownloadTipCatalog
import app.omkar.lockedin.nativeui.ui.components.LinearWavyProgressIndicator
import app.omkar.lockedin.nativeui.ui.components.ThemeAwareSpotlightOverlay
import app.omkar.lockedin.nativeui.ui.state.ActionableEmptyState
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.LockedInPalette
import kotlinx.coroutines.launch

/**
 * v3.6.0 G3 / v3.6.14 G3: Dialog wrapper exposing transparent Sensei Local AI (LiteRT-LM v0.21.0)
 * storage path, exact file size, expressive lambda-deferred wavy progress bar, OEM routing
 * guidance, and explicit actionable fallback UI states.
 */
@Composable
fun SenseiModelSettingsDialog(
    palette: LockedInPalette,
    modelDownloadUrl: String? = null,
    showDiscoverySpotlight: Boolean = false,
    onDismissSpotlight: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capabilities = remember(context) { DeviceAiCapabilityDetector.detect(context) }
    val recommendedSpec = remember(capabilities) {
        LocalAiModelCatalog.recommendSpecForDevice(
            totalRamBytes = capabilities.totalRamBytes,
            thermalHeadroom = capabilities.thermalHeadroom
        )
    }
    var selectedSpec by remember(recommendedSpec) {
        mutableStateOf(
            recommendedSpec.takeIf { it.isDownloadable || !modelDownloadUrl.isNullOrBlank() }
                ?: LocalAiModelCatalog.ALL_TIERS.firstOrNull { it.isDownloadable }
                ?: recommendedSpec
        )
    }
    val oemGuidance = remember(context) {
        ResumableModelDownloader.checkBackgroundRestrictionGuidance(context)
    }
    val manager = remember(context, selectedSpec, oemGuidance) {
        SenseiModelManager(
            modelsDirectory = LocalAiModelStorage.modelsDir(context),
            spec = selectedSpec,
            oemGuidanceProvider = { oemGuidance }
        )
    }
    val status by manager.status.collectAsState()
    var testResult by remember(selectedSpec) { mutableStateOf<SenseiSelfTestResult?>(null) }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sensei Local AI Model", fontWeight = FontWeight.Bold) },
        text = {
            SenseiModelSettingsContent(
                status = status,
                palette = palette,
                onStartDownload = {
                    testResult = null
                    val job = scope.launch {
                        manager.downloadFromManifestOrUrl(explicitUrl = modelDownloadUrl)
                    }
                    manager.attachDownloadJob(job)
                },
                onCancelDownload = { manager.cancelDownload() },
                onRetryDownload = {
                    testResult = null
                    val job = scope.launch {
                        manager.downloadFromManifestOrUrl(explicitUrl = modelDownloadUrl)
                    }
                    manager.attachDownloadJob(job)
                },
                onDeleteModel = {
                    testResult = null
                    manager.deleteModel()
                },
                onRefresh = { manager.refresh() },
                availableSpecs = LocalAiModelCatalog.ALL_TIERS,
                recommendedSpecId = recommendedSpec.id,
                onSelectSpec = { spec ->
                    if (spec.id != selectedSpec.id) {
                        manager.cancelDownload()
                        testResult = null
                        selectedSpec = spec
                    }
                },
                selfTestResult = testResult,
                hasExplicitUrlOverride = !modelDownloadUrl.isNullOrBlank(),
                onTestModel = {
                    scope.launch {
                        testResult = manager.testModel()
                    }
                },
                oemBackgroundGuidance = oemGuidance,
                onOpenBatterySettings = { ResumableModelDownloader.openBatterySettings(context) }
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
    if (showDiscoverySpotlight) {
        ThemeAwareSpotlightOverlay(
            title = "Offline AI Studio",
            body = "Choose a model tier sized for your device. Downloads resume seamlessly and verify SHA-256 before unlocking local hints.",
            onDismiss = onDismissSpotlight
        )
    }
}

/**
 * Pure stateless Compose UI for Sensei AI transparency & management.
 * Supports direct ComposeTestRule testing across all transactional download states:
 * [SenseiModelStatus.ModelMissing], [SenseiModelStatus.Queued], [SenseiModelStatus.Downloading],
 * [SenseiModelStatus.Verifying], [SenseiModelStatus.Paused], [SenseiModelStatus.DownloadFailed],
 * and [SenseiModelStatus.Ready].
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
    modifier: Modifier = Modifier,
    availableSpecs: List<LocalModelSpec> = emptyList(),
    recommendedSpecId: String? = null,
    onSelectSpec: (LocalModelSpec) -> Unit = {},
    selfTestResult: SenseiSelfTestResult? = null,
    hasExplicitUrlOverride: Boolean = false,
    onTestModel: () -> Unit = {},
    oemBackgroundGuidance: String? = null,
    onOpenBatterySettings: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val inferenceAllowed = LocalAiModelStorage.canStartInference(status)
    val badgeLabel = when (status) {
        is SenseiModelStatus.ModelMissing -> "Model Missing"
        is SenseiModelStatus.Queued -> "Queued"
        is SenseiModelStatus.Downloading -> "Downloading"
        is SenseiModelStatus.Verifying -> "Verifying"
        is SenseiModelStatus.Paused -> "Paused"
        is SenseiModelStatus.DownloadFailed -> "Download Failed"
        is SenseiModelStatus.Ready -> if (status.verifiedSha256) "Verified & Ready" else "Unverified File"
    }
    val badgeColor = when (status) {
        is SenseiModelStatus.ModelMissing -> cs.tertiary
        is SenseiModelStatus.Queued -> cs.tertiary
        is SenseiModelStatus.Downloading -> cs.tertiary
        is SenseiModelStatus.Verifying -> cs.tertiary
        is SenseiModelStatus.Paused -> cs.tertiary
        is SenseiModelStatus.DownloadFailed -> cs.error
        is SenseiModelStatus.Ready -> if (status.verifiedSha256) cs.primary else cs.tertiary
    }
    val activeGuidance = when (status) {
        is SenseiModelStatus.DownloadFailed -> status.oemRestrictedGuidance ?: oemBackgroundGuidance
        else -> oemBackgroundGuidance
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
                color = cs.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset.Zero }
                    .graphicsLayer { alpha = 1f }
                    .semantics {
                        stateDescription = badgeLabel
                        liveRegion = LiveRegionMode.Polite
                    }
                    .drawWithCache {
                        val corner = CornerRadius(999f, 999f)
                        val fill = badgeColor.copy(alpha = 0.16f)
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

        // v3.6.6 G4: 3-tier selector (Small / Medium / Large) with size, language & recommendation badge.
        if (availableSpecs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Select Model Tier",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant
                )
                availableSpecs.forEach { spec ->
                    val isSelected = spec.id == status.spec.id
                    val isRecommended = spec.id == recommendedSpecId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(
                                if (isSelected) cs.tertiary.copy(alpha = 0.12f)
                                else cs.surfaceContainerHigh
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) cs.tertiary else cs.outlineVariant,
                                shape = RoundedCornerShape(Dimens.radiusSm)
                            )
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                onClick = { onSelectSpec(spec) }
                            )
                            .semantics {
                                stateDescription = if (isSelected) "Selected" else "Not selected"
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${spec.tierLabel} · ${spec.displayName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                                if (isRecommended) {
                                    Text(
                                        text = "Recommended for your device",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (!spec.isDownloadable && !hasExplicitUrlOverride) {
                                    Text(
                                        text = "Coming soon",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Text(
                                text = "${LocalAiModelStorage.formatBytes(spec.diskSizeBytes)} · ${spec.languages}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Exact Storage & Size Details Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(cs.surfaceContainerHigh)
                .border(1.dp, cs.outlineVariant, RoundedCornerShape(Dimens.radiusSm))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${status.spec.displayName} (${status.spec.quantization} · CPU XNNPACK default)",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
            Text(
                text = "Storage path:",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
            Text(
                text = status.targetPath,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = cs.onSurface
            )
            val diskLine = when (status) {
                is SenseiModelStatus.Ready ->
                    "On disk: ${LocalAiModelStorage.formatBytes(status.fileSizeBytes)} (expected ~${LocalAiModelStorage.formatBytes(status.spec.diskSizeBytes)})"
                is SenseiModelStatus.Downloading ->
                    "Downloaded: ${LocalAiModelStorage.formatBytes(status.bytesDownloaded)} / ${LocalAiModelStorage.formatBytes(status.totalBytes)}"
                is SenseiModelStatus.Verifying ->
                    "Downloaded: ${LocalAiModelStorage.formatBytes(status.bytesDownloaded)} — checking SHA-256"
                is SenseiModelStatus.Paused ->
                    "Saved partial: ${LocalAiModelStorage.formatBytes(status.bytesDownloaded)} / ${LocalAiModelStorage.formatBytes(status.totalBytes)}"
                is SenseiModelStatus.Queued ->
                    if (status.bytesDownloaded > 0L) {
                        "Resuming from ${LocalAiModelStorage.formatBytes(status.bytesDownloaded)} / ${LocalAiModelStorage.formatBytes(status.totalBytes)}"
                    } else {
                        "Required space: ${LocalAiModelStorage.formatBytes(status.spec.diskSizeBytes)}"
                    }
                else ->
                    "Required space: ${LocalAiModelStorage.formatBytes(status.spec.diskSizeBytes)}"
            }
            Text(
                text = diskLine,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }

        // State-specific UI & Expressive Lambda-Deferred Progress
        when (status) {
            is SenseiModelStatus.ModelMissing -> {
                if (!status.spec.isDownloadable && !hasExplicitUrlOverride) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(cs.surfaceContainerHigh)
                            .border(1.dp, cs.outlineVariant, RoundedCornerShape(Dimens.radiusSm))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Coming soon",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(
                            text = "${status.spec.displayName} direct public weights are not yet available without a Hugging Face token. Select Gemma 4 E2B to download immediately, or use Cloud BYOK.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                } else {
                    ActionableEmptyState(
                        title = "Local model not installed",
                        body = "Sensei local weights are not installed yet. Cloud BYOK still works, and on-device inference stays locked until the model finishes downloading and passes SHA-256 verification.",
                        actionLabel = "Download ${status.spec.displayName}",
                        onAction = onStartDownload
                    )
                }
            }

            is SenseiModelStatus.Queued -> {
                Text(
                    text = if (status.transportLabel.isNotBlank()) {
                        "Queued via ${status.transportLabel}…"
                    } else {
                        "Checking storage and preparing resumable download…"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                LinearWavyProgressIndicator(
                    progress = {
                        if (status.totalBytes > 0L) {
                            (status.bytesDownloaded.toFloat() / status.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                    },
                    color = cs.tertiary,
                    trackColor = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCancelDownload
                ) {
                    Text("Cancel Download")
                }
            }

            is SenseiModelStatus.Downloading -> {
                val pct = (status.progressFraction * 100f).toInt()
                // Keep State<Float> boxed so spring animation frames skip Composition entirely.
                val animatedProgressState = animateFloatAsState(
                    targetValue = status.progressFraction.coerceIn(0f, 1f),
                    animationSpec = if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessLow),
                    label = "sensei_download_progress"
                )
                Text(
                    text = "Downloading ${status.spec.displayName}… $pct%",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.semantics {
                        stateDescription = "Downloading $pct percent"
                        liveRegion = LiveRegionMode.Polite
                    }
                )
                LinearWavyProgressIndicator(
                    progress = { animatedProgressState.value },
                    color = cs.tertiary,
                    trackColor = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                )
                if (DownloadTipCatalog.shouldShowTipCard(status.totalBytes)) {
                    DownloadDidYouKnowTipCard()
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCancelDownload
                ) {
                    Text("Cancel Download")
                }
            }

            is SenseiModelStatus.Verifying -> {
                Text(
                    text = "Verifying SHA-256 checksum before unlocking local inference…",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
                LinearWavyProgressIndicator(
                    progress = { 1f },
                    color = cs.tertiary,
                    trackColor = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                )
                if (DownloadTipCatalog.shouldShowTipCard(status.totalBytes)) {
                    DownloadDidYouKnowTipCard()
                }
            }

            is SenseiModelStatus.Paused -> {
                val pausedBody = status.reason?.takeIf { it.isNotBlank() }
                    ?: DownloadRoutingPolicy.formatPartialProgressMessage(status.bytesDownloaded)
                ActionableEmptyState(
                    title = "Download paused — partial progress saved",
                    body = pausedBody,
                    actionLabel = "Resume",
                    onAction = onRetryDownload,
                    secondaryActionLabel = "Discard",
                    onSecondaryAction = onDeleteModel
                )
            }

            is SenseiModelStatus.DownloadFailed -> {
                val hasPartial = status.bytesDownloaded > 0L
                val body = if (hasPartial) {
                    val savedLine = DownloadRoutingPolicy.formatPartialProgressMessage(status.bytesDownloaded)
                    if (status.reason.isNotBlank()) "$savedLine ${status.reason}" else savedLine
                } else {
                    status.reason.ifBlank {
                        "The model file is incomplete. Resume the download to continue from where it stopped."
                    }
                }
                ActionableEmptyState(
                    title = "Download paused — local inference disabled",
                    body = body,
                    actionLabel = if (hasPartial) "Resume" else "Retry Download",
                    onAction = onRetryDownload,
                    isError = true,
                    secondaryActionLabel = if (hasPartial) "Discard" else null,
                    onSecondaryAction = if (hasPartial) onDeleteModel else null
                )
            }

            is SenseiModelStatus.Ready -> {
                Text(
                    text = if (status.verifiedSha256) {
                        "Checksum verified on disk. Local Sensei Socratic hints are ready (thermal-gated)."
                    } else {
                        "A file exists at the storage path, but SHA-256 verification has not passed. Inference remains locked until verified or re-downloaded."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.verifiedSha256) cs.primary else cs.tertiary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onTestModel
                    ) {
                        Text("Test model")
                    }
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
                        Text("Delete Model", color = cs.error)
                    }
                }
                selfTestResult?.let { result ->
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (result.passed) cs.primary else cs.error
                    )
                }
            }
        }

        if (!activeGuidance.isNullOrBlank() && status !is SenseiModelStatus.Ready) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(cs.surfaceContainerHigh)
                    .border(1.dp, cs.tertiary.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusSm))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Background download tip",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.tertiary
                )
                Text(
                    text = activeGuidance,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurface
                )
                if (onOpenBatterySettings != null) {
                    TextButton(onClick = onOpenBatterySettings) {
                        Text("Open battery settings", color = cs.tertiary)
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
            color = if (inferenceAllowed) cs.primary else cs.onSurfaceVariant
        )
    }
}
