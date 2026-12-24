package app.omkar.lockedin.nativeui.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SenseiConnectionTest {

    @Test
    fun plainConnectionErrorHasNoRawCodesOrJargon() {
        val msg = AiRestClient.PLAIN_CONNECTION_ERROR
        assertFalse(msg.contains("404"))
        assertFalse(msg.contains("token", ignoreCase = true))
        assertFalse(msg.contains("API key", ignoreCase = true))
        assertTrue(msg.contains("couldn't reach", ignoreCase = true))
    }

    @Test
    fun tierUserLabelsAvoidInternalJargon() {
        assertFalse(ModelTier.CHEAP.userLabel.equals("CHEAP", ignoreCase = true))
        assertFalse(ModelTier.CAPABLE.userLabel.equals("CAPABLE", ignoreCase = true))
        assertTrue(ModelTier.EFFICIENT.userLabel.isNotBlank())
        assertTrue(ModelTier.FAST.userLabel.isNotBlank())
    }
}
