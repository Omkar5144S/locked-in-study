package app.omkar.lockedin.nativeui.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryOnboardingBackend : OnboardingFlagBackend {
    private val map = mutableMapOf<String, Boolean>()
    override fun getBoolean(key: String, default: Boolean): Boolean = map[key] ?: default
    override fun putBoolean(key: String, value: Boolean) {
        map[key] = value
    }
}

class OnboardingFlowTest {

    @Test
    fun fiveSlideFlow_persistsCompletionAndDecouplesExamFromLanguage() {
        val store = OnboardingFlagStore(InMemoryOnboardingBackend())
        val controller = OnboardingController(store)

        assertEquals(5, controller.slideCount)
        assertFalse(store.isCompleted())

        // Slide 1 -> 2
        assertFalse(controller.next())
        assertEquals(OnboardingSlide.PICK_EXAM, controller.currentSlide())
        controller.selectExam("NEET", "Dropper")

        // Slide 2 -> 3
        assertFalse(controller.next())
        assertEquals(OnboardingSlide.PICK_LANGUAGE, controller.currentSlide())
        controller.selectLanguage("en")
        assertEquals("NEET", controller.state.exam)
        assertEquals("Dropper", controller.state.classLevel)
        assertEquals("en", controller.state.language)

        // Slide 3 -> 4 -> 5 -> Done
        assertFalse(controller.next())
        assertFalse(controller.next())
        assertTrue(controller.next())
        assertTrue(store.isCompleted())
        assertTrue(controller.state.completed)

        assertTrue(OnboardingFlagStore.shouldShowFirstSessionHint(onboardingCompleted = true, totalSessions = 0))
        assertFalse(OnboardingFlagStore.shouldShowFirstSessionHint(onboardingCompleted = true, totalSessions = 1))
    }
}
