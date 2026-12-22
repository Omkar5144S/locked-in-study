package app.omkar.lockedin.nativeui.ui.theme

import app.omkar.lockedin.nativeui.ai.SenseiRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceModeAndRouterTest {

    @Test
    fun performanceModeAutoDetectsLowRam() {
        assertTrue(PerformanceMode.shouldReduceEffects(PerformanceMode.AUTO, isLowRam = true))
        assertFalse(PerformanceMode.shouldReduceEffects(PerformanceMode.AUTO, isLowRam = false))
        assertFalse(PerformanceMode.shouldReduceEffects(PerformanceMode.FULL, isLowRam = true))
        assertTrue(PerformanceMode.shouldReduceEffects(PerformanceMode.REDUCED, isLowRam = false))
        assertEquals(4, PerformanceMode.effectiveStaggerCap(PerformanceMode.AUTO, isLowRam = true))
        assertEquals(8, PerformanceMode.effectiveStaggerCap(PerformanceMode.AUTO, isLowRam = false))
    }

    @Test
    fun senseiRouterRoutesByokProxyAndOffline() {
        assertEquals(
            SenseiRouter.Route.BYOK_STREAMING,
            SenseiRouter.selectRoute(hasByokKey = true, isSignedIn = false, isOnline = true)
        )
        assertEquals(
            SenseiRouter.Route.FREE_PROXY,
            SenseiRouter.selectRoute(hasByokKey = false, isSignedIn = true, isOnline = true)
        )
        assertEquals(
            SenseiRouter.Route.OFFLINE_FALLBACK,
            SenseiRouter.selectRoute(hasByokKey = false, isSignedIn = false, isOnline = true)
        )
        assertEquals(
            SenseiRouter.Route.OFFLINE_FALLBACK,
            SenseiRouter.selectRoute(hasByokKey = true, isSignedIn = true, isOnline = false)
        )
    }
}
