package app.omkar.lockedin.nativeui

import app.omkar.lockedin.nativeui.ai.AiKeyStore
import app.omkar.lockedin.nativeui.ai.AiTaskType
import app.omkar.lockedin.nativeui.ai.ByokClient
import app.omkar.lockedin.nativeui.ai.ByokProvider
import app.omkar.lockedin.nativeui.ai.HttpResult
import app.omkar.lockedin.nativeui.ai.HttpTransport
import app.omkar.lockedin.nativeui.ai.InMemoryKeyBackend
import app.omkar.lockedin.nativeui.data.FormulaExpansionLogic
import app.omkar.lockedin.nativeui.data.MockCalibrationLogic
import app.omkar.lockedin.nativeui.data.StudentContextLogic
import app.omkar.lockedin.nativeui.data.WeakTopicPathLogic
import app.omkar.lockedin.nativeui.ui.ai.companion.MindMapParser
import app.omkar.lockedin.nativeui.ui.ai.companion.VideoRoadmapPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneITests {

    @Test
    fun i1_longVideoRoadmapScalesFor14HourOneShot() {
        val roadmap = VideoRoadmapPlanner.buildRoadmap(
            videoId = "v14h",
            title = "Complete Physics One Shot",
            subject = "Physics",
            durationSec = 14 * 3600
        )
        assertTrue("Expected > 8 video chunks for 14h video", roadmap.blocks.size >= 16)
        val ranges = VideoRoadmapPlanner.segmentRanges(14 * 3600, chunkMinutes = 30)
        assertEquals(28, ranges.size)
        assertEquals(0, ranges.first().first)
        assertEquals(14 * 3600, ranges.last().second)
    }

    @Test
    fun i1_parseChaptersFromTimestamps() {
        val text = "0:00 Intro\n12:30 Kinematics\n1:05:10 Dynamics"
        val roadmap = VideoRoadmapPlanner.parseChaptersFromText(text, "vts", "Lec", "Physics", 5000)
        assertNotNull(roadmap)
        assertEquals(3, roadmap!!.blocks.size)
        assertEquals(750, roadmap.blocks[1].startSec)
        assertEquals(3910, roadmap.blocks[2].startSec)
        assertEquals("timestamps", roadmap.source)
    }

    @Test
    fun i3_mindMapStructuredAndFallbackOutline() {
        val validJson = """{"title":"Optics","subject":"Physics","nodes":[{"id":"n1","label":"Reflection","summary":"i=r","timestampSec":60}],"edges":[]}"""
        val parsed = MindMapParser.parseDynamicMindMapJson(validJson, "Optics", "Physics")
        assertNotNull(parsed)
        assertEquals("gemini", parsed!!.source)

        val fallback = MindMapParser.fallbackOutline("- Reflection\n- Refraction\n- TIR", "Optics", "Physics")
        assertEquals("outline", fallback.source)
        assertEquals(3, fallback.nodes.size)
    }

    @Test
    fun i4_i5_modelRoutingAndMaxTokens() {
        assertEquals(ByokClient.GEMINI_FLASH_MODEL, ByokClient.modelFor(ByokProvider.GEMINI, AiTaskType.HINT_L1))
        assertEquals(ByokClient.GEMINI_FLASH_MODEL, ByokClient.modelFor(ByokProvider.GEMINI, AiTaskType.QUICK_FORMULA))
        assertEquals(ByokClient.GEMINI_PRO_MODEL, ByokClient.modelFor(ByokProvider.GEMINI, AiTaskType.STEP_BY_STEP))
        assertEquals(ByokClient.GEMINI_PRO_MODEL, ByokClient.modelFor(ByokProvider.GEMINI, AiTaskType.ROADMAP_CHUNK))
        assertEquals(ByokClient.OPENAI_FAST_MODEL, ByokClient.modelFor(ByokProvider.OPENAI, AiTaskType.HINT_L2))
        assertEquals(ByokClient.OPENAI_SMART_MODEL, ByokClient.modelFor(ByokProvider.OPENAI, AiTaskType.GRADE_ANSWER))

        assertEquals(80, ByokClient.maxTokensFor(AiTaskType.HINT_L1))
        assertEquals(60, ByokClient.maxTokensFor(AiTaskType.QUICK_FORMULA))
        assertEquals(350, ByokClient.maxTokensFor(AiTaskType.STEP_BY_STEP))
        assertEquals(300, ByokClient.maxTokensFor(AiTaskType.ROADMAP_CHUNK))
        assertEquals(180, ByokClient.maxTokensFor(AiTaskType.GRADE_ANSWER))
        assertEquals(250, ByokClient.maxTokensFor(AiTaskType.VOICE_REPLY))
    }

    @Test
    fun i6_compactContextTrimmed() {
        val input = StudentContextLogic.Input(
            weakChapters = (1..6).map { StudentContextLogic.WeakChapter("Chapter $it", "Physics", 20 + it * 5, 10) },
            streak = StudentContextLogic.Streak(7, 14),
            daysToExam = 42,
            recentSessions = listOf(
                StudentContextLogic.RecentSession("2026-12-19", "Maths", 45),
                StudentContextLogic.RecentSession("2026-12-20", "Physics", 60)
            )
        )
        val compact = StudentContextLogic.buildCompactJson(input)
        assertTrue("Compact context should be small", compact.length < 400)
        assertTrue(compact.contains("42"))
        assertTrue(compact.contains("Phys 60m"))
    }

    @Test
    fun i7_i8_cacheTtlAndChunkedCancel() {
        assertEquals(100, ByokClient.CACHE_MAX)
        assertEquals(24 * 60 * 60 * 1000L, ByokClient.CACHE_TTL_MS)
        assertTrue(ByokClient.geminiUrlFor(ByokClient.GEMINI_PRO_MODEL).contains(ByokClient.GEMINI_PRO_MODEL))
    }

    @Test
    fun i19_i20_i21_helpers() {
        val plan = WeakTopicPathLogic.fallbackPlan("Electrostatics", "Physics", listOf("Vectors"))
        val mission = WeakTopicPathLogic.todayMission(plan, 1)
        assertNotNull(mission)
        assertTrue(mission!!.contains("Day 1/7"))

        val suggestions = FormulaExpansionLogic.parseSuggestions(
            "1. F = ma\n- p = mv\n* W = F d cos(theta)",
            "Laws of Motion",
            "Physics"
        )
        assertEquals(3, suggestions.size)
        val deduped = FormulaExpansionLogic.dedupe(listOf("F=ma"), suggestions)
        assertEquals(2, deduped.size)

        val cal = MockCalibrationLogic.calibrate(accuracyPct = 67, elapsedSeconds = 210, allowedSeconds = 180)
        assertTrue(cal.projectedPct < 67)
        assertTrue(cal.headline.contains("Projected today:"))
        assertTrue(cal.headline.contains("speed penalty:"))
    }
}
