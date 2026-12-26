package app.omkar.lockedin.nativeui.ui.habits

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.habits.AchievementEngine
import app.omkar.lockedin.nativeui.habits.AchievementEvent
import app.omkar.lockedin.nativeui.habits.AchievementTrigger
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.ElevationLevel
import app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles
import app.omkar.lockedin.nativeui.ui.theme.LocalElevation
import app.omkar.lockedin.nativeui.ui.theme.LocalRadius
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import app.omkar.lockedin.nativeui.ui.theme.NoiseOverlay
import app.omkar.lockedin.nativeui.ui.theme.elevationSurface
import app.omkar.lockedin.nativeui.ui.theme.tintedSurfaceColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AchievementSpec(
    val id: String,
    val title: String,
    val description: String,
    val triggerType: String,
    val messageHint: String? = null
)

data class AchievementEntry(
    val spec: AchievementSpec,
    val unlockedAtMs: Long?,
    val isMostRecent: Boolean
) {
    val isUnlocked: Boolean get() = unlockedAtMs != null && unlockedAtMs > 0L
}

object AchievementCatalog {
    val ALL: List<AchievementSpec> = listOf(
        AchievementSpec(
            id = "first_card_today",
            title = "First Spark",
            description = "Review your first flashcard of the day.",
            triggerType = AchievementTrigger.FIRST_CARD_TODAY.type
        ),
        AchievementSpec(
            id = "chapter_completed",
            title = "Chapter Conquered",
            description = "Complete revision on any syllabus chapter.",
            triggerType = AchievementTrigger.CHAPTER_COMPLETED.type
        ),
        AchievementSpec(
            id = "card_mastered",
            title = "Memory Lock",
            description = "Master a flashcard with 3+ successful reviews.",
            triggerType = AchievementTrigger.CARD_MASTERED.type
        ),
        AchievementSpec(
            id = "mock_aced",
            title = "Exam Ready",
            description = "Score 80% or higher on a timed mock test.",
            triggerType = AchievementTrigger.MOCK_ACED.type
        ),
        AchievementSpec(
            id = "streak_7",
            title = "Week Warrior",
            description = "Maintain a 7-day study streak.",
            triggerType = AchievementTrigger.STREAK_HIT.type,
            messageHint = "7-day"
        ),
        AchievementSpec(
            id = "streak_30",
            title = "Month Master",
            description = "Maintain a 30-day study streak.",
            triggerType = AchievementTrigger.STREAK_HIT.type,
            messageHint = "30-day"
        ),
        AchievementSpec(
            id = "streak_100",
            title = "Centurion",
            description = "Maintain a 100-day study streak.",
            triggerType = AchievementTrigger.STREAK_HIT.type,
            messageHint = "100-day"
        )
    )

    /** Pure JVM-testable mapper from AchievementEngine history to unlocked + locked entries. */
    fun buildEntries(history: List<AchievementEvent>): List<AchievementEntry> {
        val unlockedTimestamps = mutableMapOf<String, Long>()
        for (ev in history) {
            for (spec in ALL) {
                if (spec.triggerType != ev.type) continue
                val hintOk = spec.messageHint == null || ev.message.contains(spec.messageHint, ignoreCase = true)
                if (!hintOk) continue
                val prev = unlockedTimestamps[spec.id]
                if (prev == null || ev.timestampMs > prev) {
                    unlockedTimestamps[spec.id] = ev.timestampMs
                }
            }
        }
        val mostRecentId = unlockedTimestamps.maxByOrNull { it.value }?.key
        return ALL
            .map { spec ->
                AchievementEntry(
                    spec = spec,
                    unlockedAtMs = unlockedTimestamps[spec.id],
                    isMostRecent = spec.id == mostRecentId
                )
            }
            .sortedWith(compareByDescending<AchievementEntry> { it.isUnlocked }.thenByDescending { it.unlockedAtMs ?: 0L })
    }

    fun formatTimestamp(tsMs: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US)
        return fmt.format(Date(tsMs))
    }
}

/**
 * G7 (v3.4.1.8): Achievements detail modal sheet (unlocked + locked list with timestamps
 * and reduced-motion-safe celebration pulse for the most recent unlock).
 * Consumes G1 tokens + G2 elevation + G3 hero NoiseOverlay.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsDetailSheet(
    onDismiss: () -> Unit,
    historyOverride: List<AchievementEvent>? = null
) {
    val context = LocalContext.current
    val history = remember(context, historyOverride) {
        historyOverride ?: AchievementEngine.loadHistory(context)
    }
    val entries = remember(history) { AchievementCatalog.buildEntries(history) }
    val unlockedCount = remember(entries) { entries.count { it.isUnlocked } }

    val roles = LocalColorRoles.current
    val spacing = LocalSpacing.current
    val radius = LocalRadius.current
    val l3Spec = LocalElevation.current.specFor(ElevationLevel.L3)
    val sheetBg = tintedSurfaceColor(roles.surface, roles.surfaceTint, l3Spec.tintAlpha)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        tonalElevation = l3Spec.shadowDp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.l, vertical = spacing.s),
            verticalArrangement = Arrangement.spacedBy(spacing.m)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = roles.accent,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Achievements",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = roles.onSurface
                    )
                }
                Text(
                    text = "$unlockedCount / ${entries.size} unlocked",
                    style = MaterialTheme.typography.labelLarge,
                    color = roles.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.s)
            ) {
                items(entries, key = { it.spec.id }) { entry ->
                    AchievementRowCard(entry = entry)
                }
            }
            Spacer(Modifier.height(spacing.s))
        }
    }
}

@Composable
private fun AchievementRowCard(entry: AchievementEntry) {
    val roles = LocalColorRoles.current
    val spacing = LocalSpacing.current
    val radius = LocalRadius.current
    val reducedMotion = LocalReducedMotion.current
    val pulseScale = remember { Animatable(1f) }

    LaunchedEffect(entry.isMostRecent, reducedMotion) {
        if (entry.isMostRecent && !reducedMotion) {
            pulseScale.animateTo(
                targetValue = 1.03f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            pulseScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            )
        }
    }

    val shape = RoundedCornerShape(radius.l)
    val level = if (entry.isMostRecent) ElevationLevel.L2 else ElevationLevel.L1
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pulseScale.value
                scaleY = pulseScale.value
            }
            .elevationSurface(
                level = level,
                shape = shape,
                surfaceColor = if (entry.isUnlocked) roles.surface else roles.background,
                borderColor = when {
                    entry.isMostRecent -> roles.accent.copy(alpha = 0.65f)
                    entry.isUnlocked -> roles.primary.copy(alpha = 0.35f)
                    else -> roles.outlineVariant
                }
            )
    ) {
        if (entry.isMostRecent) {
            NoiseOverlay(modifier = Modifier.matchParentSize(), alpha = 0.04f)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.m)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            entry.isMostRecent -> roles.accentDim
                            entry.isUnlocked -> roles.primaryDim
                            else -> roles.surfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        entry.isMostRecent -> Icons.Rounded.AutoAwesome
                        entry.isUnlocked -> Icons.Rounded.EmojiEvents
                        else -> Icons.Rounded.Lock
                    },
                    contentDescription = null,
                    tint = when {
                        entry.isMostRecent -> roles.accent
                        entry.isUnlocked -> roles.primary
                        else -> roles.onSurfaceMuted
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.spec.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (entry.isUnlocked) roles.onSurface else roles.onSurfaceVariant
                    )
                    if (entry.isMostRecent) {
                        Text(
                            text = "Latest",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = roles.accent
                        )
                    }
                }
                Text(
                    text = entry.spec.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = roles.onSurfaceVariant
                )
                entry.unlockedAtMs?.let { ts ->
                    Text(
                        text = "Unlocked ${AchievementCatalog.formatTimestamp(ts)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = roles.onSurfaceMuted
                    )
                }
            }
        }
    }
}
