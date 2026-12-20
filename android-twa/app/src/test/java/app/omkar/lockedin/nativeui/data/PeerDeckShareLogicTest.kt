package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PeerDeckShareLogicTest {
    @Test
    fun serializeDeserializeRoundTrip() {
        val deck = PeerDeckShareLogic.SharedDeck(
            id = "d_kinematics",
            title = "Kinematics Core",
            subject = "Physics",
            cards = listOf(
                PeerDeckShareLogic.SharedCard("v = ?", "u + at", "Physics"),
                PeerDeckShareLogic.SharedCard("s = ?", "ut + 1/2 at^2", "Physics")
            )
        )
        val json = PeerDeckShareLogic.serialize(deck)
        val restored = PeerDeckShareLogic.deserialize(json)
        assertNotNull(restored)
        assertEquals("Kinematics Core", restored!!.title)
        assertEquals(2, restored.cards.size)
        assertEquals("u + at", restored.cards[0].back)
    }
}
