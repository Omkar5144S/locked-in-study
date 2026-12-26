package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrossLinkDeepLinkTest {

    @Test
    fun resolveCrossLinkEntityId_extractsEntityIdsForCrossLinksOnly() {
        val cp = ExtraBlock.CheckpointBlock(checkpointId = "cp_42", label = "Torque", timestampSec = 125)
        val pyq = ExtraBlock.PyqBlock(pyqId = "pyq_108", label = "Rotational")
        val err = ExtraBlock.ErrorTagBlock(errorTagId = "err_7", label = "Sign slip")
        val ret = ExtraBlock.RetroBlock(retroId = "ret_9", label = "Distracted")
        val txt = ExtraBlock.TextBlock(content = "Plain note")
        val img = ExtraBlock.ImageBlock(uri = "/tmp/img.webp")
        val frm = ExtraBlock.FormulaBlock(latex = "F = ma")

        assertEquals("cp_42", ExtraBlock.resolveCrossLinkEntityId(cp))
        assertEquals("pyq_108", ExtraBlock.resolveCrossLinkEntityId(pyq))
        assertEquals("err_7", ExtraBlock.resolveCrossLinkEntityId(err))
        assertEquals("ret_9", ExtraBlock.resolveCrossLinkEntityId(ret))
        assertNull(ExtraBlock.resolveCrossLinkEntityId(txt))
        assertNull(ExtraBlock.resolveCrossLinkEntityId(img))
        assertNull(ExtraBlock.resolveCrossLinkEntityId(frm))
    }

    @Test
    fun navigationCallback_deliversEntityIdToTargetTab() {
        var receivedRoute: String? = null
        var receivedLabel: String? = null
        var receivedPyqEntityId: String? = null
        var receivedInsightEntityId: String? = null
        var receivedFocusEntityId: String? = null

        val onNavigateRoute: (String, String?, String?) -> Unit = { route, label, entityId ->
            receivedRoute = route
            receivedLabel = label
            when (route) {
                "study" -> receivedPyqEntityId = entityId
                "insights" -> receivedInsightEntityId = entityId
                "focus" -> receivedFocusEntityId = entityId
            }
        }

        val pyq = ExtraBlock.PyqBlock(pyqId = "pyq_2024_01", label = "COM")
        onNavigateRoute(
            ExtraBlock.resolveCrossLinkRoute(pyq)!!,
            ExtraBlock.resolveCrossLinkLabel(pyq),
            ExtraBlock.resolveCrossLinkEntityId(pyq)
        )
        assertEquals("study", receivedRoute)
        assertEquals("PYQ — COM", receivedLabel)
        assertEquals("pyq_2024_01", receivedPyqEntityId)

        val cp = ExtraBlock.CheckpointBlock(checkpointId = "cp_99", label = "Impulse", timestampSec = 60)
        onNavigateRoute(
            ExtraBlock.resolveCrossLinkRoute(cp)!!,
            ExtraBlock.resolveCrossLinkLabel(cp),
            ExtraBlock.resolveCrossLinkEntityId(cp)
        )
        assertEquals("cp_99", receivedInsightEntityId)

        val retro = ExtraBlock.RetroBlock(retroId = "sess_77", label = "Great focus")
        onNavigateRoute(
            ExtraBlock.resolveCrossLinkRoute(retro)!!,
            ExtraBlock.resolveCrossLinkLabel(retro),
            ExtraBlock.resolveCrossLinkEntityId(retro)
        )
        assertEquals("sess_77", receivedFocusEntityId)
    }
}
