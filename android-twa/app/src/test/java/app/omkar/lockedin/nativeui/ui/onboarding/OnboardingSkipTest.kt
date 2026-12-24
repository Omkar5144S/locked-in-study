package app.omkar.lockedin.nativeui.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemorySkipBackend : OnboardingFlagBackend {
    private val map = mutableMapOf<String, Boolean>()
    override fun getBoolean(key: String, default: Boolean): Boolean = map[key] ?: default
    override fun putBoolean(key: String, value: Boolean) {
        map[key] = value
    }
}

class OnboardingSkipTest {

    @Test
    fun skipEverySlide_completesOnboarding() {
        val store = OnboardingFlagStore(InMemorySkipBackend())
        val controller = OnboardingController(store)

        repeat(4) {
            controller.skipCurrent()
        }
        assertTrue(controller.skipCurrent())
        assertTrue(store.isCompleted())
        assertEquals(5, controller.state.skippedSlides.size)
    }

    @Test
    fun skipAll_immediatelyMarksCompleted() {
        val store = OnboardingFlagStore(InMemorySkipBackend())
        val controller = OnboardingController(store)
        controller.skipAll()
        assertTrue(store.isCompleted())
        assertTrue(controller.state.completed)
    }
}
