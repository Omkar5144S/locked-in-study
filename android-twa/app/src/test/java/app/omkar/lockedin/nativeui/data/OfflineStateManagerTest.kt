package app.omkar.lockedin.nativeui.data

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineStateManagerTest {
    @After
    fun tearDown() {
        OfflineStateManager.setOfflineForTest(false)
    }

    @Test
    fun offlineStatePropagatesViaStateFlow() {
        OfflineStateManager.setOfflineForTest(false)
        assertFalse(OfflineStateManager.isOffline.value)
        OfflineStateManager.setOfflineForTest(true)
        assertTrue(OfflineStateManager.isOffline.value)
    }
}
