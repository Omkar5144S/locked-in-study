package app.omkar.lockedin.feature.copilot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.core.design.CopilotSparkBadge
import app.omkar.lockedin.core.design.V3MotionTokens
import app.omkar.lockedin.core.design.V3TypographyTokens
import app.omkar.lockedin.core.model.CopilotArtifactSummary
import app.omkar.lockedin.core.model.CopilotAvailability
import app.omkar.lockedin.core.model.CopilotStateLogic
import app.omkar.lockedin.core.model.CopilotUiState

@Composable
fun CopilotTriggerChip(
    availability: CopilotAvailability,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = when (availability) {
        CopilotAvailability.ONLINE_BYOK -> "Copilot"
        CopilotAvailability.OFFLINE_CACHED_ONLY -> "Cached AI"
        CopilotAvailability.NO_KEY_CACHED_ONLY -> "Copilot"
    }
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = "Open AI Copilot overlay" },
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CopilotSparkBadge(
                primary = MaterialTheme.colorScheme.primary,
                secondary = MaterialTheme.colorScheme.tertiary,
                size = 16.dp
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun CopilotOverlayHost(
    state: CopilotUiState,
    asSidePanel: Boolean,
    motionScale: Float,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onSelectArtifact: (CopilotArtifactSummary?) -> Unit,
    onOpenByokSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.isOpen,
        enter = if (asSidePanel) {
            slideInHorizontally(animationSpec = V3MotionTokens.auroraSpring(motionScale)) { it } + fadeIn()
        } else {
            slideInVertically(animationSpec = V3MotionTokens.auroraSpring(motionScale)) { it / 2 } + fadeIn()
        },
        exit = if (asSidePanel) {
            slideOutHorizontally { it } + fadeOut()
        } else {
            slideOutVertically { it / 2 } + fadeOut()
        },
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(onClick = onDismiss)
        ) {
            val panelModifier = if (asSidePanel) {
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(min = 340.dp, max = 420.dp)
                    .padding(12.dp)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 580.dp)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            }

            Surface(
                modifier = panelModifier.clickable(enabled = false) {},
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                CopilotPanelBody(
                    state = state,
                    onDismiss = onDismiss,
                    onQueryChange = onQueryChange,
                    onSendPrompt = onSendPrompt,
                    onSelectArtifact = onSelectArtifact,
                    onOpenByokSettings = onOpenByokSettings
                )
            }
        }
    }
}

@Composable
private fun CopilotPanelBody(
    state: CopilotUiState,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onSelectArtifact: (CopilotArtifactSummary?) -> Unit,
    onOpenByokSettings: () -> Unit
) {
    val quickActions = CopilotStateLogic.quickActionsFor(state.context)
    val canSend = CopilotStateLogic.canSendLivePrompt(state.availability, state.query)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                CopilotSparkBadge(
                    primary = MaterialTheme.colorScheme.primary,
                    secondary = MaterialTheme.colorScheme.tertiary,
                    size = 24.dp
                )
                Column {
                    Text(
                        text = "ASCENDANT COPILOT",
                        style = V3TypographyTokens.SectionEyebrow,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = state.context.contextBadge(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Copilot",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Honesty banner: always truthful about BYOK + offline state
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (state.availability == CopilotAvailability.NO_KEY_CACHED_ONLY) {
                        Icons.Rounded.Lock
                    } else {
                        Icons.Rounded.Info
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = CopilotStateLogic.honestyBanner(state.availability),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (state.availability == CopilotAvailability.NO_KEY_CACHED_ONLY) {
                    OutlinedButton(onClick = onOpenByokSettings) {
                        Text("BYOK Key", maxLines = 1)
                    }
                }
            }
        }

        if (state.isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Context-aware quick actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickActions.forEach { action ->
                Surface(
                    onClick = {
                        onQueryChange(action.promptTemplate)
                        if (state.availability == CopilotAvailability.ONLINE_BYOK) {
                            onSendPrompt(action.promptTemplate)
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        maxLines = 1
                    )
                }
            }
        }

        // Prompt input (live send only when ONLINE_BYOK)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = {
                    Text(
                        text = if (state.availability == CopilotAvailability.ONLINE_BYOK) {
                            "Ask Copilot about ${state.context.destinationLabel}..."
                        } else {
                            "Live AI requires online + BYOK key"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
            Button(
                onClick = { onSendPrompt(state.query) },
                enabled = canSend && !state.isLoading
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send prompt"
                )
            }
        }

        state.errorText?.takeIf { it.isNotBlank() }?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.responseText?.takeIf { it.isNotBlank() }?.let { answer ->
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "COPILOT RESPONSE (CACHED)",
                                style = V3TypographyTokens.SectionEyebrow,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = answer,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            state.selectedArtifact?.let { artifact ->
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${artifact.featureLabel} • ${artifact.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Close",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSelectArtifact(null) }
                                        .padding(4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = artifact.preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "CACHED STUDY ARTIFACTS (${state.cachedArtifacts.size})",
                    style = V3TypographyTokens.SectionEyebrow,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.cachedArtifacts.isEmpty()) {
                item {
                    Text(
                        text = "No cached AI artifacts yet. Generate a doubt, roadmap, or study lens summary online to access it offline here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.cachedArtifacts, key = { it.key }) { item ->
                    Surface(
                        onClick = { onSelectArtifact(item) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${item.featureLabel} • ${item.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
