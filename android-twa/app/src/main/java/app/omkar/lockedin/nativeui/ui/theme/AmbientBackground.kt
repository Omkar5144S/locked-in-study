package app.omkar.lockedin.nativeui.ui.theme

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.omkar.lockedin.core.model.SubjectAmbientTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import androidx.core.content.edit

enum class AmbientFocusState {
    IDLE,
    FOCUSING,
    BREAK,
    STREAK_MILESTONE
}

enum class TimeOfDayTone {
    WARM_AMBER,
    NEUTRAL_COOL,
    VIOLET,
    DEEP_BLUE
}

object AdaptiveThemePrefs {
    private const val PREFS_NAME = "lockedin_native_prefs"
    private const val KEY_ADAPTIVE_AMBIENT = "adaptive_ambient_enabled"
    private val _enabledFlow = MutableStateFlow<Boolean?>(null)
    val enabledFlow: StateFlow<Boolean?> = _enabledFlow.asStateFlow()

    fun isEnabled(context: Context): Boolean {
        val cached = _enabledFlow.value
        if (cached != null) return cached
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getBoolean(KEY_ADAPTIVE_AMBIENT, true)
        _enabledFlow.value = value
        return value
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_ADAPTIVE_AMBIENT, enabled) }
        _enabledFlow.value = enabled
    }
}

internal const val AMBIENT_TRANSITION_MS = 2500

private val AmbientNeutralPrimary = LockedInColors.TextSecondary2
private val AmbientNeutralSecondary = LockedInColors.TextMuted
private val AmbientBluePrimary = LockedInColors.Sky400
private val AmbientBlueSecondary = LockedInColors.Indigo500
private val AmbientAmberPrimary = LockedInColors.AmberStreak
private val AmbientAmberSecondary = LockedInColors.Orange400
private val AmbientVioletPrimary = LockedInColors.Purple500
private val AmbientVioletSecondary = LockedInColors.IndigoBright

private val AmbientDeepBluePrimary = LockedInColors.Blue700
private val AmbientDeepBlueSecondary = LockedInColors.Indigo900

/**
 * Maps local hour (0..23) to subtle time-of-day ambient tone:
 * - 05:00–09:00: warm amber
 * - 09:00–17:00: neutral cool
 * - 17:00–21:00: violet
 * - 21:00–05:00: deep blue
 */
internal fun resolveTimeOfDayTone(hourOfDay: Int): TimeOfDayTone {
    val h = ((hourOfDay % 24) + 24) % 24
    return when (h) {
        in 5..8 -> TimeOfDayTone.WARM_AMBER
        in 9..16 -> TimeOfDayTone.NEUTRAL_COOL
        in 17..20 -> TimeOfDayTone.VIOLET
        else -> TimeOfDayTone.DEEP_BLUE
    }
}

internal fun resolveAmbientFocusState(
    isRunning: Boolean,
    isPowerBreak: Boolean,
    streakDays: Int,
    sessionJustCompleted: Boolean
): AmbientFocusState = when {
    isPowerBreak -> AmbientFocusState.BREAK
    isRunning -> AmbientFocusState.FOCUSING
    sessionJustCompleted && streakDays >= 3 -> AmbientFocusState.STREAK_MILESTONE
    streakDays >= 7 && streakDays % 7 == 0 -> AmbientFocusState.STREAK_MILESTONE
    else -> AmbientFocusState.IDLE
}

internal fun ambientGradientColors(
    state: AmbientFocusState,
    isLight: Boolean,
    timeOfDayTone: TimeOfDayTone? = null,
    subject: SubjectAmbientTheme = SubjectAmbientTheme.GENERAL
): Pair<Color, Color> {
    val alphaPrimary = if (isLight) 0.065f else 0.08f
    val alphaSecondary = if (isLight) 0.065f else 0.065f
    return when (state) {
        AmbientFocusState.IDLE -> when (timeOfDayTone) {
            TimeOfDayTone.WARM_AMBER ->
                AmbientAmberPrimary.copy(alpha = alphaPrimary) to
                    AmbientAmberSecondary.copy(alpha = alphaSecondary)
            TimeOfDayTone.NEUTRAL_COOL ->
                AmbientNeutralPrimary.copy(alpha = alphaPrimary) to
                    AmbientNeutralSecondary.copy(alpha = alphaSecondary)
            TimeOfDayTone.VIOLET ->
                AmbientVioletPrimary.copy(alpha = alphaPrimary) to
                    AmbientVioletSecondary.copy(alpha = alphaSecondary)
            TimeOfDayTone.DEEP_BLUE ->
                AmbientDeepBluePrimary.copy(alpha = 0.09f) to
                    AmbientDeepBlueSecondary.copy(alpha = 0.07f)
            null ->
                AmbientNeutralPrimary.copy(alpha = alphaPrimary * 0.75f) to
                    AmbientNeutralSecondary.copy(alpha = alphaSecondary * 0.75f)
        }
        AmbientFocusState.FOCUSING ->
            if (subject == SubjectAmbientTheme.GENERAL) {
                AmbientBluePrimary.copy(alpha = alphaPrimary) to
                    AmbientBlueSecondary.copy(alpha = alphaSecondary)
            } else {
                Color(subject.primaryHex).copy(alpha = alphaPrimary) to
                    Color(subject.secondaryHex).copy(alpha = alphaSecondary)
            }
        AmbientFocusState.BREAK ->
            AmbientAmberPrimary.copy(alpha = alphaPrimary) to
                AmbientAmberSecondary.copy(alpha = alphaSecondary)
        AmbientFocusState.STREAK_MILESTONE ->
            AmbientVioletPrimary.copy(alpha = 0.09f) to
                AmbientVioletSecondary.copy(alpha = 0.07f)
    }
}

/**
 * Subtle two-orb radial background behind app content.
 * Shifts colour over 2.5 s when [focusState] changes, costs zero frames when
 * static, and snaps immediately when reduce-motion is enabled.
 */
@Composable
fun AmbientBackground(
    focusState: AmbientFocusState,
    modifier: Modifier = Modifier,
    subject: SubjectAmbientTheme = SubjectAmbientTheme.GENERAL,
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    val adaptiveFlowValue by AdaptiveThemePrefs.enabledFlow.collectAsState()
    val adaptiveEnabled = adaptiveFlowValue ?: remember(context) { AdaptiveThemePrefs.isEnabled(context) }
    var currentHour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }

    LaunchedEffect(adaptiveEnabled) {
        if (!adaptiveEnabled) return@LaunchedEffect
        while (true) {
            currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            delay(5 * 60_000L)
        }
    }

    val palette = LocalLockedInPalette.current
    val motionScale = rememberMotionDurationScale()
    val durationMs = if (motionScale <= 0f) 0 else AMBIENT_TRANSITION_MS
    val tone = if (adaptiveEnabled) resolveTimeOfDayTone(currentHour) else null
    val (targetTop, targetBottom) = ambientGradientColors(focusState, palette.isLight, tone, subject)

    val topOrbColor by animateColorAsState(
        targetValue = targetTop,
        animationSpec = tween(durationMillis = durationMs),
        label = "ambient_top_orb"
    )
    val bottomOrbColor by animateColorAsState(
        targetValue = targetBottom,
        animationSpec = tween(durationMillis = durationMs),
        label = "ambient_bottom_orb"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.surface0)
            .drawBehind {
                val radiusPrimary = size.maxDimension * 0.65f
                val radiusSecondary = size.maxDimension * 0.55f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(topOrbColor, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.14f),
                        radius = radiusPrimary
                    ),
                    radius = radiusPrimary,
                    center = Offset(size.width * 0.18f, size.height * 0.14f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(bottomOrbColor, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.86f),
                        radius = radiusSecondary
                    ),
                    radius = radiusSecondary,
                    center = Offset(size.width * 0.85f, size.height * 0.86f)
                )
            },
        content = content
    )
}
