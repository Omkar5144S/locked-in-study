package app.omkar.lockedin.nativeui.ui.stem

import app.omkar.lockedin.nativeui.ai.AiErrorFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StemAssetsAndWidgetsTest {

    @Test
    fun all80SvgDiagramsParseAsValidXml() {
        val candidates = listOf(
            File("src/main/assets/diagrams"),
            File("android-twa/app/src/main/assets/diagrams")
        )
        val root = candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate diagrams asset folder")
        val svgs = root.walkTopDown().filter { it.isFile && it.extension == "svg" }.sortedBy { it.path }.toList()
        assertEquals(80, svgs.size)
        val factory = DocumentBuilderFactory.newInstance()
        for (file in svgs) {
            val builder = factory.newDocumentBuilder()
            builder.parse(file)
        }
    }

    @Test
    fun latexWebViewPoolCapsAtThreeAndReleasesToZero() {
        LatexWebViewPool.clearForTest()
        assertTrue(LatexWebViewPool.tryAcquire(1))
        assertTrue(LatexWebViewPool.tryAcquire(2))
        assertTrue(LatexWebViewPool.tryAcquire(3))
        assertFalse(LatexWebViewPool.tryAcquire(4))
        assertFalse(LatexWebViewPool.tryAcquire(5))
        assertEquals(3, LatexWebViewPool.activeCount())

        var destroyed = 0
        LatexWebViewPool.release(1) { destroyed++ }
        LatexWebViewPool.release(2) { destroyed++ }
        LatexWebViewPool.release(3) { destroyed++ }
        assertEquals(3, destroyed)
        assertEquals(0, LatexWebViewPool.activeCount())
    }

    @Test
    fun moleculeCatalogContainsPubChemCidsAndDetectsMentions() {
        val hits = MoleculeCatalog.detectMentions("React benzene with glucose in water.")
        assertTrue(hits.any { it.slug == "benzene" && it.pubChemCid == 241 })
        assertTrue(hits.any { it.slug == "glucose" && it.pubChemCid == 5793 })
        assertTrue(hits.any { it.slug == "water" && it.pubChemCid == 962 })
    }

    @Test
    fun aiErrorFormatterCoversHttp401_403_404_429() {
        assertTrue(AiErrorFormatter.formatHttpError(401, "").isNotBlank())
        assertTrue(AiErrorFormatter.formatHttpError(403, "").isNotBlank())
        assertTrue(AiErrorFormatter.formatHttpError(404, "").isNotBlank())
        assertTrue(AiErrorFormatter.formatHttpError(429, "").isNotBlank())
    }
}
