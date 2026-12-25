package app.omkar.lockedin.nativeui.ink

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaskLongPressMenuTest {

    @Test
    fun availableActions_emptyWhenNoMasks_fullMenuWhenMasked() {
        assertTrue(MaskMenuLogic.availableActions(emptyList()).isEmpty())

        val actions = MaskMenuLogic.availableActions(listOf(ExtraBlock.MaskRange(0, 4)))
        assertEquals(
            listOf(
                MaskMenuLogic.Action.UNMASK,
                MaskMenuLogic.Action.EDIT,
                MaskMenuLogic.Action.OPEN_CARD
            ),
            actions
        )
    }
}
