package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConstellationEngineTest {

    @Test
    fun `empty inputs yield empty constellation graph`() {
        val graph = ConstellationEngine.buildGraph(emptyList(), emptyMap())
        assertTrue(graph.subjects.isEmpty())
        assertEquals(0, graph.totalChapters)
        assertEquals(0, graph.masteredChapters)
    }

    @Test
    fun `recency score decays linearly over 30 days`() {
        val now = 100L * 24L * 60L * 60L * 1000L
        assertEquals(1f, ConstellationEngine.computeRecencyScore(now, now), 0.001f)
        val fifteenDaysAgo = now - (15L * 24L * 60L * 60L * 1000L)
        assertEquals(0.5f, ConstellationEngine.computeRecencyScore(fifteenDaysAgo, now), 0.01f)
        val fortyDaysAgo = now - (40L * 24L * 60L * 60L * 1000L)
        assertEquals(0f, ConstellationEngine.computeRecencyScore(fortyDaysAgo, now), 0.001f)
    }

    @Test
    fun `graph builds subject-chapter-concept hierarchy and penalizes unresolved mistakes`() {
        val now = 1_700_000_000_000L
        val pyqs = listOf(
            PyqQuestion("q1", "Physics", "Optics", "JEE Main", "easy", "Q1", listOf("A", "B", "C", "D"), 0, "", "", listOf("snell-law", "refraction"), "original"),
            PyqQuestion("q2", "Physics", "Kinematics", "JEE Main", "easy", "Q2", listOf("A", "B", "C", "D"), 0, "", "", listOf("projectile"), "original"),
            PyqQuestion("q3", "Maths", "Calculus", "JEE Main", "medium", "Q3", listOf("A", "B", "C", "D"), 1, "", "", listOf("limits"), "original")
        )
        val stats = mapOf(
            "q1" to PyqAttemptStat(attempted = 5, correct = 5),
            "q2" to PyqAttemptStat(attempted = 5, correct = 1)
        )
        val mistakes = listOf(
            FlaggedMistakeEntry("2026-12-17", "Physics", "[Concept] Kinematics: forgot g sign", now, isResolved = false)
        )
        val cards = listOf(
            FlashcardItem("c1", "d1", "Physics", "[Optics] Snell law", "n1 sin i = n2 sin r", reps = 3, easeFactor = 2.6, lastReviewedAtMs = now)
        )

        val graph = ConstellationEngine.buildGraph(pyqs, stats, mistakes, cards, nowMs = now)
        assertEquals(2, graph.subjects.size)
        assertEquals(3, graph.totalChapters)

        val physics = graph.subjects.first { it.subject == "Physics" }
        val optics = physics.chapters.first { it.chapter == "Optics" }
        val kinematics = physics.chapters.first { it.chapter == "Kinematics" }

        assertTrue(optics.masteryScore > 0.7f)
        assertTrue(optics.glowIntensity > 0.7f)
        assertTrue(kinematics.masteryScore < 0.3f)
        assertEquals(2, optics.concepts.size)
        assertTrue(graph.weakChapters.any { it.chapter == "Kinematics" })

        val prompt = ConstellationEngine.buildClusterSummaryPrompt(kinematics)
        assertTrue(prompt.contains("Kinematics"))
        assertTrue(prompt.contains("Physics"))
    }

    @Test
    fun constellationStarTiersMatchMasteryThresholds() {
        assertEquals(
            app.omkar.lockedin.nativeui.ui.insights.ConstellationStarTier.DIM,
            app.omkar.lockedin.nativeui.ui.insights.constellationStarTier(0, 0f)
        )
        assertEquals(
            app.omkar.lockedin.nativeui.ui.insights.ConstellationStarTier.FAINT_PULSE,
            app.omkar.lockedin.nativeui.ui.insights.constellationStarTier(5, 0.25f)
        )
        assertEquals(
            app.omkar.lockedin.nativeui.ui.insights.ConstellationStarTier.STEADY,
            app.omkar.lockedin.nativeui.ui.insights.constellationStarTier(5, 0.55f)
        )
        assertEquals(
            app.omkar.lockedin.nativeui.ui.insights.ConstellationStarTier.BRIGHT,
            app.omkar.lockedin.nativeui.ui.insights.constellationStarTier(5, 0.80f)
        )
        assertEquals(
            app.omkar.lockedin.nativeui.ui.insights.ConstellationStarTier.GOLDEN,
            app.omkar.lockedin.nativeui.ui.insights.constellationStarTier(5, 0.95f)
        )
    }
}
