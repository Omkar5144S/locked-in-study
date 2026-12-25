package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrossLinkNavTest {

    @Test
    fun resolveCrossLinkRoute_mapsEveryBlockType() {
        val cp = ExtraBlock.CheckpointBlock(checkpointId = "c1", label = "CP")
        val pyq = ExtraBlock.PyqBlock(pyqId = "p1", label = "PYQ")
        val err = ExtraBlock.ErrorTagBlock(errorTagId = "e1", label = "ERR")
        val ret = ExtraBlock.RetroBlock(retroId = "r1", label = "RET")
        val txt = ExtraBlock.TextBlock(content = "hello")

        assertEquals("insights", ExtraBlock.resolveCrossLinkRoute(cp))
        assertEquals("study", ExtraBlock.resolveCrossLinkRoute(pyq))
        assertEquals("study", ExtraBlock.resolveCrossLinkRoute(err))
        assertEquals("focus", ExtraBlock.resolveCrossLinkRoute(ret))
        assertNull(ExtraBlock.resolveCrossLinkRoute(txt))
    }
}
