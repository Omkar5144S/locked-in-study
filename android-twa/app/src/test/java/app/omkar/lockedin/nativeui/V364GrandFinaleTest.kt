package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.data.ConstellationEngine
import app.omkar.lockedin.nativeui.data.FlaggedMistakeEntry
import app.omkar.lockedin.nativeui.data.PyqAttemptStat
import app.omkar.lockedin.nativeui.data.PyqQuestion
import app.omkar.lockedin.nativeui.ink.LaserFadeEngine
import app.omkar.lockedin.nativeui.ink.LaserTrailSample
import app.omkar.lockedin.nativeui.ink.LaserVariant
import app.omkar.lockedin.nativeui.ink.SmudgeEngine
import app.omkar.lockedin.nativeui.ink.TapeEngine
import app.omkar.lockedin.nativeui.ink.TapeMaskObject
import app.omkar.lockedin.nativeui.spatial.ClosureLink
import app.omkar.lockedin.nativeui.spatial.Constellation2dEdgeKind
import app.omkar.lockedin.nativeui.spatial.Constellation2dEngine
import app.omkar.lockedin.nativeui.spatial.Constellation2dNodeKind
import app.omkar.lockedin.nativeui.spatial.GhostOverlayCluster
import app.omkar.lockedin.nativeui.spatial.MistakeDnaLink
import app.omkar.lockedin.nativeui.spatial.NoteLinkNode
import app.omkar.lockedin.nativeui.spatial.SpatialBounds
import app.omkar.lockedin.nativeui.spatial.SpatialPoint
import app.omkar.lockedin.nativeui.spatial.SpatialStrokeBatch
import app.omkar.lockedin.nativeui.study.StudioPresetKind
import app.omkar.lockedin.nativeui.study.StudioPresetOutput
import app.omkar.lockedin.nativeui.study.StudioPresetsEngine
import app.omkar.lockedin.nativeui.ui.notebook.GhostOverlayRenderMath
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.6.4 (Grand Finale) pure-JVM unit tests covering G1–G4:
 * - G1: Constellation 2D deterministic layout math, Living Syllabus closure & Mistake DNA links,
 *       hit-testing, and Ghost Overlay alpha blending / viewport culling.
 * - G2: Non-destructive Smudge Gaussian displacement, Tape rigid object masking/move,
 *       and Laser pointer ~900ms fade + deterministic rainbow color.
 * - G3: Studio Auto-format (`studio.structured`) and Meeting brief (`studio.meeting`)
 *       offline fallback, sourceHash staleness detection, and JSON roundtrip.
 * - G4: 500+ stroke perf-floor budget verification (<16ms on JVM for combined pipeline).
 */
class V364GrandFinaleTest {

    // -------------------------------------------------------------------------
    // G1: Constellation 2D Layout & Ghost Overlay Alpha Blending
    // -------------------------------------------------------------------------

    @Test
    fun constellation2dBuildsClosureMistakeAndNoteLinksWithinBounds() {
        val pyqs = listOf(
            PyqQuestion("q1", "Physics", "Optics", "JEE Main", "easy", "Q1", listOf("A", "B", "C", "D"), 0, "", "", listOf("snell"), "orig"),
            PyqQuestion("q2", "Maths", "Calculus", "JEE Main", "medium", "Q2", listOf("A", "B", "C", "D"), 1, "", "", listOf("limits"), "orig")
        )
        val base = ConstellationEngine.buildGraph(
            questions = pyqs,
            statsById = mapOf("q1" to PyqAttemptStat(5, 4)),
            nowMs = 10_000L
        )
        val graph = Constellation2dEngine.buildGraph(
            constellationGraph = base,
            closureLinks = listOf(
                ClosureLink(ancestorId = "syl::Physics", descendantId = "chap::Physics::Optics", depth = 1)
            ),
            mistakeLinks = listOf(
                MistakeDnaLink(
                    conceptId = "sign_flip",
                    label = "Sign flip in Optics",
                    failureMode = 1,
                    riskScore = 0.8f,
                    relatedChapterId = "Physics::Optics"
                )
            ),
            notes = listOf(
                NoteLinkNode("n1", "Snell Law Derivation", "Physics", linkedConceptIds = listOf("Physics::Optics"))
            )
        )

        assertTrue(graph.nodes.isNotEmpty())
        assertTrue(graph.edges.any { it.kind == Constellation2dEdgeKind.CLOSURE })
        assertTrue(graph.edges.any { it.kind == Constellation2dEdgeKind.MISTAKE_DNA })
        assertTrue(graph.edges.any { it.kind == Constellation2dEdgeKind.NOTE_LINK })
        assertTrue(graph.nodes.any { it.kind == Constellation2dNodeKind.NOTE && it.id == "note::n1" })

        for (node in graph.nodes) {
            assertTrue("x out of bounds: ${node.x}", node.x in Constellation2dEngine.MIN_COORD..Constellation2dEngine.MAX_COORD)
            assertTrue("y out of bounds: ${node.y}", node.y in Constellation2dEngine.MIN_COORD..Constellation2dEngine.MAX_COORD)
            assertFalse("x is NaN", node.x.isNaN())
            assertFalse("y is NaN", node.y.isNaN())
        }

        // Deterministic layout: running twice yields identical coordinates.
        val graph2 = Constellation2dEngine.buildGraph(
            constellationGraph = base,
            closureLinks = listOf(ClosureLink("syl::Physics", "chap::Physics::Optics", 1)),
            mistakeLinks = listOf(MistakeDnaLink("sign_flip", "Sign flip in Optics", 1, 0.8f, "Physics::Optics")),
            notes = listOf(NoteLinkNode("n1", "Snell Law Derivation", "Physics", linkedConceptIds = listOf("Physics::Optics")))
        )
        assertEquals(graph.nodes.map { it.x to it.y }, graph2.nodes.map { it.x to it.y })

        // Hit-testing finds node accurately at default and zoomed camera states.
        val target = graph.nodes.first()
        val hit = Constellation2dEngine.hitTestNode(
            nodes = graph.nodes,
            tapX = target.x * 1000f,
            tapY = target.y * 1000f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            zoomScale = 1f,
            panX = 0f,
            panY = 0f
        )
        assertNotNull(hit)
        assertEquals(target.id, hit?.id)
        assertNull(
            Constellation2dEngine.hitTestNode(
                nodes = graph.nodes,
                tapX = -500f,
                tapY = -500f,
                viewportWidth = 1000f,
                viewportHeight = 1000f,
                zoomScale = 1f,
                panX = 0f,
                panY = 0f
            )
        )
    }

    @Test
    fun ghostOverlayAlphaBlendingAndViewportCullingWorkWithoutBlur() {
        val sameTopicFresh = GhostOverlayRenderMath.computeGhostAlpha(recencyWeight = 1f, isSameTopic = true)
        val crossTopicOld = GhostOverlayRenderMath.computeGhostAlpha(recencyWeight = 0f, isSameTopic = false)
        assertTrue(sameTopicFresh > crossTopicOld)
        assertTrue(sameTopicFresh in GhostOverlayRenderMath.MIN_GHOST_ALPHA..GhostOverlayRenderMath.MAX_GHOST_ALPHA)
        assertTrue(crossTopicOld in GhostOverlayRenderMath.MIN_GHOST_ALPHA..GhostOverlayRenderMath.MAX_GHOST_ALPHA)

        val query = GhostOverlayRenderMath.viewportToNormalizedQuery(
            panX = 0f,
            panY = 0f,
            zoomScale = 1f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            excludePageId = 42L
        )
        assertEquals(42L, query.excludePageId)
        assertEquals(0, query.minX)
        assertEquals(1_000_000, query.maxX)

        val visibleCluster = GhostOverlayCluster(
            clusterId = 1L, pageId = 2L, topicId = 1,
            bounds = SpatialBounds(100_000, 300_000, 100_000, 300_000),
            strokes = listOf(SpatialStrokeBatch(1L, listOf(SpatialPoint(0.1f, 0.1f), SpatialPoint(0.2f, 0.2f)))),
            colorHintArgb = 0xFF334455.toInt()
        )
        val offscreenCluster = visibleCluster.copy(
            clusterId = 2L,
            bounds = SpatialBounds(800_000, 900_000, 800_000, 900_000)
        )
        val croppedViewport = SpatialBounds(0, 500_000, 0, 500_000)
        val filtered = GhostOverlayRenderMath.filterVisibleClusters(
            listOf(visibleCluster, offscreenCluster),
            croppedViewport
        )
        assertEquals(listOf(1L), filtered.map { it.clusterId })

        // Verify source file strictly omits blur RenderEffects.
        val overlaySrc = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/notebook/SpatialGhostOverlay.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/SpatialGhostOverlay.kt")
        ).first { it.exists() }.readText()
        assertFalse(overlaySrc.contains("RenderEffect.createBlurEffect"))
        assertTrue(overlaySrc.contains(".drawWithCache {"))
    }

    // -------------------------------------------------------------------------
    // G2: Smudge, Tape & Laser Non-Destructive Geometry / Timing
    // -------------------------------------------------------------------------

    @Test
    fun smudgeDisplacesVisuallyWithoutMutatingRawStrokeGeometry() {
        val originalPts = listOf(
            NormalizedPoint(0.50f, 0.50f),
            NormalizedPoint(0.52f, 0.50f),
            NormalizedPoint(0.90f, 0.90f)
        )
        val stroke = SharedStroke(
            id = "s_smudge",
            colorArgb = 0xFFFFFFFFL,
            thickness = 4f,
            points = originalPts
        )
        val offsets = SmudgeEngine.computeDisplacements(
            strokes = listOf(stroke),
            pointerX = 0.50f,
            pointerY = 0.50f,
            deltaX = 0.02f,
            deltaY = 0.01f,
            radius = 0.05f,
            strength = 0.8f
        )
        assertTrue("Nearby points must receive displacement", offsets.any { it.pointIndex == 0 })
        assertFalse("Distant point must remain untouched", offsets.any { it.pointIndex == 2 })

        val rendered = SmudgeEngine.applyDisplacementsForRender(stroke, offsets)
        assertNotEquals(originalPts[0].x, rendered[0].x, 0.0001f)
        assertEquals(originalPts[2], rendered[2])
        // Raw stroke must remain 100% immutable!
        assertEquals(originalPts, stroke.points)

        // Merged offsets accumulate smoothly and stay bounded.
        val merged = SmudgeEngine.mergeDisplacements(offsets, offsets)
        assertEquals(offsets.size, merged.size)
        assertTrue(merged.first().dx > offsets.first().dx)
    }

    @Test
    fun tapeMovesAsSingleRigidObjectAndMasksNonDestructively() {
        val tape = TapeEngine.createFromDrag("t1", 0.2f, 0.2f, 0.5f, 0.3f)
        assertTrue(TapeEngine.isPointMasked(listOf(tape), 0.3f, 0.25f))
        assertFalse(TapeEngine.isPointMasked(listOf(tape), 0.8f, 0.8f))

        val moved = TapeEngine.move(tape, dx = 0.1f, dy = 0.2f)
        assertEquals(tape.width, moved.width, 0.0001f)
        assertEquals(tape.height, moved.height, 0.0001f)
        assertEquals(0.3f, moved.normLeft, 0.0001f)
        assertEquals(0.4f, moved.normTop, 0.0001f)

        // Clamping keeps rigid block inside [0, 1] without shrinking.
        val clamped = TapeEngine.move(tape, dx = 5f, dy = 5f)
        assertEquals(1f, clamped.normRight, 0.0001f)
        assertEquals(1f, clamped.normBottom, 0.0001f)
        assertEquals(tape.width, clamped.width, 0.0001f)

        // Reveal toggle stops masking while hitTest still locates block.
        val revealed = TapeEngine.toggleReveal(tape)
        assertFalse(TapeEngine.isPointMasked(listOf(revealed), 0.3f, 0.25f))
        assertEquals("t1", TapeEngine.hitTest(listOf(revealed), 0.3f, 0.25f)?.id)

        // Underlying stroke stays completely untouched.
        val underlyingStroke = SharedStroke("u1", 0xFF000000L, 3f, listOf(NormalizedPoint(0.3f, 0.25f)))
        val tapeStroke = SharedStroke(
            id = "ts1",
            colorArgb = 0xFF334155L,
            thickness = 6f,
            points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.5f, 0.3f)),
            shape = "tape",
            isTape = true
        )
        val movedTapeStroke = TapeEngine.moveTapeStroke(tapeStroke, 0.1f, 0.1f)
        assertEquals(0.3f, movedTapeStroke.points[0].x, 0.0001f)
        assertEquals(NormalizedPoint(0.3f, 0.25f), underlyingStroke.points.single())
    }

    @Test
    fun laserFadesAfter900msAndUsesDeterministicRainbowColors() {
        assertEquals(900L, LaserFadeEngine.DEFAULT_FADE_MS)
        assertEquals(1f, LaserFadeEngine.computeAlpha(createdAtMs = 1000L, nowMs = 1000L), 0.001f)
        val halfAlpha = LaserFadeEngine.computeAlpha(createdAtMs = 1000L, nowMs = 1450L)
        assertTrue("Mid-fade alpha should be between 0 and 1, got $halfAlpha", halfAlpha in 0.1f..0.6f)
        assertEquals(0f, LaserFadeEngine.computeAlpha(createdAtMs = 1000L, nowMs = 1900L), 0.0001f)
        assertEquals(0f, LaserFadeEngine.computeAlpha(createdAtMs = 1000L, nowMs = 2500L), 0.0001f)

        val samples = listOf(
            LaserTrailSample("a", 0.1f, 0.1f, createdAtMs = 1000L, variant = LaserVariant.LINE),
            LaserTrailSample("b", 0.2f, 0.2f, createdAtMs = 1700L, variant = LaserVariant.RAINBOW)
        )
        val pruned = LaserFadeEngine.pruneExpired(samples, nowMs = 2000L)
        assertEquals(listOf("b"), pruned.map { it.id })

        // Deterministic rainbow hue math (no procedural noise / randomness).
        assertEquals(LaserFadeEngine.rainbowColorArgb(0.25f), LaserFadeEngine.rainbowColorArgb(0.25f))
        assertNotEquals(LaserFadeEngine.rainbowColorArgb(0.1f), LaserFadeEngine.rainbowColorArgb(0.6f))
    }

    // -------------------------------------------------------------------------
    // G3: Studio Auto-Format & Meeting Brief Offline Fallback & Staleness
    // -------------------------------------------------------------------------

    @Test
    fun studioPresetsGenerateOfflineOutputsAndDetectStaleness() {
        val noteText = """
            Thermodynamics governs heat, work, and internal energy transformations in physical systems.
            The first law states that energy is conserved during every process and equals heat minus work.
            Entropy measures disorder and always increases in isolated irreversible processes.
            Attendees: Alice, Bob, @Charlie
            Alice: We decided to review Carnot cycles before the mock test.
            TODO: Bob will prepare 10 practice problems by Friday.
            Should we skip adiabatic derivations until Saturday?
        """.trimIndent()

        val structured = StudioPresetsEngine.generateOffline(
            kind = StudioPresetKind.STRUCTURED,
            sourceText = noteText,
            title = "Thermodynamics",
            nowMs = 1234L
        )
        assertEquals("studio.structured", structured.key)
        assertFalse(structured.usedCloudAi)
        assertTrue(structured.markdown.contains("## Overview"))
        assertTrue(structured.markdown.contains("## Key points"))
        assertTrue(structured.markdown.contains("## Key terms"))

        val meeting = StudioPresetsEngine.generateOffline(
            kind = StudioPresetKind.MEETING,
            sourceText = noteText,
            title = "Study Sync",
            nowMs = 1234L
        )
        assertEquals("studio.meeting", meeting.key)
        assertFalse(meeting.usedCloudAi)
        assertTrue(meeting.markdown.contains("## Attendees"))
        assertTrue(meeting.markdown.contains("Alice"))
        assertTrue(meeting.markdown.contains("Bob"))
        assertTrue(meeting.markdown.contains("## Decisions"))
        assertTrue(meeting.markdown.contains("decided"))
        assertTrue(meeting.markdown.contains("## Action items"))
        assertTrue(meeting.markdown.contains("prepare 10 practice problems"))
        assertTrue(meeting.markdown.contains("## Open questions"))
        assertTrue(meeting.markdown.contains("Should we skip adiabatic derivations"))

        // Staleness check via SHA-256 sourceHash.
        val sameHash = StudioPresetsEngine.computeSourceHash(noteText)
        val changedHash = StudioPresetsEngine.computeSourceHash("$noteText\nExtra sentence added.")
        assertFalse(structured.isOutdated(sameHash))
        assertTrue(structured.isOutdated(changedHash))

        // JSON map roundtrip preserves both keys separately without touching source note.
        val encoded = StudioPresetOutput.mapToJson(
            mapOf(structured.key to structured, meeting.key to meeting)
        )
        val decoded = StudioPresetOutput.mapFromJson(encoded)
        assertEquals(2, decoded.size)
        assertEquals(structured.markdown, decoded["studio.structured"]?.markdown)
        assertEquals(meeting.sourceHash, decoded["studio.meeting"]?.sourceHash)
    }

    // -------------------------------------------------------------------------
    // G4: 500+ Stroke Perf Floor Check (<16ms budget)
    // -------------------------------------------------------------------------

    @Test
    fun fiveHundredPlusStrokesWithGhostsTapeSmudgeAndLaserStayUnder16ms() {
        val strokes = List(550) { idx ->
            val y = (idx % 50) * 0.018f + 0.05f
            val x = (idx / 50) * 0.07f + 0.05f
            SharedStroke(
                id = "s_$idx",
                colorArgb = 0xFFFFFFFFL,
                thickness = 3f,
                points = listOf(
                    NormalizedPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)),
                    NormalizedPoint((x + 0.03f).coerceIn(0f, 1f), (y + 0.01f).coerceIn(0f, 1f))
                )
            )
        }
        val tapes = listOf(TapeMaskObject("t0", 0.1f, 0.1f, 0.4f, 0.2f))
        val ghosts = List(12) { i ->
            GhostOverlayCluster(
                clusterId = i.toLong(),
                pageId = (i + 10).toLong(),
                topicId = 1,
                bounds = SpatialBounds(0, 500_000, 0, 500_000),
                strokes = listOf(SpatialStrokeBatch(i.toLong(), listOf(SpatialPoint(0.1f, 0.1f), SpatialPoint(0.2f, 0.2f)))),
                colorHintArgb = 0xFF64748B.toInt()
            )
        }
        val trail = List(40) { i ->
            LaserTrailSample("l_$i", i * 0.02f, 0.5f, createdAtMs = 1000L + i * 10L, variant = LaserVariant.RAINBOW)
        }

        // Warmup
        SmudgeEngine.computeDisplacements(strokes, 0.2f, 0.2f, 0.01f, 0.01f)
        GhostOverlayRenderMath.filterVisibleClusters(ghosts, SpatialBounds(0, 600_000, 0, 600_000))
        LaserFadeEngine.pruneExpired(trail, 1500L)
        TapeEngine.isPointMasked(tapes, 0.2f, 0.15f)

        val startNs = System.nanoTime()
        val offsets = SmudgeEngine.computeDisplacements(strokes, 0.2f, 0.2f, 0.01f, 0.01f)
        val visibleGhosts = GhostOverlayRenderMath.filterVisibleClusters(ghosts, SpatialBounds(0, 600_000, 0, 600_000))
        val liveTrail = LaserFadeEngine.pruneExpired(trail, 1500L)
        val masked = TapeEngine.isPointMasked(tapes, 0.2f, 0.15f)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

        assertTrue(masked)
        assertTrue(visibleGhosts.isNotEmpty())
        assertTrue(liveTrail.isNotEmpty())
        assertNotNull(offsets)
        assertTrue("Perf floor exceeded: ${elapsedMs}ms > 16ms", elapsedMs < 16.0)
    }
}
