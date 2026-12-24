package app.omkar.lockedin

import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCheckInitTest {

    @Test
    fun debugBuildSelectsDebugAppCheckProviderFactory() {
        val factory = AppCheckInitializer.selectFactory(isDebug = true)
        assertTrue(factory is DebugAppCheckProviderFactory)
    }

    @Test
    fun releaseBuildSelectsPlayIntegrityAppCheckProviderFactory() {
        val factory = AppCheckInitializer.selectFactory(isDebug = false)
        assertTrue(factory is PlayIntegrityAppCheckProviderFactory)
    }
}
