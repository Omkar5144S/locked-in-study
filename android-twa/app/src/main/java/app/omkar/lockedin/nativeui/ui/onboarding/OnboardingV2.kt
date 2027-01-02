package app.omkar.lockedin.nativeui.ui.onboarding

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.EntryGateActivity
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.PetMood
import app.omkar.lockedin.nativeui.data.StudyPetId
import app.omkar.lockedin.nativeui.haptics.Haptics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.theme.LocalRadius
import app.omkar.lockedin.nativeui.ui.theme.LocalSpacing
import app.omkar.lockedin.nativeui.ui.home.ArlunaCanvasPet
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import java.io.File

/**
 * Pure-JVM gate logic for the 3-slide v2 welcome onboarding (v3.3.0.8.1.4 G4).
 *
 * Uses a NEW SharedPreferences key (`onboarding_v2_completed`) and detects
 * upgrade vs fresh install via existing preferences file presence so upgrades
 * never see the fresh-install welcome again.
 */
object OnboardingV2Gate {
    const val PREFS_NAME = "lockedin_onboarding_v2_prefs"
    const val KEY_COMPLETED = "onboarding_v2_completed"

    // Legacy prefs files that exist on upgrades from earlier releases.
    private val LEGACY_PREFS_FILES = listOf(
        "lockedin_onboarding_prefs.xml",
        "lockedin_auth_onboarding_v1.xml",
        "lockedin_settings.xml"
    )

    fun shouldShow(
        completedV2: Boolean,
        hasExistingPrefsFile: Boolean
    ): Boolean = !completedV2 && !hasExistingPrefsFile

    fun isUpgradeInstall(sharedPrefsDir: File): Boolean =
        LEGACY_PREFS_FILES.any { File(sharedPrefsDir, it).exists() }

    fun shouldShow(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val completed = prefs.getBoolean(KEY_COMPLETED, false)
        if (completed) return false
        val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        return shouldShow(
            completedV2 = false,
            hasExistingPrefsFile = isUpgradeInstall(prefsDir)
        )
    }

    fun markCompleted(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_COMPLETED, true)
            .apply()
    }
}

data class OnboardingV2SlideData(
    val titleRes: Int,
    val bodyRes: Int,
    val ctaRes: Int,
    val illustrationKind: Int
)

private val ONBOARDING_V2_SLIDES = listOf(
    OnboardingV2SlideData(
        titleRes = R.string.onboarding_v2_s1_title,
        bodyRes = R.string.onboarding_v2_s1_body,
        ctaRes = R.string.onboarding_v2_continue,
        illustrationKind = 0
    ),
    OnboardingV2SlideData(
        titleRes = R.string.onboarding_v2_s2_title,
        bodyRes = R.string.onboarding_v2_s2_body,
        ctaRes = R.string.onboarding_v2_continue,
        illustrationKind = 1
    ),
    OnboardingV2SlideData(
        titleRes = R.string.onboarding_v2_s3_title,
        bodyRes = R.string.onboarding_v2_s3_body,
        ctaRes = R.string.onboarding_v2_start_studying,
        illustrationKind = 2
    )
)

class OnboardingV2Activity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LockedInTheme {
                OnboardingV2Screen(
                    onComplete = {
                        OnboardingV2Gate.markCompleted(this)
                        val next = Intent(this, EntryGateActivity::class.java)
                            .putExtra(EntryGateActivity.EXTRA_SKIP_ONBOARDING_V2, true)
                        startActivity(next)
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun OnboardingV2Screen(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val view = LocalView.current
    val reducedMotion = LocalReducedMotion.current
    var currentIndex by remember { mutableIntStateOf(0) }
    val slideCount = ONBOARDING_V2_SLIDES.size
    val parallaxOffset by animateFloatAsState(
        targetValue = -currentIndex * 42f * 0.3f,
        animationSpec = if (reducedMotion) snap() else Motion.springGentle,
        label = "onboarding_v2_parallax"
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = palette.bg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.primary.copy(alpha = 0.16f),
                            palette.bg,
                            palette.secondary.copy(alpha = 0.08f)
                        )
                    )
                )
        ) {
        val spacing = LocalSpacing.current
        val radius = LocalRadius.current
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.xl, vertical = spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_4)) {
                    repeat(slideCount) { idx ->
                        val active = idx == currentIndex
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .size(width = if (active) 22.dp else 6.dp, height = 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) palette.primary else palette.textMuted.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
                TextButton(
                    onClick = {
                        Haptics.select(view)
                        onComplete()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_v2_skip),
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            AnimatedContent(
                targetState = currentIndex,
                transitionSpec = { Motion.sharedAxisX(forward = targetState >= initialState, reducedMotion = reducedMotion) },
                label = "onboarding_v2_slide"
            ) { idx ->
                val slide = ONBOARDING_V2_SLIDES[idx]
                val slideMood = when (idx) {
                    0 -> PetMood.EXCITED
                    1 -> PetMood.THINKING
                    else -> PetMood.PROUD
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(palette.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        ArlunaCanvasPet(
                            isFocusing = false,
                            petId = StudyPetId.EMBER_FOX,
                            petMood = slideMood,
                            petLevel = idx + 1,
                            collapsible = false,
                            slotSizeDp = 76.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.l))
                    OnboardingV2Illustration(
                        kind = slide.illustrationKind,
                        primary = palette.primary,
                        accent = palette.secondary,
                        surface = palette.surface1,
                        border = palette.primary.copy(alpha = 0.28f),
                        modifier = Modifier
                            .size(168.dp)
                            .graphicsLayer {
                                translationX = if (reducedMotion) 0f else parallaxOffset
                            }
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    Text(
                        text = stringResource(slide.titleRes),
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(spacing.m))
                    Text(
                        text = stringResource(slide.bodyRes),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = spacing.s)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            val isLast = currentIndex == slideCount - 1
            Button(
                onClick = {
                    if (isLast) {
                        Haptics.celebrate(view)
                        onComplete()
                    } else {
                        Haptics.confirm(view)
                        currentIndex += 1
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(radius.l),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = stringResource(ONBOARDING_V2_SLIDES[currentIndex].ctaRes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(spacing.m))
        }
        }
    }
}

@Composable
private fun OnboardingV2Illustration(
    kind: Int,
    primary: Color,
    accent: Color,
    surface: Color,
    border: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = surface,
            topLeft = Offset(w * 0.08f, h * 0.12f),
            size = Size(w * 0.84f, h * 0.76f),
            cornerRadius = CornerRadius(28f, 28f)
        )
        drawRoundRect(
            color = border,
            topLeft = Offset(w * 0.08f, h * 0.12f),
            size = Size(w * 0.84f, h * 0.76f),
            cornerRadius = CornerRadius(28f, 28f),
            style = Stroke(width = 3f)
        )
        when (kind) {
            0 -> {
                // Capture anything: ink stroke, photo frame, voice bars
                drawCircle(color = primary.copy(alpha = 0.25f), radius = w * 0.18f, center = Offset(w * 0.36f, h * 0.44f))
                drawCircle(color = primary, radius = w * 0.08f, center = Offset(w * 0.36f, h * 0.44f))
                drawRoundRect(color = accent, topLeft = Offset(w * 0.56f, h * 0.32f), size = Size(w * 0.18f, h * 0.26f), cornerRadius = CornerRadius(12f, 12f))
                drawLine(color = primary, start = Offset(w * 0.22f, h * 0.70f), end = Offset(w * 0.76f, h * 0.66f), strokeWidth = 8f)
            }
            1 -> {
                // Organize by chapter: clean stacked bars
                for (i in 0..2) {
                    val y = h * (0.30f + i * 0.17f)
                    drawRoundRect(
                        color = if (i == 0) primary else accent.copy(alpha = 0.75f - i * 0.15f),
                        topLeft = Offset(w * 0.20f, y),
                        size = Size(w * (0.60f - i * 0.10f), h * 0.09f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
            else -> {
                // Review what you forget: layered flashcards + checkmark dot
                drawRoundRect(color = accent.copy(alpha = 0.35f), topLeft = Offset(w * 0.28f, h * 0.28f), size = Size(w * 0.48f, h * 0.44f), cornerRadius = CornerRadius(16f, 16f))
                drawRoundRect(color = primary, topLeft = Offset(w * 0.22f, h * 0.34f), size = Size(w * 0.48f, h * 0.44f), cornerRadius = CornerRadius(16f, 16f))
                drawCircle(color = Color.White, radius = w * 0.06f, center = Offset(w * 0.46f, h * 0.56f))
            }
        }
    }
}
