package app.omkar.lockedin.nativeui.ui.revision

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.ReviewGrade
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun RevisionScreen(
    initialDeck: RevisionDeck,
    onDismiss: () -> Unit,
    @VisibleForTesting initialIsFlipped: Boolean = false
) {
    val context = LocalContext.current
    val haptics = rememberLockedInHaptics()
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    var deck by remember(initialDeck.deckId) { mutableStateOf(initialDeck) }
    var includeAllCards by remember(initialDeck.deckId) { mutableStateOf(false) }
    var currentIndex by remember(initialDeck.deckId) { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(initialIsFlipped) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var reviewedCount by remember { mutableIntStateOf(0) }
    var isMastering by remember { mutableStateOf(false) }
    val masterRotationY = remember { Animatable(0f) }
    val masterAlpha = remember { Animatable(1f) }
    val masterScale = remember { Animatable(1f) }

    val queue: List<FlashcardItem> = remember(deck, includeAllCards) {
        if (includeAllCards) deck.cards else ReviewScheduler.dueCards(deck.cards)
    }
    val activeCard = queue.getOrNull(currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)))
    var selectedErrorTag by remember(activeCard?.id) {
        mutableStateOf<app.omkar.lockedin.nativeui.data.ErrorReasonTag?>(null)
    }

    val advanceAfterGrade: (RevisionDeck?) -> Unit = { updated ->
        if (updated != null) {
            deck = updated
        }
        selectedErrorTag = null
        reviewedCount++
        isFlipped = false
        dragOffsetX = 0f
        if (includeAllCards) {
            currentIndex = if (queue.isEmpty()) 0 else (currentIndex + 1) % queue.size
        } else {
            currentIndex = 0
        }
    }

    val onGrade: (ReviewGrade) -> Unit = { grade ->
        val card = activeCard
        if (card != null && !isMastering) {
            val updated = RevisionDeckStore.gradeCard(
                context = context,
                deckId = deck.deckId,
                cardId = card.id,
                grade = grade,
                errorTag = selectedErrorTag
            )
            val gradedCard = updated?.cards?.firstOrNull { it.id == card.id }
            val isGoodOrEasy = grade == ReviewGrade.GOOD || grade == ReviewGrade.EASY
            if (updated != null) {
                app.omkar.lockedin.nativeui.habits.AchievementEngine.onCardReviewed(
                    context = context,
                    todayKey = app.omkar.lockedin.nativeui.data.StudyHistoryStore.todayKey(),
                    repetitions = gradedCard?.reps ?: 0,
                    isGoodOrEasy = isGoodOrEasy
                )
            }
            app.omkar.lockedin.nativeui.data.ProductMetricsStore.record(
                context,
                app.omkar.lockedin.nativeui.data.ProductMetricsStore.Event.REVIEW_COMPLETE
            )
            val isMastered = updated != null &&
                isGoodOrEasy &&
                (gradedCard?.reps ?: 0) >= app.omkar.lockedin.nativeui.habits.AchievementEngine.MASTERY_REPS_THRESHOLD
            if (isMastered) {
                haptics.master()
                if (!reducedMotion) {
                    isMastering = true
                    scope.launch {
                        // Two-phase mastery exit: Phase 1 flip to 90deg (~150ms), Phase 2 fade + scale (~150ms).
                        masterRotationY.snapTo(0f)
                        masterAlpha.snapTo(1f)
                        masterScale.snapTo(1f)
                        masterRotationY.animateTo(90f, tween(durationMillis = 150))
                        coroutineScope {
                            launch { masterAlpha.animateTo(0f, tween(durationMillis = 150)) }
                            launch { masterScale.animateTo(1.1f, tween(durationMillis = 150)) }
                        }
                        advanceAfterGrade(updated)
                        masterRotationY.snapTo(0f)
                        masterAlpha.snapTo(1f)
                        masterScale.snapTo(1f)
                        isMastering = false
                    }
                } else {
                    advanceAfterGrade(updated)
                }
            } else {
                advanceAfterGrade(updated)
            }
        }
    }

    val flipAngleState = animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "flashcard_flip_y"
    )
    // Recompose card face swap only once at the 90-degree midpoint, not every animation frame.
    val showBackFace by remember {
        derivedStateOf { flipAngleState.value > 90f }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianBg
    ) {
        val spacing = LocalSpacing.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = spacing.l, vertical = spacing.m)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryDim.copy(alpha = 0.4f))
                            .border(1.dp, LocalLockedInPalette.current.primary.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusSm)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Style, contentDescription = null, tint = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright) // decorative
                    }
                    Column {
                        Text(
                            text = deck.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "${queue.size} card${if (queue.size == 1) "" else "s"} due · $reviewedCount reviewed",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    RevisionCountdownPill(resetKey = initialDeck.deckId)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close revision", tint = TextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.l))

            if (activeCard == null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.space3),
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusLg))
                            .background(LocalLockedInPalette.current.surface)
                            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                            .padding(Dimens.space6)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null, // decorative
                            tint = EmeraldFocus,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (deck.cards.isEmpty()) {
                                "No cards in this deck yet"
                            } else {
                                "All due cards reviewed!"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (deck.cards.isEmpty()) {
                                "Flag mistakes during focus sessions or select Notebook notes to build your deck."
                            } else {
                                "Great recall session. Your SM-2 intervals have been updated."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (deck.cards.isEmpty()) {
                                TextButton(onClick = onDismiss) {
                                    Text(stringResource(R.string.rev_back_to_library), color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright)
                                }
                            }
                            if (deck.cards.isNotEmpty()) {
                                Button(
                                    onClick = {
                                        includeAllCards = true
                                        currentIndex = 0
                                        isFlipped = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary)
                                ) {
                                    Text(stringResource(R.string.rev_practice_all, deck.cards.size))
                                }
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = SlateElevated)
                            ) {
                                Text(stringResource(R.string.nb_done), color = TextPrimary)
                            }
                        }
                    }
                }
            } else {
                // Swipe hint banner when flipped
                Text(
                    text = if (!isFlipped) {
                        "Tap card to reveal answer"
                    } else {
                        "← Swipe left: Again  •  Swipe right: Good →"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))

                // 3D Y-axis spring card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .offset { IntOffset(dragOffsetX.roundToInt(), 0) }
                        .graphicsLayer {
                            val totalRotY = flipAngleState.value + masterRotationY.value
                            val normRotY = ((totalRotY % 360f) + 360f) % 360f
                            val isFlatRestFace = normRotY < 0.01f || normRotY > 359.99f ||
                                abs(normRotY - 180f) < 0.01f
                            if (!isFlatRestFace) {
                                rotationY = totalRotY
                                cameraDistance = 12f * density
                            }
                            alpha = masterAlpha.value
                            scaleX = masterScale.value
                            scaleY = masterScale.value
                            rotationZ = (dragOffsetX / 36f).coerceIn(-10f, 10f)
                        }
                        .clip(RoundedCornerShape(Dimens.radiusLg))
                        .background(
                            Brush.linearGradient(
                                listOf(LockedInColors.TranslucentBlue90025, LockedInColors.TranslucentBlue90022)
                            )
                        )
                        .border(
                            width = 1.5.dp,
                            color = when {
                                dragOffsetX > 70f -> EmeraldFocus
                                dragOffsetX < -70f -> CrimsonAlert
                                isFlipped -> LocalLockedInPalette.current.primary
                                else -> SlateBorder
                            },
                            shape = RoundedCornerShape(Dimens.radiusLg)
                        )
                        .hapticClickable { isFlipped = !isFlipped }
                        .pointerInput(activeCard.id, isFlipped) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, dragAmount ->
                                    if (isFlipped) {
                                        dragOffsetX = (dragOffsetX + dragAmount).coerceIn(-260f, 260f)
                                    }
                                },
                                onDragEnd = {
                                    if (isFlipped && abs(dragOffsetX) > 130f) {
                                        if (dragOffsetX > 0f) onGrade(ReviewGrade.GOOD)
                                        else onGrade(ReviewGrade.AGAIN)
                                    } else {
                                        dragOffsetX = 0f
                                    }
                                },
                                onDragCancel = { dragOffsetX = 0f }
                            )
                        }
                        .padding(Dimens.space6),
                    contentAlignment = Alignment.Center
                ) {
                    if (!showBackFace) {
                        // Front face
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeCard.subject.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                                )
                                Text(
                                    text = "PROMPT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Text(
                                text = activeCard.front,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                lineHeight = 28.sp
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Flip,
                                    contentDescription = null, // decorative
                                    tint = TextMuted,
                                    modifier = Modifier.size(spacing.l)
                                )
                                Text(
                                    text = activeCard.sourceTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    } else {
                        // Back face (un-mirrored; identity when parent skipped 180deg rest transform)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val totalRotY = flipAngleState.value + masterRotationY.value
                                    val normRotY = ((totalRotY % 360f) + 360f) % 360f
                                    rotationY = if (abs(normRotY - 180f) < 0.01f) 0f else 180f
                                },
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeCard.subject.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldFocus
                                )
                                Text(
                                    text = "ANSWER · EASE ${"%.2f".format(activeCard.easeFactor)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Text(
                                text = activeCard.back,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                lineHeight = 26.sp
                            )
                            Text(
                                text = "Reps: ${activeCard.reps} · Interval: ${ReviewScheduler.formatMinutes(activeCard.intervalMinutes.coerceAtLeast(1L))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.l))

                if (!isFlipped) {
                    Button(
                        onClick = { isFlipped = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(Dimens.radiusMd),
                        colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary)
                    ) {
                        Text(stringResource(R.string.rev_reveal_answer), fontWeight = FontWeight.Bold)
                    }
                } else {
                    ErrorReasonTagChips(
                        selected = selectedErrorTag,
                        onSelect = { selectedErrorTag = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = spacing.s)
                    )
                    // Explicit 4-button grading bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        val gradeColors = mapOf(
                            ReviewGrade.AGAIN to CrimsonAlert,
                            ReviewGrade.HARD to AmberStreak,
                            ReviewGrade.GOOD to EmeraldFocus,
                            ReviewGrade.EASY to app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                        )
                        ReviewGrade.entries.forEach { grade ->
                            val accent = gradeColors[grade] ?: app.omkar.lockedin.nativeui.ui.theme.LocalColorRoles.current.primaryBright
                            val step = ReviewScheduler.previewIntervalLabel(activeCard, grade)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(Dimens.radiusSm))
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusSm))
                                    .hapticClickable { onGrade(grade) }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = grade.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Isolated 1 Hz countdown badge so timer ticks recompose only this pill instead of the card deck.
 */
@Composable
private fun RevisionCountdownPill(resetKey: String) {
    var remainingSeconds by remember(resetKey) { mutableIntStateOf(10 * 60) }
    LaunchedEffect(resetKey) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
    }
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(SlateElevated)
            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = "%02d:%02d".format(mins, secs),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = AmberStreak
        )
    }
}
