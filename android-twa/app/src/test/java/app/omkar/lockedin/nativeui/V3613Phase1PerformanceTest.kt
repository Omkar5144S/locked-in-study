package app.omkar.lockedin.nativeui

import app.omkar.lockedin.data.db.NodeWithDepthRow
import app.omkar.lockedin.nativeui.ink.HistoricalSampleBuffer
import app.omkar.lockedin.nativeui.ink.InkCanvasLayerPolicy
import app.omkar.lockedin.nativeui.ink.InkViewportState
import app.omkar.lockedin.nativeui.ui.notebook.HierarchyRowType
import app.omkar.lockedin.nativeui.ui.notebook.flattenVisibleHierarchyRows
import app.omkar.lockedin.nativeui.ui.theme.PerformanceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v3.6.13 Phase 1 (G1–G3): Pure JVM verification tests for 4-layer InkCanvasSurface hardening
 * and closure-table LazyColumn optimization.
 */
class V3613Phase1PerformanceTest {

    private fun resolveRepoFile(relativeFromRoot: String): File =
        listOf(
            File(relativeFromRoot),
            File("../$relativeFromRoot"),
            File("../../$relativeFromRoot")
        ).firstOrNull { it.exists() }
            ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    private fun stripComments(src: String): String =
        src.replace(Regex("""/\*[\s\S]*?\*/"""), "")
            .replace(Regex("""//.*"""), "")

    private fun extractBlockBody(src: String, openBraceIndex: Int): Pair<String, Int>? {
        if (openBraceIndex < 0 || openBraceIndex >= src.length || src[openBraceIndex] != '{') return null
        var depth = 0
        var i = openBraceIndex
        while (i < src.length) {
            when (src[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        return src.substring(openBraceIndex + 1, i) to i
                    }
                }
            }
            i++
        }
        return null
    }

    private fun stripNestedCallbackBlocks(outerBody: String, callbackNames: Set<String>): String {
        val out = StringBuilder()
        var i = 0
        while (i < outerBody.length) {
            val matched = callbackNames.firstOrNull { name ->
                outerBody.startsWith(name, i) &&
                    (i == 0 || !outerBody[i - 1].isLetterOrDigit()) &&
                    outerBody.drop(i + name.length).trimStart().startsWith("{")
            }
            if (matched != null) {
                val braceIdx = outerBody.indexOf('{', i + matched.length)
                val extracted = extractBlockBody(outerBody, braceIdx)
                if (extracted != null) {
                    i = extracted.second + 1
                    continue
                }
            }
            out.append(outerBody[i])
            i++
        }
        return out.toString()
    }

    @Test
    fun `InkCanvasSurface has 4 isolated layers`() {
        val src = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt").readText()
        assertTrue("Missing Layer 1 comment", src.contains("// Layer 1:"))
        assertTrue("Missing Layer 2 comment", src.contains("// Layer 2:"))
        assertTrue("Missing Layer 3 comment", src.contains("// Layer 3:"))
        assertTrue("Missing Layer 4 comment", src.contains("// Layer 4:"))

        val code = stripComments(src)
        assertTrue("Layer 1 must build BitmapShader inside drawWithCache", code.contains("DotGridTileCache.buildShader"))
        assertTrue("Layer 1 must shift shader matrix via setLocalMatrix", code.contains("setLocalMatrix"))
        assertTrue("Layer 2 must use ImageBitmap", code.contains("ImageBitmap"))
        assertTrue("Layer 3 must extract change.historical", code.contains("change.historical"))
        assertTrue("Layer 3 must render via sibling drawBehind", code.contains(".drawBehind {"))
        assertTrue("Layer 4 must use graphicsLayer", code.contains(".graphicsLayer {"))
        assertFalse("Must forbid RenderEffect.createBlurEffect", code.contains("RenderEffect.createBlurEffect"))

        assertTrue("InkViewportState must use mutableFloatStateOf", code.contains("mutableFloatStateOf"))
        assertTrue("InkViewportState must use mutableIntStateOf", code.contains("mutableIntStateOf"))

        val viewport = InkViewportState(initialPanX = 12f, initialPanY = -4f, initialScale = 1.5f)
        viewport.updateTransform(30f, 40f, 2.0f)
        viewport.bumpActiveStrokeRevision()
        assertEquals(30f, viewport.panX, 0.001f)
        assertEquals(40f, viewport.panY, 0.001f)
        assertEquals(2.0f, viewport.scale, 0.001f)
        assertEquals(1, viewport.activeStrokeRevision)
    }

    @Test
    fun `No state read in outer drawWithCache`() {
        val src = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt").readText()
        val code = stripComments(src)
        val regex = Regex("""\bdrawWithCache\s*\{""")
        val forbidden = listOf(
            "panX",
            "panY",
            "scale",
            "activeStrokeRevision",
            "panOffsetX",
            "panOffsetY",
            "zoomScale",
            "committedVersion"
        )
        var blockCount = 0
        regex.findAll(code).forEach { match ->
            blockCount++
            val openBrace = code.indexOf('{', match.range.first)
            val extracted = extractBlockBody(code, openBrace)
                ?: error("Unbalanced drawWithCache block at offset ${match.range.first}")
            val outerOnly = stripNestedCallbackBlocks(
                extracted.first,
                setOf("onDrawBehind", "onDrawWithContent")
            )
            forbidden.forEach { stateName ->
                val hit = Regex("""\b$stateName\b""").containsMatchIn(outerOnly)
                assertFalse(
                    "Fast-changing state '$stateName' must not be read inside outer drawWithCache builder: $outerOnly",
                    hit
                )
            }
        }
        assertTrue("Expected at least 2 drawWithCache blocks (Layer 1 + Layer 2), found $blockCount", blockCount >= 2)
    }

    @Test
    fun `DPR cap logic present`() {
        val src = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/PerformanceMode.kt").readText()
        assertTrue("Missing 6 GB threshold", src.contains("6L * 1024L * 1024L * 1024L"))
        assertTrue("Missing 2.0f DPR cap", src.contains("MAX_LOW_RAM_CANVAS_DPR = 2.0f"))
        assertTrue("Missing effectiveCanvasDpr", src.contains("fun effectiveCanvasDpr("))

        val fourGb = 4L * 1024L * 1024L * 1024L
        val eightGb = 8L * 1024L * 1024L * 1024L
        assertEquals(2.0f, PerformanceMode.effectiveCanvasDpr(3.0f, fourGb), 0.001f)
        assertEquals(1.75f, PerformanceMode.effectiveCanvasDpr(1.75f, fourGb), 0.001f)
        assertEquals(3.0f, PerformanceMode.effectiveCanvasDpr(3.0f, eightGb), 0.001f)

        assertEquals(1.0f, InkCanvasLayerPolicy.clampOverscanFactor(0.5f, fourGb), 0.001f)
        assertEquals(1.25f, InkCanvasLayerPolicy.clampOverscanFactor(2.0f, fourGb), 0.001f)
        assertEquals(1.5f, InkCanvasLayerPolicy.clampOverscanFactor(1.5f, eightGb), 0.001f)
    }

    @Test
    fun `LazyColumn uses key and contentType`() {
        val listSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/HierarchyBrowserList.kt").readText()
        val listCode = stripComments(listSrc)
        assertTrue("Must use LazyColumn", listCode.contains("LazyColumn("))
        assertTrue("Must specify key = { row -> row.nodeId }", listCode.contains("key = { row -> row.nodeId }"))
        assertTrue("Must specify contentType = { row -> row.rowType }", listCode.contains("contentType = { row -> row.rowType }"))
        assertTrue("Must memoize per-row callbacks with remember(row.nodeId)", listCode.contains("remember(row.nodeId)"))
        assertTrue("Must use Modifier.animateItem", listCode.contains("Modifier.animateItem("))
        assertTrue("Must use Spring.StiffnessMediumLow", listCode.contains("Spring.StiffnessMediumLow"))
        assertTrue("Must flatten visibleRows on Dispatchers.Default", listCode.contains("Dispatchers.Default"))
        assertFalse("Must not tune aggressive nestedPrefetchItemCount", listCode.contains("nestedPrefetchItemCount"))

        val daoSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/data/db/Daos.kt").readText()
        assertTrue("DAO must stream Flow<List<NodeWithDepthRow>>", daoSrc.contains("Flow<List<NodeWithDepthRow>>"))
        assertTrue("DAO must use INNER JOIN syllabus_closure", daoSrc.contains("INNER JOIN syllabus_closure"))
        assertFalse("DAO must not use WITH RECURSIVE", daoSrc.contains("WITH RECURSIVE", ignoreCase = true))

        val rows = listOf(
            NodeWithDepthRow("root", null, "EXAM", "JEE Main", 0, HierarchyRowType.FOLDER.name),
            NodeWithDepthRow("phy", "root", "SUBJECT", "Physics", 1, HierarchyRowType.FOLDER.name),
            NodeWithDepthRow("note1", "phy", "SUBTOPIC", "Kinematics", 2, HierarchyRowType.NOTE.name),
            NodeWithDepthRow("tag1", "root", "TAG_HEADER", "#high-yield", 1, HierarchyRowType.TAG_HEADER.name)
        )
        assertEquals(listOf("root"), flattenVisibleHierarchyRows(rows, emptySet()).map { it.nodeId })
        assertEquals(listOf("root", "tag1", "phy"), flattenVisibleHierarchyRows(rows, setOf("root")).map { it.nodeId })
        assertEquals(
            listOf("root", "tag1", "phy", "note1"),
            flattenVisibleHierarchyRows(rows, setOf("root", "phy")).map { it.nodeId }
        )
    }

    @Test
    fun `No @Immutable on large collections`() {
        val daoSrc = stripComments(resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/data/db/Daos.kt").readText())
        val nodeIdx = daoSrc.indexOf("data class NodeWithDepthRow")
        assertTrue("NodeWithDepthRow must exist", nodeIdx > 0)
        val nodeHeader = daoSrc.substring((nodeIdx - 120).coerceAtLeast(0), nodeIdx)
        assertFalse("NodeWithDepthRow must not have @Immutable", nodeHeader.contains("@Immutable"))
        assertFalse("NodeWithDepthRow must not have @Stable", nodeHeader.contains("@Stable"))

        val listSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/HierarchyBrowserList.kt").readText()
        val listCode = stripComments(listSrc)
        assertFalse("HierarchyBrowserList must not annotate models with @Immutable", listCode.contains("@Immutable"))
        assertFalse("HierarchyBrowserList must not annotate models with @Stable", listCode.contains("@Stable"))

        val orgSrc = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookOrganization.kt").readText()
        val orgCode = stripComments(orgSrc)
        assertFalse("NotebookOrganization must not annotate folder rows with @Immutable", orgCode.contains("@Immutable"))
        assertFalse("NotebookOrganization must not annotate folder rows with @Stable", orgCode.contains("@Stable"))
    }

    @Test
    fun `Flat FloatArray buffer for strokes`() {
        val src = resolveRepoFile("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ink/InkCanvasSurface.kt").readText()
        val code = stripComments(src)
        assertTrue("HistoricalSampleBuffer must use FloatArray", code.contains("FloatArray("))
        assertFalse("Must not allocate ArrayList<Offset> for strokes", code.contains("ArrayList<Offset>"))

        val buffer = HistoricalSampleBuffer(initialCapacity = 16)
        repeat(64) { i ->
            buffer.append(x = i * 1.5f, y = i * 2.5f, pressure = 0.6f, timeMs = i * 4L)
        }
        assertEquals(64, buffer.size)
        assertEquals(63 * 1.5f, buffer.xAt(63), 0.001f)
        buffer.clear()
        assertEquals(0, buffer.size)
    }
}
