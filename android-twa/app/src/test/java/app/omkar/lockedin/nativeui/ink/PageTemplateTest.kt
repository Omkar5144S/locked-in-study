package app.omkar.lockedin.nativeui.ink

import app.omkar.lockedin.nativeui.ui.rooms.NotePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTemplateTest {
    @Test
    fun eachTemplateProducesDistinctDrawCommands() {
        val w = 400f
        val h = 600f
        val byTemplate = PageTemplate.entries.associateWith {
            PageTemplateGeometry.computeCommands(it, w, h, density = 1f)
        }
        assertTrue(byTemplate[PageTemplate.BLANK]!!.isEmpty())
        assertTrue(byTemplate[PageTemplate.RULED]!!.all { it is TemplateDrawCommand.Line })
        assertTrue(byTemplate[PageTemplate.DOT_GRID]!!.all { it is TemplateDrawCommand.Dot })

        val signatures = byTemplate.mapValues { (_, cmds) -> cmds.toString() }
        assertEquals(PageTemplate.entries.size, signatures.values.toSet().size)
    }

    @Test
    fun cornellContainsCueAndSummaryAccentLines() {
        val cmds = PageTemplateGeometry.computeCommands(PageTemplate.CORNELL, 400f, 800f, density = 1f)
        val accents = cmds.filterIsInstance<TemplateDrawCommand.Line>().filter { it.isAccent }
        assertEquals(2, accents.size)
        val cue = accents.first { it.x1 == it.x2 }
        val summary = accents.first { it.y1 == it.y2 }
        assertEquals(100f, cue.x1, 0.5f) // 25% of 400
        assertEquals(680f, summary.y1, 0.5f) // 85% of 800
    }

    @Test
    fun templateRoundTripsAndDefaultsToBlank() {
        assertEquals(PageTemplate.BLANK, PageTemplate.fromStorageName(null))
        assertEquals(PageTemplate.BLANK, PageTemplate.fromStorageName(""))
        assertEquals(PageTemplate.BLANK, PageTemplate.fromStorageName("UNKNOWN"))
        assertEquals(PageTemplate.CORNELL, PageTemplate.fromStorageName("CORNELL"))
        val defaultPage = NotePage()
        assertEquals("BLANK", defaultPage.template)
        val customPage = defaultPage.copy(template = PageTemplate.DOT_GRID.name)
        assertNotEquals(defaultPage.template, customPage.template)
        assertEquals(PageTemplate.DOT_GRID, PageTemplate.fromStorageName(customPage.template))
    }
}
