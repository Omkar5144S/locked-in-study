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

    @Test
    fun resolveCrossLinkCallback_invokesWithExpectedRouteLabelAndEntityId() {
        val invoked = mutableListOf<Triple<String, String?, String?>>()
        val onNavigateRoute: (String, String?, String?) -> Unit = { route, label, entityId ->
            invoked.add(Triple(route, label, entityId))
        }
        val cp = ExtraBlock.CheckpointBlock(checkpointId = "c1", label = "Angular momentum", timestampSec = 4360)
        val route = ExtraBlock.resolveCrossLinkRoute(cp)
        val label = ExtraBlock.resolveCrossLinkLabel(cp)
        val entityId = ExtraBlock.resolveCrossLinkEntityId(cp)
        if (route != null) {
            onNavigateRoute(route, label, entityId)
        }
        assertEquals(1, invoked.size)
        assertEquals("insights", invoked[0].first)
        assertEquals("checkpoint 1:12:40 — Angular momentum", invoked[0].second)
        assertEquals("c1", invoked[0].third)
    }
}
