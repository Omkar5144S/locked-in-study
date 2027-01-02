package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.ui.notebook.DockEdge
import app.omkar.lockedin.nativeui.ui.notebook.DockableToolMenuMath
import app.omkar.lockedin.nativeui.ui.notebook.SpatialGpuPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.6.15 Phase 3 (G1-G5) pure-JVM deterministic verification suite:
 * - Library -> Note Editor SharedTransitionLayout / sharedBounds / scaleToBounds / onVisibilityChanged.
 * - Non-destructive Focus Mode keeping Top Bar & Tool Dock/Rail mounted with graphicsLayer alpha,
 *   interaction gating, and hideFromAccessibility semantics.
 * - 4-edge physics tool dock using Animatable, MediumBouncy/Medium spring, Modifier.offset { IntOffset },
 *   and static isHighTierGpu backdrop alpha gating (0.82f vs 0.95f).
 * - Zero per-frame noise, ProGuard pins, versionCode 410, and CHANGELOG entry.
 */
class V3615SpatialUxMotionTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    private fun stripComments(src: String): String = src
        .replace(Regex("""/\*[\s\S]*?\*/"""), "")
        .replace(Regex("""//.*"""), "")

    @Test
    fun g2SharedTransitionLayoutUsesSharedBoundsScaleToBoundsAndVisibilityGuard() {
        val notebookSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        val policySrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/SpatialMotionPolicy.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/SpatialMotionPolicy.kt"
        ).readText()

        assertTrue(notebookSrc.contains("SharedTransitionLayout("))
        assertTrue(notebookSrc.contains("Modifier.sharedBounds("))
        assertTrue(notebookSrc.contains("SharedTransitionScope.ResizeMode.ScaleToBounds()"))
        assertTrue(notebookSrc.contains(".onVisibilityChanged { isVisible -> isCardVisible = isVisible }"))
        assertTrue(notebookSrc.contains(".onVisibilityChanged { isVisible -> isResumeCardVisible = isVisible }"))
        assertTrue(notebookSrc.contains("if (isCardVisible)"))
        assertTrue(notebookSrc.contains("if (isResumeCardVisible)"))
        assertTrue(policySrc.contains("fun Modifier.onVisibilityChanged("))
        assertTrue(policySrc.contains("coords.isAttached"))
        assertTrue(policySrc.contains("DisposableEffect("))
    }

    @Test
    fun g2FocusModeFadesChromeViaGraphicsLayerAndHidesAccessibilityWithoutRemount() {
        val notebookSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        val chromeSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookEditorChrome.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookEditorChrome.kt"
        ).readText()
        val dockSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt"
        ).readText()

        // Ensure Top Bar / Tool Dock / Tool Rail are never gated by `if (isImmersiveFullscreen)` removal.
        assertFalse(notebookSrc.contains("if (isImmersiveFullscreen) {\n                    Column(modifier = Modifier.fillMaxSize().background(stageBgColor))"))
        assertFalse(notebookSrc.contains("} else if (isLandscape) {"))
        assertTrue(notebookSrc.contains("graphicsLayer { alpha = toolbarAlpha }"))
        assertTrue(notebookSrc.contains("hideFromAccessibility()"))
        assertTrue(notebookSrc.contains("chromeEnabled = toolbarInteractive"))
        assertTrue(notebookSrc.contains("dimmedAlpha = if (isImmersiveFullscreen) 0f else 0.08f"))

        assertTrue(chromeSrc.contains("chromeEnabled: Boolean = true"))
        assertTrue(chromeSrc.contains("enabled = chromeEnabled && canUndo"))
        assertTrue(chromeSrc.contains("enabled = chromeEnabled && canRedo"))
        assertTrue(dockSrc.contains("graphicsLayer { this.alpha = alpha }"))
        assertTrue(dockSrc.contains("hideFromAccessibility()"))
        assertTrue(dockSrc.contains("LocalFocusChromeInteractive provides interactive"))
    }

    @Test
    fun g2DraggableToolDockUsesAnimatableMediumBouncyOffsetLambdaAndGpuTierAlpha() {
        val dockSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt"
        ).readText()

        assertTrue(dockSrc.contains("remember { Animatable(0f) }"))
        assertTrue(dockSrc.contains("Spring.DampingRatioMediumBouncy"))
        assertTrue(dockSrc.contains("Spring.StiffnessMedium"))
        assertTrue(dockSrc.contains(".offset {"))
        assertTrue(dockSrc.contains("IntOffset("))
        assertTrue(dockSrc.contains("offsetXAnim.value.roundToInt()"))
        assertTrue(dockSrc.contains("offsetYAnim.value.roundToInt()"))
        assertTrue(dockSrc.contains("FloatArray(2)"))
        assertTrue(dockSrc.contains("isHighTierGpu: Boolean = rememberIsHighTierGpu()"))
        assertTrue(dockSrc.contains("MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = backdropAlpha)"))
        assertTrue(dockSrc.contains("SpatialGpuPolicy.dockBackdropAlpha(isHighTierGpu)"))
    }

    @Test
    fun g3ZeroPerFrameNoiseAndGpuTierFallbackLogic() {
        val policyCode = stripComments(
            resolveRepoFile(
                "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/SpatialMotionPolicy.kt",
                "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/SpatialMotionPolicy.kt"
            ).readText()
        )
        val dockCode = stripComments(
            resolveRepoFile(
                "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt",
                "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/DockableActiveToolMenu.kt"
            ).readText()
        )

        listOf("RuntimeShader", "Perlin", "Random(").forEach { banned ->
            assertFalse("SpatialMotionPolicy must not use $banned", policyCode.contains(banned))
            assertFalse("DockableActiveToolMenu must not use $banned", dockCode.contains(banned))
        }

        // Flagship 12 GB device enables translucent 0.82f backdrop.
        assertTrue(SpatialGpuPolicy.resolveIsHighTierGpu(12L * 1024 * 1024 * 1024, false, "qcom", "iQOO 15"))
        assertEquals(0.82f, SpatialGpuPolicy.dockBackdropAlpha(true), 0.0001f)

        // Mid-range Dimensity (Realme 15x), Helio G80 (Vivo Y33s), low-RAM, and unknown RAM fall back to 0.95f.
        assertFalse(SpatialGpuPolicy.resolveIsHighTierGpu(6L * 1024 * 1024 * 1024, false, "mt6835", "Realme 15x"))
        assertFalse(SpatialGpuPolicy.resolveIsHighTierGpu(8L * 1024 * 1024 * 1024, false, "mt6769", "Vivo Y33s"))
        assertFalse(SpatialGpuPolicy.resolveIsHighTierGpu(8L * 1024 * 1024 * 1024, false, "helio g80", "Generic"))
        assertFalse(SpatialGpuPolicy.resolveIsHighTierGpu(12L * 1024 * 1024 * 1024, true, "qcom", "LowRam"))
        assertFalse(SpatialGpuPolicy.resolveIsHighTierGpu(0L, false, "qcom", "Unknown"))
        assertEquals(0.95f, SpatialGpuPolicy.dockBackdropAlpha(false), 0.0001f)

        // Focus chrome interaction and accessibility threshold checks.
        assertEquals(0f, SpatialGpuPolicy.focusModeTargetAlpha(true), 0.0001f)
        assertEquals(1f, SpatialGpuPolicy.focusModeTargetAlpha(false), 0.0001f)
        assertFalse(SpatialGpuPolicy.isChromeInteractive(0f))
        assertTrue(SpatialGpuPolicy.shouldHideChromeFromAccessibility(0f))
        assertTrue(SpatialGpuPolicy.isChromeInteractive(0.08f))
        assertFalse(SpatialGpuPolicy.shouldHideChromeFromAccessibility(0.08f))
        assertTrue(SpatialGpuPolicy.isChromeInteractive(1f))
        assertFalse(SpatialGpuPolicy.shouldHideChromeFromAccessibility(1f))

        // Pure viewport visibility math.
        assertTrue(SpatialGpuPolicy.isRectVisibleInViewport(0f, 10f, 200f, 300f, 1080f, 2400f))
        assertTrue(SpatialGpuPolicy.isRectVisibleInViewport(-50f, 10f, 10f, 300f, 1080f, 2400f))
        assertFalse(SpatialGpuPolicy.isRectVisibleInViewport(0f, -300f, 200f, 0f, 1080f, 2400f))
        assertFalse(SpatialGpuPolicy.isRectVisibleInViewport(0f, 2400f, 200f, 2700f, 1080f, 2400f))
        assertFalse(SpatialGpuPolicy.isRectVisibleInViewport(1080f, 10f, 1280f, 300f, 1080f, 2400f))
        assertFalse(SpatialGpuPolicy.isRectVisibleInViewport(0f, 0f, 0f, 100f, 1080f, 2400f))
        assertFalse(SpatialGpuPolicy.isRectVisibleInViewport(Float.NaN, 0f, 100f, 100f, 1080f, 2400f))

        // Dock 4-edge snap and key formatting invariants.
        assertEquals(DockEdge.BOTTOM, DockableToolMenuMath.nearestEdge(500f, 960f, 1000f, 1000f))
        assertEquals(DockEdge.TOP, DockableToolMenuMath.nearestEdge(500f, 20f, 1000f, 1000f))
        assertEquals(DockEdge.LEFT, DockableToolMenuMath.nearestEdge(20f, 500f, 1000f, 1000f))
        assertEquals(DockEdge.RIGHT, DockableToolMenuMath.nearestEdge(980f, 500f, 1000f, 1000f))
        assertEquals("note_card_deck_42", SpatialGpuPolicy.sharedCardKey("deck_42"))
    }

    @Test
    fun g5VersionChangelogAndProguardPinsAligned() {
        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 417"))
        assertTrue(gradle.contains("versionName \"3.6.22\""))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))

        val changelog = resolveRepoFile("../../CHANGELOG.md", "CHANGELOG.md").readText()
        assertTrue(changelog.contains("## [3.6.15]"))
        assertTrue(
            changelog.contains(
                "Phase 3: Spatial UX & Motion — SharedTransitionLayout morphs, non-destructive Focus Mode, and physics-based 4-edge tool dock."
            )
        )
    }
}
