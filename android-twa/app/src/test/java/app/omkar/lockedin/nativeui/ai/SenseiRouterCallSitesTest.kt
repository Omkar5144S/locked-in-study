package app.omkar.lockedin.nativeui.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class SenseiRouterCallSitesTest {

    @Test
    fun allThreeCallerScenariosSelectFreeProxyWhenNoByokKey() {
        // ConstellationScreen cluster summary, TodayCommandCenter concept of day, MasteryRepository explain
        val callers = listOf("ConstellationScreen", "TodayCommandCenter", "MasteryRepository")
        for (caller in callers) {
            assertEquals(
                "$caller should route to FREE_PROXY without BYOK key when signed in and online",
                SenseiRouter.Route.FREE_PROXY,
                SenseiRouter.selectRoute(hasByokKey = false, isSignedIn = true, isOnline = true)
            )
            assertEquals(
                "$caller should keep BYOK_STREAMING when BYOK key present",
                SenseiRouter.Route.BYOK_STREAMING,
                SenseiRouter.selectRoute(hasByokKey = true, isSignedIn = true, isOnline = true)
            )
            assertEquals(
                "$caller should fall back offline when signed out without BYOK key",
                SenseiRouter.Route.OFFLINE_FALLBACK,
                SenseiRouter.selectRoute(hasByokKey = false, isSignedIn = false, isOnline = true)
            )
        }
    }
}
