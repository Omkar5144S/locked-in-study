package app.omkar.lockedin.nativeui.ui.ai.companion

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure Kotlin domain logic for the 3-Pillar AI Study Companion (v2.0.8+).
 * Kept Android-free so JVM unit tests verify all mascot cues, Socratic gates,
 * 1-attempt Hint/Reveal escape hatches, and video roadmap chunking directly.
 */

// ---------------------------------------------------------------------------
// Pillar 1: Roaming Articulated Mascot Companion ("Hop-On Guide")
// ---------------------------------------------------------------------------

enum class CompanionMood {
    IDLE,
    PAUSED,
    EXPLAINING,
    THINKING,
    HINT,
    CELEBRATING,
    ROADMAP
}

enum class CompanionZone(val xFraction: Float, val yFraction: Float, val armPose: String) {
    DOCK(0.86f, 0.84f, "wave"),
    VIDEO_PAUSE(0.16f, 0.72f, "point-up"),
    WHITEBOARD_STEP(0.76f, 0.24f, "point-left"),
    RECALL_GATE(0.78f, 0.68f, "think"),
    ROADMAP_NEXT(0.74f, 0.34f, "point-left")
}

data class MascotArmAngles(
    val leftShoulderDeg: Float,
    val leftElbowDeg: Float,
    val rightShoulderDeg: Float,
    val rightElbowDeg: Float
)

object CompanionMascotLogic {
    private val cues: Map<CompanionMood, List<String>> = mapOf(
        CompanionMood.PAUSED to listOf(
            "Achha, achha! Paused? Chalo is step ko todte hain!",
            "Ruko zara! Dekho yahan main idea kya chal raha hai.",
            "Break liya? Let's lock in this concept before hitting Play!"
        ),
        CompanionMood.EXPLAINING to listOf(
            "Achha, achha! Dekho yahan diagram mein arrow kahan ja raha hai!",
            "Dhyan se dekho — bas yahi ek step poora question solve kar deta hai.",
            "Focus here! Boundary condition simplifies everything."
        ),
        CompanionMood.THINKING to listOf(
            "Socho zara... 1 line mein batao yeh kyun work karta hai?",
            "Feynman check! Apne words mein explain karo — no textbook jargon.",
            "Dimag lagao! What happens if we flip the sign or limit here?"
        ),
        CompanionMood.HINT to listOf(
            "Koi baat nahi! Chhota sa hint dekho — answer khud click hoga.",
            "Hint unlocked! Read the nudge, ya Reveal dabake aage badho."
        ),
        CompanionMood.CELEBRATING to listOf(
            "Shabash! Ekdum crisp explanation — next step unlocked!",
            "Arre wah! Solid clarity. Chalo agle milestone pe chalte hain!",
            "Boom! Concept locked in. Ready for the next chunk!"
        ),
        CompanionMood.ROADMAP to listOf(
            "Long lecture? Tension nahi — chhote blocks mein tod diya hai!",
            "Next block pe jump karna hai? Ek tap mein exact timestamp khulega."
        ),
        CompanionMood.IDLE to listOf(
            "Main yahin hoon! Video pause karo ya kisi step pe tap karo.",
            "Hop-On Guide ready! Ready for a quick Feynman check?"
        )
    )

    fun pickCue(mood: CompanionMood, seed: Int = 0): String {
        val list = cues[mood] ?: cues.getValue(CompanionMood.IDLE)
        val idx = abs(seed) % list.size
        return list[idx]
    }

    fun armAngles(pose: String, phaseRad: Float): MascotArmAngles {
        val wave = sin(phaseRad * 2.2f) * 14f
        return when (pose) {
            "point-left" -> MascotArmAngles(78f, 18f, -18f + wave * 0.25f, -12f)
            "point-up" -> MascotArmAngles(-24f, -15f, -132f + wave * 0.2f, -16f)
            "think" -> MascotArmAngles(-22f, -38f, -118f, -88f)
            "celebrate" -> MascotArmAngles(138f + wave * 0.5f, 24f, -138f - wave * 0.5f, -24f)
            else -> MascotArmAngles(20f, 14f, -115f + wave, -28f + wave * 0.4f)
        }
    }
}

// ---------------------------------------------------------------------------
// Pillar 2: Socratic & Feynman Interactive Whiteboard
// ---------------------------------------------------------------------------

enum class WhiteboardDiagramKind { INCLINE, SPHERE, GRAPH, CAUSE_EFFECT }

data class SocraticGate(
    val prompt: String,
    val keywords: List<String>,
    val hint: String,
    val revealAnswer: String
)

data class WhiteboardStep(
    val badge: String,
    val title: String,
    val diagramKind: WhiteboardDiagramKind,
    val formula: String,
    val callout: String,
    val gate: SocraticGate
)

data class WhiteboardDeck(
    val id: String,
    val subject: String,
    val title: String,
    val steps: List<WhiteboardStep>
)

data class SocraticStepState(
    val attempts: Int = 0,
    val unlocked: Boolean = false,
    val hintShown: Boolean = false,
    val revealed: Boolean = false,
    val lastAnswer: String = "",
    val feedback: String = ""
) {
    val escapeHatchReady: Boolean get() = attempts >= 1 && !unlocked
}

data class RecallAttemptResult(
    val passed: Boolean,
    val attempts: Int,
    val escapeHatchReady: Boolean,
    val feedback: String
)

object SocraticWhiteboardEngine {

    private val rotationalDeck = WhiteboardDeck(
        id = "torque-equilibrium",
        subject = "Physics",
        title = "Rotational Torque & Rolling Condition",
        steps = listOf(
            WhiteboardStep(
                badge = "Step 1 · Visual Setup",
                title = "Free-Body Diagram on an Incline",
                diagramKind = WhiteboardDiagramKind.INCLINE,
                formula = "tau = r x F = R * f_s   |   mg sin(theta) - f_s = m * a",
                callout = "Gravity pulls the centre of mass down; static friction acts uphill at the contact point to spin the wheel.",
                gate = SocraticGate(
                    prompt = "Explain in 1 line why static friction does ZERO work during pure rolling.",
                    keywords = listOf("zero", "rest", "contact", "velocity", "instantaneous", "slip", "displacement", "move"),
                    hint = "Check the instantaneous velocity of the bottom-most contact point touching the incline.",
                    revealAnswer = "The contact point is instantaneously at rest (v = 0), so ds = 0 and friction does zero work."
                )
            ),
            WhiteboardStep(
                badge = "Step 2 · Rotational Law",
                title = "Coupling Angular & Linear Acceleration",
                diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                formula = "f_s * R = I * alpha   and   a = alpha * R",
                callout = "No slipping locks translation and rotation together: higher I demands more torque from friction.",
                gate = SocraticGate(
                    prompt = "If Moment of Inertia I increases (ring vs solid sphere), does acceleration a increase or decrease?",
                    keywords = listOf("decrease", "less", "smaller", "lower", "slower", "inversely"),
                    hint = "Look at a = g sin(theta) / (1 + I / mR^2) — I sits in the denominator.",
                    revealAnswer = "Acceleration decreases because larger I demands more rotational torque, holding back linear motion."
                )
            ),
            WhiteboardStep(
                badge = "Step 3 · Exam Shortcut",
                title = "Universal Incline Acceleration Formula",
                diagramKind = WhiteboardDiagramKind.GRAPH,
                formula = "a = (g * sin(theta)) / (1 + k^2 / R^2)",
                callout = "Solid sphere (2/5) beats cylinder (1/2), which beats ring (1) — independent of mass and radius!",
                gate = SocraticGate(
                    prompt = "Why did mass m cancel out from the final acceleration formula?",
                    keywords = listOf("proportional", "cancel", "both", "inertia", "gravity", "mg", "mass"),
                    hint = "Both gravitational force (mg sin theta) and moment of inertia (I = m k^2) contain mass m.",
                    revealAnswer = "Both driving force (mg sin theta) and rotational inertia (m k^2) scale linearly with m, so m cancels."
                )
            )
        )
    )

    private val gaussDeck = WhiteboardDeck(
        id = "gauss-law",
        subject = "Physics",
        title = "Electrostatics · Gauss Law Symmetry",
        steps = listOf(
            WhiteboardStep(
                badge = "Step 1 · Gaussian Surface",
                title = "Pick Symmetry Where |E| Is Constant",
                diagramKind = WhiteboardDiagramKind.SPHERE,
                formula = "Flux = integral(E . dA) = Q_enclosed / epsilon_0",
                callout = "Choose a sphere, cylinder, or pillbox where E is either parallel or perpendicular to dA.",
                gate = SocraticGate(
                    prompt = "In 1 line, why do charges OUTSIDE the Gaussian surface not change net flux?",
                    keywords = listOf("enter", "exit", "cancel", "inward", "outward", "zero", "same"),
                    hint = "Think of field lines from an outside charge entering one side and leaving the other.",
                    revealAnswer = "Every field line from an outside charge that enters the closed surface also exits it, so net flux cancels to zero."
                )
            ),
            WhiteboardStep(
                badge = "Step 2 · Inside vs Outside",
                title = "Solid Non-Conducting Sphere Field",
                diagramKind = WhiteboardDiagramKind.GRAPH,
                formula = "Inside (r < R): E = (rho * r) / (3 * epsilon_0)   |   Outside: E = kQ / r^2",
                callout = "Inside a uniform sphere, enclosed charge scales as r^3 while area scales as r^2 — leaving E linear in r.",
                gate = SocraticGate(
                    prompt = "What happens to E at the exact centre r = 0 of a uniformly charged sphere?",
                    keywords = listOf("zero", "0", "cancel", "symmetry", "enclosed"),
                    hint = "Substitute r = 0 into Q_enclosed or think about radial symmetry at the centre.",
                    revealAnswer = "E = 0 at r = 0 because enclosed charge vanishes and electric field vectors cancel symmetrically."
                )
            )
        )
    )

    private val integrationDeck = WhiteboardDeck(
        id = "kings-property",
        subject = "Maths",
        title = "Definite Integration · King Property",
        steps = listOf(
            WhiteboardStep(
                badge = "Step 1 · Reflection Trick",
                title = "Mirror Limits with x -> (a + b - x)",
                diagramKind = WhiteboardDiagramKind.GRAPH,
                formula = "I = int_a^b f(x) dx = int_a^b f(a + b - x) dx",
                callout = "Adding the original integral and its mirrored version often collapses messy denominators to 1.",
                gate = SocraticGate(
                    prompt = "Why do we add 2I = int [f(x) + f(a+b-x)] dx instead of integrating f(a+b-x) directly?",
                    keywords = listOf("denominator", "same", "cancel", "add", "simplify", "1", "constant"),
                    hint = "f(x) and f(a+b-x) usually share the same denominator while their numerators sum to it.",
                    revealAnswer = "Adding them combines fractions with the same denominator so numerator and denominator cancel to 1."
                )
            ),
            WhiteboardStep(
                badge = "Step 2 · Symmetry Check",
                title = "Zero-to-2a Split & Odd/Even Shortcut",
                diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                formula = "int_-a^a f(x) dx = 0 if odd   |   2 int_0^a f(x) dx if even",
                callout = "Always test f(-x) first on symmetric limits [-a, a].",
                gate = SocraticGate(
                    prompt = "In 1 line, when does int_0^(2a) f(x) dx collapse to zero?",
                    keywords = listOf("f(2a-x)", "-f(x)", "negative", "cancel", "odd", "opposite"),
                    hint = "Check the relation between f(2a - x) and f(x).",
                    revealAnswer = "When f(2a - x) = -f(x), the second half [a, 2a] exactly cancels the first half [0, a]."
                )
            )
        )
    )

    fun buildDeck(topicTitle: String, subject: String): WhiteboardDeck {
        val low = topicTitle.lowercase(Locale.US)
        val subjLow = subject.lowercase(Locale.US)
        return when {
            "gauss" in low || "electrostat" in low || "flux" in low -> gaussDeck
            "integr" in low || "king" in low || "calculus" in low || subjLow == "maths" || subjLow == "mathematics" -> integrationDeck
            "rotat" in low || "torque" in low || "rolling" in low || topicTitle.isBlank() -> rotationalDeck
            else -> WhiteboardDeck(
                id = "custom-${low.replace(Regex("[^a-z0-9]+"), "-").take(24)}",
                subject = subject.ifBlank { "Study" },
                title = topicTitle.trim(),
                steps = listOf(
                    WhiteboardStep(
                        badge = "Step 1 · Core Model",
                        title = "First Principles: ${topicTitle.trim().take(38)}",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        formula = "Given Inputs  --->  Governing Invariant  --->  Target",
                        callout = "Spot the conserved quantity or governing equation before plugging in numbers.",
                        gate = SocraticGate(
                            prompt = "Explain in 1 line: what stays conserved or constant in this topic?",
                            keywords = listOf("constant", "conserv", "equal", "rate", "law", "energy", "mass", "balance", "same", "proportional"),
                            hint = "Ask what quantity does NOT change or links the input directly to the output.",
                            revealAnswer = "Identify the conserved quantity or governing law (energy, charge, mass, or rate balance) linking variables."
                        )
                    ),
                    WhiteboardStep(
                        badge = "Step 2 · Trap Check",
                        title = "Boundary Conditions & Units",
                        diagramKind = WhiteboardDiagramKind.GRAPH,
                        formula = "Check limits: x -> 0, x -> infinity, and sign convention",
                        callout = "Exam traps live at extreme boundaries and sign flips. Verify dimensions on both sides.",
                        gate = SocraticGate(
                            prompt = "Name 1 boundary check or sign trap to verify before locking an answer.",
                            keywords = listOf("sign", "unit", "zero", "limit", "infinity", "dimension", "direction", "minus", "trap", "boundary"),
                            hint = "Think about extreme values (0 or infinity), sign direction, or dimensional consistency.",
                            revealAnswer = "Verify extreme limits (x -> 0 or infinity), direction/sign convention, and dimensional balance."
                        )
                    )
                )
            )
        }
    }

    fun evaluateAttempt(gate: SocraticGate, answerText: String): Pair<Boolean, String> {
        val clean = answerText.trim()
        if (clean.length < 4) {
            return false to "Too short — write one crisp phrase (or tap Hint / Reveal after this try)."
        }
        val low = clean.lowercase(Locale.US)
        val matched = gate.keywords.filter { low.contains(it.lowercase(Locale.US)) }
        val wordCount = clean.split(Regex("\\s+")).filter { it.isNotBlank() }.size
        if (matched.isNotEmpty() && wordCount >= 3) {
            return true to "Shabash! Key idea spotted (${matched.take(2).joinToString(", ")}). Next step unlocked!"
        }
        if (wordCount >= 8) {
            return true to "Solid reasoning effort! Next whiteboard step unlocked."
        }
        return false to "Close! Tie your 1-liner to the core invariant — Hint & Reveal are now unlocked."
    }

    fun submitAttempt(state: SocraticStepState, gate: SocraticGate, answerText: String): Pair<SocraticStepState, RecallAttemptResult> {
        val nextAttempts = state.attempts + 1
        val (passed, feedback) = evaluateAttempt(gate, answerText)
        val updated = state.copy(
            attempts = nextAttempts,
            unlocked = state.unlocked || passed,
            lastAnswer = answerText,
            feedback = feedback
        )
        return updated to RecallAttemptResult(
            passed = passed,
            attempts = nextAttempts,
            escapeHatchReady = updated.escapeHatchReady,
            feedback = feedback
        )
    }

    fun unlockHint(state: SocraticStepState): SocraticStepState =
        if (state.attempts >= 1 || state.unlocked) state.copy(hintShown = true) else state

    fun revealAndUnlock(state: SocraticStepState): SocraticStepState =
        if (state.attempts >= 1 || state.unlocked) {
            state.copy(revealed = true, unlocked = true, feedback = "Revealed via Escape Hatch — ready to advance!")
        } else {
            state
        }
}

// ---------------------------------------------------------------------------
// Pillar 3: Smart Long-Video Cutter & Study Roadmap Maker
// ---------------------------------------------------------------------------

enum class RoadmapBlockType { VIDEO_CHUNK, ACTIVE_RECALL }

data class RoadmapBlock(
    val id: String,
    val type: RoadmapBlockType,
    val partNumber: Int,
    val title: String,
    val rangeLabel: String,
    val startSec: Int,
    val endSec: Int,
    val focusHint: String
)

data class StudyRoadmap(
    val videoId: String,
    val title: String,
    val subject: String,
    val durationSec: Int,
    val blocks: List<RoadmapBlock>
)

data class RoadmapProgressSummary(
    val doneCount: Int,
    val totalCount: Int,
    val percent: Int,
    val nextBlock: RoadmapBlock?
)

object VideoRoadmapPlanner {

    private val phases = listOf(
        Triple("Theory & Core Intuition", "Build mental model & free-body setup", "Summarize the core law from this chunk in 1 line."),
        Triple("Derivations & Key Formulas", "Track assumptions & boundary conditions", "Which variable cancels out or stays conserved here?"),
        Triple("Edge Cases & Exam Traps", "Spot sign flips & non-ideal conditions", "Name one common exam trap shown in this part."),
        Triple("PYQ Sprint & Mixed Drills", "Timed application & speed checks", "What was the fastest shortcut in the solved PYQ?")
    )

    fun formatTimestamp(totalSeconds: Int): String {
        val sec = totalSeconds.coerceAtLeast(0)
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun buildRoadmap(videoId: String, title: String, subject: String, durationSec: Int): StudyRoadmap {
        val safeDuration = durationSec.coerceAtLeast(600)
        val chunkCount = when {
            safeDuration >= 4200 -> 4
            safeDuration >= 1500 -> 3
            else -> 2
        }
        val slice = safeDuration / chunkCount
        val blocks = buildList {
            for (i in 0 until chunkCount) {
                val start = i * slice
                val end = if (i == chunkCount - 1) safeDuration else (i + 1) * slice
                val phase = phases[i % phases.size]
                val part = i + 1
                add(
                    RoadmapBlock(
                        id = "${videoId}_part_$part",
                        type = RoadmapBlockType.VIDEO_CHUNK,
                        partNumber = part,
                        title = "Part $part: ${phase.first}",
                        rangeLabel = "${formatTimestamp(start)} – ${formatTimestamp(end)}",
                        startSec = start,
                        endSec = end,
                        focusHint = phase.second
                    )
                )
                add(
                    RoadmapBlock(
                        id = "${videoId}_recall_$part",
                        type = RoadmapBlockType.ACTIVE_RECALL,
                        partNumber = part,
                        title = "5-min Active Recall & Practice Check",
                        rangeLabel = "Checkpoint #$part",
                        startSec = end,
                        endSec = end,
                        focusHint = phase.third
                    )
                )
            }
        }
        return StudyRoadmap(
            videoId = videoId,
            title = title,
            subject = subject,
            durationSec = safeDuration,
            blocks = blocks
        )
    }

    fun summarizeProgress(roadmap: StudyRoadmap, completedIds: Set<String>): RoadmapProgressSummary {
        val blocks = roadmap.blocks
        if (blocks.isEmpty()) return RoadmapProgressSummary(0, 0, 0, null)
        val done = blocks.count { it.id in completedIds }
        val pct = ((done.toFloat() / blocks.size.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        val next = blocks.firstOrNull { it.id !in completedIds } ?: blocks.last()
        return RoadmapProgressSummary(
            doneCount = done,
            totalCount = blocks.size,
            percent = pct,
            nextBlock = next
        )
    }
}
