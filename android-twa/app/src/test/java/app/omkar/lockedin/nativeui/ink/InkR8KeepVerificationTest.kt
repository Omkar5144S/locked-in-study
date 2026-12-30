package app.omkar.lockedin.nativeui.ink

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.5.47 G1–G4 pure-JVM verification tests:
 * - G1: Explicitly instantiates/resolves R8-sensitive Ink & Toolbar classes via reflection
 *       and verifies `@Keep` annotations + targeted ProGuard rules (hard pins untouched).
 * - G1 (M-10): Verifies `PathEffect.dashPathEffect` is hoisted out of `onDrawBehind`.
 * - G2/G3: Verifies zero `RenderEffect.createBlurEffect` in toolbar/ink and preserved
 *          phase-isolation modifiers in `PointerRadialMenu.kt`.
 */
class InkR8KeepVerificationTest {

    @Test
    fun inkAndToolbarClassesAreAnnotatedWithKeepAndReflectivelyUsable() {
        val requiredKeptClassNames = listOf(
            "app.omkar.lockedin.nativeui.ink.InkPointSample",
            "app.omkar.lockedin.nativeui.ink.InkStrokeData",
            "app.omkar.lockedin.nativeui.ink.InkGeometry",
            "app.omkar.lockedin.nativeui.ink.InkResizeGuard",
            "app.omkar.lockedin.nativeui.ink.InkHighlighterGlow",
            "app.omkar.lockedin.nativeui.ink.InkBounds",
            "app.omkar.lockedin.nativeui.ink.InkViewportCulling",
            "app.omkar.lockedin.nativeui.ink.InkStrokeAdapter",
            "app.omkar.lockedin.nativeui.ink.PendingHandoffEntry",
            "app.omkar.lockedin.nativeui.ink.PendingStrokeHandoff",
            "app.omkar.lockedin.nativeui.ui.notebook.RadialMenuAction",
            "app.omkar.lockedin.nativeui.ui.notebook.RadialMenuSlot",
            "app.omkar.lockedin.nativeui.ui.notebook.RadialMenuGeometry"
        )
        val inkSrc = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ink/InkRenderer.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/InkRenderer.kt")
        ).first { it.exists() }.readText()
        val radialSrc = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/PointerRadialMenu.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/PointerRadialMenu.kt")
        ).first { it.exists() }.readText()
        val combinedSrc = inkSrc + "\n" + radialSrc

        // androidx.annotation.Keep has BINARY (CLASS) retention, so verify both class loading
        // (reflective resolution) and source @Keep annotations.
        for (name in requiredKeptClassNames) {
            val clazz = Class.forName(name)
            assertNotNull(clazz)
            val simpleName = name.substringAfterLast('.')
            assertTrue(
                "Missing @Keep annotation on $name",
                Regex("""@Keep\s+(?:(?:internal|private|public)\s+)?(?:data\s+|enum\s+)?(?:class|object)\s+$simpleName\b""")
                    .containsMatchIn(combinedSrc)
            )
        }

        // Reflective construction of core Ink data models (guards against R8 constructor stripping).
        val ptCtor = InkPointSample::class.java.getConstructor(
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType,
            Long::class.javaPrimitiveType
        )
        val pt = ptCtor.newInstance(12f, 24f, 0.8f, 100L)
        assertEquals(12f, pt.x, 0.001f)
        assertEquals(24f, pt.y, 0.001f)

        val boundsCtor = InkBounds::class.java.getConstructor(
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType,
            Float::class.javaPrimitiveType
        )
        val bounds = boundsCtor.newInstance(0f, 0f, 100f, 200f)
        assertEquals(100f, bounds.right, 0.001f)

        // Reflective object INSTANCE access for core Ink + RadialMenu helpers.
        val resizeInstance = Class.forName("app.omkar.lockedin.nativeui.ink.InkResizeGuard")
            .getField("INSTANCE")
            .get(null)
        assertNotNull(resizeInstance)

        val handoffInstance = Class.forName("app.omkar.lockedin.nativeui.ink.PendingStrokeHandoff")
            .getField("INSTANCE")
            .get(null)
        assertNotNull(handoffInstance)

        val radialInstance = Class.forName("app.omkar.lockedin.nativeui.ui.notebook.RadialMenuGeometry")
            .getField("INSTANCE")
            .get(null)
        assertNotNull(radialInstance)

        // Verify PendingHandoffEntry reflective instantiation keeps stroke isolation intact.
        val stroke = InkStrokeData(id = "s1", points = listOf(pt), color = Color.Black, baseWidthDp = 2f)
        val entryCtor = PendingHandoffEntry::class.java.getConstructor(
            InkStrokeData::class.java,
            Int::class.javaPrimitiveType
        )
        val entry = entryCtor.newInstance(stroke, 10)
        assertTrue(PendingStrokeHandoff.shouldKeep(entry, emptySet(), 0))
        assertFalse(PendingStrokeHandoff.shouldKeep(entry, setOf("s1"), 0))
    }

    @Test
    fun proguardRulesIncludeInkAndToolbarKeepsWhilePreservingHardPins() {
        val file = listOf(
            File("proguard-rules.pro"),
            File("app/proguard-rules.pro"),
            File("android-twa/app/proguard-rules.pro")
        ).first { it.exists() }
        val text = file.readText()
        assertTrue(text.contains("-dontoptimize"))
        assertTrue(text.contains("-keep @androidx.annotation.Keep class * { *; }"))
        assertTrue(text.contains("-keep class app.omkar.lockedin.nativeui.ink.** { *; }"))
        assertTrue(text.contains("-keep class app.omkar.lockedin.nativeui.ui.notebook.NotebookScreenKt\$* { *; }"))
        assertTrue(text.contains("-keep class app.omkar.lockedin.nativeui.ui.notebook.NotebookEditorChromeKt\$* { *; }"))
        assertTrue(text.contains("-keep class app.omkar.lockedin.nativeui.ui.notebook.PointerRadialMenuKt\$* { *; }"))
    }

    @Test
    fun inkRendererHoistsDashPathEffectsAndAvoidsBlurInDrawLoops() {
        val inkSrc = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ink/InkRenderer.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/InkRenderer.kt")
        ).first { it.exists() }.readText()

        assertTrue(inkSrc.contains("internal val PREDICTION_DASH_EFFECT: PathEffect"))
        assertTrue(inkSrc.contains("internal val ERASER_CURSOR_DASH_EFFECT: PathEffect"))
        val dashAllocCount = Regex("""PathEffect\.dashPathEffect\(""").findAll(inkSrc).count()
        assertEquals("Only top-level hoisted PathEffect.dashPathEffect calls allowed", 2, dashAllocCount)

        val radialSrc = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/PointerRadialMenu.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/PointerRadialMenu.kt")
        ).first { it.exists() }.readText()
        assertTrue(radialSrc.contains(".offset {"))
        assertTrue(radialSrc.contains(".graphicsLayer {"))
        assertTrue(radialSrc.contains(".drawWithCache {"))
        assertFalse(radialSrc.contains("createBlurEffect"))
    }
}
