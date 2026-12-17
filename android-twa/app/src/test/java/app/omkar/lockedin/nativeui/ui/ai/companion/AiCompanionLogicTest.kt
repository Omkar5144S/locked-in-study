package app.omkar.lockedin.nativeui.ui.ai.companion

import app.omkar.lockedin.nativeui.ui.navigation.HardwareShortcutAction
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import app.omkar.lockedin.nativeui.ui.navigation.HardwareShortcutLogic
import app.omkar.lockedin.nativeui.ui.theme.AdaptiveWidthClass
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCompanionLogicTest {

    @Test
    fun `Pillar 1 mascot returns Hinglish cues and pose angles`() {
        val paused = CompanionMascotLogic.pickCue(CompanionMood.PAUSED, 0)
        assertTrue(paused.contains("Achha", ignoreCase = true))

        val celebrate = CompanionMascotLogic.armAngles("celebrate", 0.4f)
        assertTrue(celebrate.leftShoulderDeg > 100f)
        assertTrue(celebrate.rightShoulderDeg < -100f)
    }

    @Test
    fun `Pillar 2 Socratic gate blocks advance until valid answer or 1-attempt escape hatch`() {
        val deck = SocraticWhiteboardEngine.buildDeck("Rotational Motion", "Physics")
        val gate = deck.steps.first().gate

        var state = SocraticStepState()
        assertFalse(state.unlocked)
        assertFalse(state.escapeHatchReady)

        // Cannot unlock hint or reveal before 1 attempt
        assertFalse(SocraticWhiteboardEngine.unlockHint(state).hintShown)
        assertFalse(SocraticWhiteboardEngine.revealAndUnlock(state).unlocked)

        // First weak attempt enables Hint + Reveal escape hatch
        val (afterAttempt, result) = SocraticWhiteboardEngine.submitAttempt(state, gate, "idk")
        state = afterAttempt
        assertFalse(result.passed)
        assertTrue(state.escapeHatchReady)
        assertTrue(SocraticWhiteboardEngine.unlockHint(state).hintShown)

        val revealed = SocraticWhiteboardEngine.revealAndUnlock(state)
        assertTrue(revealed.revealed)
        assertTrue(revealed.unlocked)

        // Valid conceptual 1-liner passes directly
        val (_, passResult) = SocraticWhiteboardEngine.submitAttempt(
            SocraticStepState(),
            gate,
            "The contact point has zero instantaneous velocity so friction does no work"
        )
        assertTrue(passResult.passed)
    }

    @Test
    fun `Pillar 3 roadmap slices long lecture into video and active recall blocks`() {
        assertEquals("1:18:00", VideoRoadmapPlanner.formatTimestamp(4680))
        assertEquals("24:15", VideoRoadmapPlanner.formatTimestamp(1455))

        val roadmap = VideoRoadmapPlanner.buildRoadmap(
            videoId = "bhiW5wR6n7E",
            title = "Rotational Motion",
            subject = "Physics",
            durationSec = 4680
        )
        assertEquals(8, roadmap.blocks.size)
        assertEquals(RoadmapBlockType.VIDEO_CHUNK, roadmap.blocks[0].type)
        assertEquals(RoadmapBlockType.ACTIVE_RECALL, roadmap.blocks[1].type)
        assertEquals(0, roadmap.blocks[0].startSec)

        val summary = VideoRoadmapPlanner.summarizeProgress(
            roadmap,
            setOf("bhiW5wR6n7E_part_1", "bhiW5wR6n7E_recall_1")
        )
        assertEquals(2, summary.doneCount)
        assertEquals(8, summary.totalCount)
        assertEquals(25, summary.percent)
        assertEquals("bhiW5wR6n7E_part_2", summary.nextBlock?.id)
    }

    @Test
    fun `subject-aware whiteboard and roadmap never use Physics templates on Biology or leave blank nodes`() {
        val bioDeck = SocraticWhiteboardEngine.buildDeck(
            topicTitle = "Breathing and Exchange of Gases One-Shot",
            subject = "NEET",
            tags = listOf("Alveolar Respiration", "Human Physiology")
        )
        assertEquals("Biology", bioDeck.subject)
        assertTrue(SocraticWhiteboardEngine.hasAllNonEmptyNodes(bioDeck))
        val firstNodes = bioDeck.steps.first().diagramNodes
        assertTrue(firstNodes.any { it.contains("Alveolar", ignoreCase = true) })
        assertTrue(firstNodes.any { it.contains("Oxyhemoglobin", ignoreCase = true) })
        assertFalse(bioDeck.steps.any {
            it.formula.contains("mg sin", ignoreCase = true) ||
                it.gate.prompt.contains("physical system", ignoreCase = true) ||
                it.gate.prompt.contains("conserved", ignoreCase = true)
        })

        val bioRoadmap = VideoRoadmapPlanner.buildRoadmap(
            videoId = "bio123",
            title = "Photosynthesis in Higher Plants (NCERT)",
            subject = "Science",
            durationSec = 3600
        )
        assertEquals("Biology", bioRoadmap.subject)
        assertFalse(bioRoadmap.blocks.any { it.focusHint.contains("free-body", ignoreCase = true) })
        assertTrue(bioRoadmap.blocks.any { it.focusHint.contains("NCERT", ignoreCase = true) })

        val topics = listOf(
            "SN1 vs SN2 Reaction Mechanism" to "Organic Chemistry",
            "Electrochemistry Nernst Equation" to "Physical Chemistry",
            "Coordination Compounds CFT" to "Inorganic Chemistry",
            "SQL GROUP BY and HAVING" to "IP / Coding",
            "Definite Integration" to "Maths",
            "Rotational Torque" to "Physics"
        )
        for ((title, expectedSubject) in topics) {
            val deck = SocraticWhiteboardEngine.buildDeck(title, "")
            assertEquals(expectedSubject, deck.subject)
            assertTrue("Blank diagram node found for $title", SocraticWhiteboardEngine.hasAllNonEmptyNodes(deck))
        }

        // Strict non-empty node validation replaces empty/whitespace entries
        val validated = SocraticWhiteboardEngine.validateDiagramNodes(listOf("", "   ", "Custom End"), CompanionSubject.BIOLOGY)
        assertEquals(3, validated.size)
        assertTrue(validated.all { it.isNotBlank() })
        assertEquals("Custom End", validated[2])
    }

    @Test
    fun `adaptive layout breakpoints and hardware keyboard shortcuts resolve accurately`() {
        assertEquals(AdaptiveWidthClass.COMPACT, adaptiveLayoutMetrics(412).widthClass)
        assertEquals(AdaptiveWidthClass.MEDIUM, adaptiveLayoutMetrics(720).widthClass)
        assertEquals(AdaptiveWidthClass.EXPANDED, adaptiveLayoutMetrics(1024).widthClass)
        assertEquals(3, adaptiveLayoutMetrics(720).gridColumns)
        assertEquals(4, adaptiveLayoutMetrics(1024).gridColumns)

        assertEquals(
            HardwareShortcutAction.TOGGLE_FOCUS_TIMER,
            HardwareShortcutLogic.resolve(isSpace = true)?.action
        )
        val tabSwitch = HardwareShortcutLogic.resolve(keyDigit = 3, isAltPressed = true)
        assertEquals(HardwareShortcutAction.SWITCH_TAB, tabSwitch?.action)
        assertEquals(2, tabSwitch?.destinationIndex)

        val ctrlK = HardwareShortcutLogic.resolve(isKeyK = true, isCtrlPressed = true)
        assertEquals(HardwareShortcutAction.OPEN_COMMAND_PALETTE, ctrlK?.action)
        val ctrlShiftK = HardwareShortcutLogic.resolve(
            isKeyK = true,
            isCtrlPressed = true,
            isShiftPressed = true
        )
        assertEquals(HardwareShortcutAction.FOCUS_AI_DOUBT_INPUT, ctrlShiftK?.action)
        assertEquals(LockedInDestination.Study.ordinal, ctrlShiftK?.destinationIndex)
    }

    @Test
    fun sprintC_dynamicGeminiRoadmapAndWhiteboardSchema_parseAndFallbackSafely() {
        val validRoadmapJson = """
            {
              "schemaVersion": 1,
              "videoId": "bio_123",
              "summary": "Tailored NCERT alveolar gas exchange plan",
              "blocks": [
                {
                  "id": "part_1",
                  "title": "Partial Pressure Gradient",
                  "startSec": 0,
                  "endSec": 1200,
                  "concept": "pO2 104 mmHg vs 40 mmHg",
                  "focusPrompt": "Why does O2 diffuse rapidly across alveoli?"
                },
                {
                  "id": "part_2",
                  "title": "Bohr Effect & Hb Curve",
                  "startSec": 1200,
                  "endSec": 2400,
                  "concept": "High pCO2 shifts curve right",
                  "focusPrompt": "What shifts the oxyhemoglobin curve right?"
                }
              ]
            }
        """.trimIndent()

        val parsedRoadmap = VideoRoadmapPlanner.parseDynamicRoadmapJson(
            rawJson = validRoadmapJson,
            videoId = "bio_123",
            title = "Breathing & Exchange of Gases",
            subject = "Biology",
            durationSec = 2400
        )
        assertNotNull(parsedRoadmap)
        assertEquals("gemini", parsedRoadmap!!.source)
        assertEquals(4, parsedRoadmap.blocks.size)
        assertTrue(parsedRoadmap.blocks.first().title.contains("Partial Pressure Gradient"))

        // Malformed / wrong schemaVersion -> null (graceful offline fallback)
        assertNull(
            VideoRoadmapPlanner.parseDynamicRoadmapJson(
                rawJson = "{broken json",
                videoId = "bio_123",
                title = "Breathing",
                subject = "Biology",
                durationSec = 2400
            )
        )
        assertNull(
            VideoRoadmapPlanner.parseDynamicRoadmapJson(
                rawJson = """{"schemaVersion":99,"blocks":[]}""",
                videoId = "bio_123",
                title = "Breathing",
                subject = "Biology",
                durationSec = 2400
            )
        )

        val validWhiteboardJson = """
            {
              "schemaVersion": 1,
              "conceptTitle": "Bohr Effect",
              "steps": [
                {
                  "title": "Tissue CO2 Loading",
                  "explanation": "Metabolic CO2 forms H+ and lowers pH.",
                  "nodes": [
                    {"id": "n1", "label": "High Tissue pCO2"},
                    {"id": "n2", "label": ""},
                    {"id": "n3", "label": "O2 Unloading"}
                  ],
                  "edges": [{"from": "n1", "to": "n3", "relation": "triggers"}],
                  "keyFormulaOrPathway": "CO2 + H2O <-> H2CO3 <-> H+ + HCO3-",
                  "examTrap": "Do not confuse Bohr shift (O2) with Haldane effect (CO2).",
                  "recallQuestion": "Which direction does the Hb curve shift in active muscle?",
                  "hint": "Low pH reduces Hb affinity for O2.",
                  "expectedAnswer": "Right shift",
                  "acceptableKeywords": ["right", "bohr", "acid"]
                }
              ]
            }
        """.trimIndent()

        val parsedDeck = SocraticWhiteboardEngine.parseDynamicWhiteboardJson(
            rawJson = validWhiteboardJson,
            title = "Breathing & Exchange of Gases",
            subject = "Biology"
        )
        assertNotNull(parsedDeck)
        assertEquals("gemini", parsedDeck!!.source)
        assertEquals(1, parsedDeck.steps.size)
        assertTrue(SocraticWhiteboardEngine.hasAllNonEmptyNodes(parsedDeck))

        // Malformed whiteboard JSON -> null -> caller uses offline buildDeck
        assertNull(
            SocraticWhiteboardEngine.parseDynamicWhiteboardJson(
                rawJson = "not-json",
                title = "Breathing",
                subject = "Biology"
            )
        )
    }
}
