package app.omkar.lockedin.nativeui.syllabus

import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * v3.5.38 G1–G3 pure-JVM tests:
 * - Tier 0 spatial grouping clusters strokes into TEXT_LINE, DIAGRAM, and MARGIN_DOODLE.
 * - Tier 1 $Q recognizer detects >= 5 (all 9) schematic shapes with >90% accuracy on noisy synthetic samples.
 * - Room schema v18 + WAL pin invariants.
 */
class LivingSyllabusTier01Test {

    private fun stroke(id: String, pts: List<Pair<Float, Float>>, shape: String = "freehand"): SharedStroke =
        SharedStroke(
            id = id,
            points = pts.map { (x, y) -> NormalizedPoint(x, y) },
            colorArgb = 0xFF111827L,
            thickness = 3f,
            shape = shape
        )

    @Test
    fun spatialGrouperClustersLinesDiagramsAndMarginDoodles() {
        val strokes = listOf(
            // Line 1: 3 short horizontal strokes aligned vertically around y=0.20..0.24
            stroke("t1", listOf(0.20f to 0.21f, 0.25f to 0.23f, 0.28f to 0.21f)),
            stroke("t2", listOf(0.31f to 0.22f, 0.36f to 0.20f, 0.39f to 0.24f)),
            stroke("t3", listOf(0.43f to 0.21f, 0.48f to 0.23f, 0.51f to 0.22f)),

            // Diagram: large overlapping box + diagonal vector around y=0.45..0.68
            stroke("d1", listOf(0.30f to 0.45f, 0.55f to 0.45f, 0.55f to 0.65f, 0.30f to 0.65f, 0.30f to 0.45f)),
            stroke("d2", listOf(0.42f to 0.45f, 0.42f to 0.68f)),

            // Margin doodle: tiny isolated scribble inside left margin
            stroke("m1", listOf(0.03f to 0.80f, 0.06f to 0.82f, 0.04f to 0.84f))
        )

        val groups = StrokeSpatialGrouper.groupStrokes(
            strokes = strokes,
            pageId = "page-1",
            notebookId = "nb-1",
            nowMs = 1_000L
        )
        assertEquals("Expected 3 distinct clusters (text line, diagram, margin doodle)", 3, groups.size)

        val textGroup = groups.firstOrNull { "t1" in it.strokeIds }
        assertNotNull(textGroup)
        assertEquals(StrokeGroupKind.TEXT_LINE, textGroup?.kind)
        assertEquals(setOf("t1", "t2", "t3"), textGroup?.strokeIds?.toSet())
        assertEquals(StrokeGroupIndexState.DIRTY, textGroup?.indexState)

        val diagramGroup = groups.firstOrNull { "d1" in it.strokeIds }
        assertNotNull(diagramGroup)
        assertEquals(StrokeGroupKind.DIAGRAM, diagramGroup?.kind)
        assertEquals(setOf("d1", "d2"), diagramGroup?.strokeIds?.toSet())
        assertEquals(StrokeGroupIndexState.DIRTY, diagramGroup?.indexState)

        val marginGroup = groups.firstOrNull { "m1" in it.strokeIds }
        assertNotNull(marginGroup)
        assertEquals(StrokeGroupKind.MARGIN_DOODLE, marginGroup?.kind)
        assertEquals(StrokeGroupIndexState.SKIPPED, marginGroup?.indexState)

        val entity = diagramGroup!!.toEntity()
        assertEquals("page-1", entity.pageId)
        assertEquals("nb-1", entity.notebookId)
        assertEquals("DIAGRAM", entity.kind)
    }

    @Test
    fun dollarQRecognizesSyntheticSchematicShapesAbove90PercentAccuracy() {
        val rng = Random(42)

        fun jitterAndTransform(
            strokes: List<List<Pair<Float, Float>>>,
            scale: Float,
            dx: Float,
            dy: Float,
            jitter: Float
        ): List<List<Pair<Float, Float>>> = strokes.map { s ->
            s.map { (x, y) ->
                val jx = (rng.nextFloat() * 2f - 1f) * jitter
                val jy = (rng.nextFloat() * 2f - 1f) * jitter
                (x * scale + dx + jx) to (y * scale + dy + jy)
            }
        }

        fun line(x1: Float, y1: Float, x2: Float, y2: Float, steps: Int = 6): List<Pair<Float, Float>> =
            List(steps + 1) { i ->
                val t = i.toFloat() / steps
                (x1 + (x2 - x1) * t) to (y1 + (y2 - y1) * t)
            }

        fun poly(verts: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
            val out = ArrayList<Pair<Float, Float>>()
            for (i in 0 until verts.lastIndex) {
                val seg = line(verts[i].first, verts[i].second, verts[i + 1].first, verts[i + 1].second, 5)
                if (out.isEmpty()) out.addAll(seg) else out.addAll(seg.drop(1))
            }
            return out
        }

        fun circle(rx: Float, ry: Float, steps: Int = 26): List<Pair<Float, Float>> =
            List(steps + 1) { i ->
                val a = (2.0 * PI * i) / steps
                (0.5f + rx * cos(a).toFloat()) to (0.5f + ry * sin(a).toFloat())
            }

        val hex = List(7) { i ->
            val a = Math.toRadians(-90.0 + i * 60.0)
            (0.5f + 0.38f * cos(a).toFloat()) to (0.5f + 0.38f * sin(a).toFloat())
        }

        val canonical: List<Pair<String, List<List<Pair<Float, Float>>>>> = listOf(
            "RECTANGLE" to listOf(poly(listOf(0.15f to 0.25f, 0.85f to 0.25f, 0.85f to 0.75f, 0.15f to 0.75f, 0.15f to 0.25f))),
            "TRIANGLE" to listOf(poly(listOf(0.50f to 0.15f, 0.88f to 0.82f, 0.12f to 0.82f, 0.50f to 0.15f))),
            "ELLIPSE" to listOf(circle(0.42f, 0.22f)),
            "PULLEY_CIRCLE" to listOf(circle(0.32f, 0.32f, 24), line(0.18f, 0.5f, 0.18f, 0.92f, 4), line(0.82f, 0.5f, 0.82f, 0.92f, 4)),
            "RESISTOR_ZIGZAG" to listOf(poly(listOf(0.05f to 0.50f, 0.20f to 0.50f, 0.28f to 0.28f, 0.38f to 0.72f, 0.48f to 0.28f, 0.58f to 0.72f, 0.68f to 0.28f, 0.76f to 0.50f, 0.95f to 0.50f))),
            "SINE_WAVE" to listOf(List(32) { i -> val t = i / 31f; (0.05f + 0.9f * t) to (0.5f - 0.32f * sin(2.0 * PI * t).toFloat()) }),
            "BENZENE_RING" to listOf(poly(hex), circle(0.18f, 0.18f, 16)),
            "ARROW" to listOf(line(0.10f, 0.50f, 0.90f, 0.50f, 8), poly(listOf(0.70f to 0.30f, 0.90f to 0.50f, 0.70f to 0.70f))),
            "VECTOR" to listOf(line(0.15f, 0.85f, 0.85f, 0.15f, 8), poly(listOf(0.62f to 0.15f, 0.85f to 0.15f, 0.85f to 0.38f)))
        )

        var total = 0
        var correct = 0
        var totalFullMatches = 0
        var totalTemplatesEvaluated = 0

        for ((expectedTag, baseStrokes) in canonical) {
            repeat(5) { trial ->
                val scale = 0.6f + trial * 0.25f
                val dx = (trial - 2) * 0.15f
                val dy = (2 - trial) * 0.10f
                val sample = jitterAndTransform(baseStrokes, scale, dx, dy, jitter = 0.008f)
                val match = DollarQRecognizer.recognize(sample)
                total++
                if (match != null) {
                    totalFullMatches += match.fullCloudMatchesEvaluated
                    totalTemplatesEvaluated += match.totalTemplates
                    if (match.shapeTag == expectedTag) correct++
                }
            }
        }

        val accuracy = correct.toDouble() / total.toDouble()
        assertTrue("Expected >90% accuracy across 9 shapes ($correct/$total = $accuracy)", accuracy > 0.90)
        assertTrue(
            "Expected LUT lower-bound pruning to skip full cloud matches ($totalFullMatches / $totalTemplatesEvaluated)",
            totalFullMatches < totalTemplatesEvaluated
        )
    }

    @Test
    fun appDatabaseEnablesVersion18AndWalMode() {
        val appDb = File("src/main/java/app/omkar/lockedin/data/db/AppDatabase.kt").readText()
        assertTrue("AppDatabase must be at least version = 18", Regex("""version\s*=\s*(1[89]|2[0-9])""").containsMatchIn(appDb))
        assertTrue("AppDatabase must explicitly enable WAL", appDb.contains("JournalMode.WRITE_AHEAD_LOGGING"))
        assertTrue("AppDatabase must register MIGRATION_17_18", appDb.contains("MIGRATION_17_18"))
        assertTrue("AppDatabase must register MIGRATION_18_19", appDb.contains("MIGRATION_18_19"))
        assertTrue("AppDatabase must register MIGRATION_19_20", appDb.contains("MIGRATION_19_20"))
    }
}
