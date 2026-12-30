package app.omkar.lockedin.nativeui.syllabus

import app.omkar.lockedin.data.db.StrokeGroupDao
import app.omkar.lockedin.data.db.StrokeGroupEntity
import app.omkar.lockedin.data.db.StrokeGroupSyllabusXrefEntity
import app.omkar.lockedin.data.db.XrefSignalSource
import app.omkar.lockedin.nativeui.ui.rooms.NormalizedPoint
import app.omkar.lockedin.nativeui.ui.rooms.SharedStroke
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.5.43 G3 & G4 pure-JVM unit tests:
 * - Tier 2 OCR trigger logic (page flip, notebook close, dirty queue flush).
 * - Graceful degradation when Play services / ML Kit Digital Ink are mocked as missing.
 * - Tier 3 Aho-Corasick automaton construction, multi-pattern O(N+M) matching, word boundaries.
 * - End-to-end `stroke_group_syllabus_xref` population and `indexState` transitions (`0 -> 1` / `0 -> 2`).
 */
class LivingSyllabusTier23Test {

    private class InMemoryStrokeGroupDao : StrokeGroupDao {
        val groups = LinkedHashMap<String, StrokeGroupEntity>()
        val xrefs = LinkedHashMap<Pair<String, String>, StrokeGroupSyllabusXrefEntity>()

        override suspend fun upsertGroup(group: StrokeGroupEntity) {
            groups[group.id] = group
        }

        override suspend fun upsertGroups(groups: List<StrokeGroupEntity>) {
            for (g in groups) this.groups[g.id] = g
        }

        override suspend fun getGroupsForPage(pageId: String): List<StrokeGroupEntity> =
            groups.values.filter { it.pageId == pageId }

        override suspend fun getGroupsForPageByState(pageId: String, indexState: Int): List<StrokeGroupEntity> =
            groups.values.filter { it.pageId == pageId && it.indexState == indexState }

        override suspend fun getDirtyGroups(limit: Int): List<StrokeGroupEntity> =
            groups.values.filter { it.indexState == StrokeGroupIndexState.DIRTY }.take(limit)

        override suspend fun updateShapeTag(groupId: String, shapeTag: String?, indexState: Int, updatedAtMs: Long) {
            groups[groupId]?.let {
                groups[groupId] = it.copy(detectedShapeTag = shapeTag, indexState = indexState, updatedAtMs = updatedAtMs)
            }
        }

        override suspend fun updateRecognizedTextAndState(
            groupId: String,
            recognizedText: String?,
            indexState: Int,
            updatedAtMs: Long
        ) {
            groups[groupId]?.let {
                groups[groupId] = it.copy(recognizedText = recognizedText, indexState = indexState, updatedAtMs = updatedAtMs)
            }
        }

        override suspend fun updateIndexState(groupId: String, indexState: Int, updatedAtMs: Long) {
            groups[groupId]?.let {
                groups[groupId] = it.copy(indexState = indexState, updatedAtMs = updatedAtMs)
            }
        }

        override suspend fun deleteGroupsForPage(pageId: String) {
            groups.entries.removeIf { it.value.pageId == pageId }
        }

        override suspend fun upsertXref(xref: StrokeGroupSyllabusXrefEntity) {
            xrefs[xref.strokeGroupId to xref.nodeId] = xref
        }

        override suspend fun upsertXrefs(xrefs: List<StrokeGroupSyllabusXrefEntity>) {
            for (x in xrefs) upsertXref(x)
        }

        override suspend fun getXrefsForNode(nodeId: String): List<StrokeGroupSyllabusXrefEntity> =
            xrefs.values.filter { it.nodeId == nodeId }

        override suspend fun getXrefsForGroup(groupId: String): List<StrokeGroupSyllabusXrefEntity> =
            xrefs.values.filter { it.strokeGroupId == groupId }

        override suspend fun deleteXrefsForGroup(groupId: String) {
            xrefs.entries.removeIf { it.key.first == groupId }
        }

        override suspend fun getXrefsForGroups(groupIds: List<String>): List<StrokeGroupSyllabusXrefEntity> {
            val set = groupIds.toSet()
            return xrefs.values.filter { it.strokeGroupId in set }
        }

        override suspend fun deleteXrefsForGroups(groupIds: List<String>) {
            val set = groupIds.toSet()
            xrefs.entries.removeIf { it.key.first in set }
        }
    }

    private fun resolveSyllabusAsset(): File = listOf(
        File("../../data/syllabus-tree.json"),
        File("data/syllabus-tree.json")
    ).first { it.exists() }

    private fun sampleStroke(id: String, y: Float = 0.2f): SharedStroke = SharedStroke(
        id = id,
        points = listOf(NormalizedPoint(0.2f, y), NormalizedPoint(0.4f, y + 0.01f), NormalizedPoint(0.6f, y)),
        colorArgb = 0xFF111827L,
        thickness = 3f
    )

    @Test
    fun ahoCorasickMatchesMultiplePatternsWithWordBoundariesAndBundledSyllabus() {
        // 1. Overlapping / suffix / word-boundary check
        val ac = AhoCorasickAutomaton()
        ac.addPattern("kirchhoff", PatternTarget("phy.current", "kirchhoff", 0.85f))
        ac.addPattern("wheatstone", PatternTarget("phy.current", "wheatstone", 0.85f))
        ac.addPattern("ion", PatternTarget("chem.ions", "ion", 0.80f))
        ac.addPattern("laws of motion", PatternTarget("phy.nlm", "laws of motion", 0.82f))
        ac.addPattern("motion", PatternTarget("phy.kinematics", "motion", 0.75f))
        ac.build()

        val hits = ac.matchAll("Applying Kirchhoff law on Wheatstone bridge & Laws of Motion!", requireWordBoundary = true)
        val hitNodes = hits.map { it.target.nodeId }.toSet()
        assertTrue("Expected Kirchhoff/Wheatstone match", "phy.current" in hitNodes)
        assertTrue("Expected Laws of Motion match", "phy.nlm" in hitNodes)
        assertTrue("Expected overlapping suffix 'motion' match", "phy.kinematics" in hitNodes)
        assertFalse("Must NOT match substring 'ion' inside 'motion'", "chem.ions" in hitNodes)

        // 2. Bundled official NTA JEE Main + NMC NEET UG tree
        val tree = SyllabusTreeLoader.loadFromFile(resolveSyllabusAsset())
        val matcher = SyllabusTreeLoader.buildMatcher(tree)
        assertTrue("Automaton must index >200 patterns", matcher.automaton.patternCount > 200)

        val physicsMatches = matcher.match(
            recognizedText = "Free body diagram with pulley tension and friction from Newton Laws of Motion",
            detectedShapeTag = "PULLEY_CIRCLE"
        )
        assertTrue(physicsMatches.any { it.nodeId.contains("laws_of_motion") && it.signalSource == XrefSignalSource.AHO_EXACT })

        val bioMatches = matcher.match(
            recognizedText = "Calvin cycle and photosynthesis inside chloroplast",
            detectedShapeTag = null
        )
        assertTrue("Expected NEET biology match", bioMatches.any { it.nodeId.startsWith("neet_ug.") })

        val shapeOnly = matcher.match(recognizedText = null, detectedShapeTag = "BENZENE_RING")
        assertTrue("Expected shape-only match", shapeOnly.isNotEmpty())
        assertTrue(shapeOnly.all { it.signalSource == XrefSignalSource.QDOLLAR_SHAPE })
    }

    @Test
    fun tier2ProcessesDirtyQueueLineByLineAndPopulatesXrefs() = runBlocking {
        val dao = InMemoryStrokeGroupDao()
        val tree = SyllabusTreeLoader.loadFromFile(resolveSyllabusAsset())
        val matcher = SyllabusTreeLoader.buildMatcher(tree)

        val s1 = sampleStroke("s1", 0.2f)
        val s2 = sampleStroke("s2", 0.4f)
        val s3 = sampleStroke("s3", 0.6f)
        dao.upsertGroups(
            listOf(
                StrokeGroupEntity("sg_line_1", "p1", "nb1", "TEXT_LINE", 0.1f, 0.18f, 0.7f, 0.24f, "s1", 0, null, 100L),
                StrokeGroupEntity("sg_line_2", "p1", "nb1", "TEXT_LINE", 0.1f, 0.38f, 0.7f, 0.44f, "s2", 0, null, 101L),
                StrokeGroupEntity("sg_diag_1", "p1", "nb1", "DIAGRAM", 0.2f, 0.50f, 0.6f, 0.80f, "s3", 0, "RESISTOR_ZIGZAG", 102L)
            )
        )

        var linesProcessed = 0
        val engine = MlKitHandwritingOcrEngine(
            availabilityCheck = { true },
            recognizeOverride = { strokes, _, _ ->
                linesProcessed++
                when (strokes.firstOrNull()?.id) {
                    "s1" -> OcrResult.Success("Kirchhoff voltage law Wheatstone bridge", 0.90f)
                    "s2" -> OcrResult.Success("random shopping list", 0.70f)
                    else -> OcrResult.Skipped("unknown")
                }
            }
        )

        val indexer = LivingSyllabusIndexer(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            strokeGroupDaoProvider = { dao },
            computeDispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
            ocrEngine = engine,
            conceptMatcherProvider = { matcher }
        )

        val report = indexer.flushDirtyQueue(mapOf("p1" to listOf(s1, s2, s3)))
        assertEquals(3, report.processed)
        assertEquals(2, linesProcessed) // Only TEXT_LINE groups invoke Tier 2 OCR, one line at a time.
        assertEquals(2, report.ocrSuccess)
        assertEquals(0, report.ocrSkippedUnavailable)
        assertTrue("Expected xrefs written for OCR + shape groups", report.xrefsWritten > 0)

        val line1 = dao.groups["sg_line_1"]!!
        assertEquals("Kirchhoff voltage law Wheatstone bridge", line1.recognizedText)
        assertEquals(StrokeGroupIndexState.INDEXED, line1.indexState)
        assertTrue(dao.getXrefsForGroup("sg_line_1").any { it.signalSource == XrefSignalSource.AHO_EXACT })

        val diag1 = dao.groups["sg_diag_1"]!!
        assertEquals(StrokeGroupIndexState.INDEXED, diag1.indexState)
        assertTrue(dao.getXrefsForGroup("sg_diag_1").any { it.signalSource == XrefSignalSource.QDOLLAR_SHAPE })
    }

    @Test
    fun tier2DegradesGracefullyWhenPlayServicesMissingWithoutCrashing() = runBlocking {
        val dao = InMemoryStrokeGroupDao()
        val tree = SyllabusTreeLoader.loadFromFile(resolveSyllabusAsset())
        val matcher = SyllabusTreeLoader.buildMatcher(tree)

        val sText = sampleStroke("st1", 0.2f)
        val sDiag = sampleStroke("sd1", 0.5f)
        dao.upsertGroups(
            listOf(
                StrokeGroupEntity("sg_text_no_gms", "p2", "nb1", "TEXT_LINE", 0.1f, 0.18f, 0.6f, 0.24f, "st1", 0, null, 200L),
                StrokeGroupEntity("sg_diag_no_gms", "p2", "nb1", "DIAGRAM", 0.1f, 0.45f, 0.6f, 0.75f, "sd1", 0, "PULLEY_CIRCLE", 201L)
            )
        )

        val warnings = ArrayList<String>()
        val unavailableEngine = MlKitHandwritingOcrEngine(
            availabilityCheck = { false }, // Mock missing Google Play services
            warningLogger = { warnings.add(it) }
        )

        val indexer = LivingSyllabusIndexer(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            strokeGroupDaoProvider = { dao },
            computeDispatcher = Dispatchers.Unconfined,
            ioDispatcher = Dispatchers.Unconfined,
            ocrEngine = unavailableEngine,
            conceptMatcherProvider = { matcher }
        )

        val report = indexer.processDirtyGroupsForPage("p2", mapOf("st1" to sText, "sd1" to sDiag))
        assertEquals(2, report.processed)
        assertEquals(0, report.ocrSuccess)
        assertEquals(1, report.ocrSkippedUnavailable)
        assertTrue("Expected warning logged when Play services unavailable", warnings.isNotEmpty())

        // TEXT_LINE with no OCR and no Tier 1 shape becomes SKIPPED (2) without crashing.
        assertEquals(StrokeGroupIndexState.SKIPPED, dao.groups["sg_text_no_gms"]!!.indexState)
        // DIAGRAM falls back cleanly to Tier 1 $Q shape heuristic -> INDEXED (1) with QDOLLAR_SHAPE xref.
        assertEquals(StrokeGroupIndexState.INDEXED, dao.groups["sg_diag_no_gms"]!!.indexState)
        assertTrue(dao.getXrefsForGroup("sg_diag_no_gms").any { it.signalSource == XrefSignalSource.QDOLLAR_SHAPE })
    }
}
