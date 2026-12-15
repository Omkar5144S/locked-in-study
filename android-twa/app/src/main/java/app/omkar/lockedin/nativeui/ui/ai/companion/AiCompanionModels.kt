package app.omkar.lockedin.nativeui.ui.ai.companion

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pure Kotlin domain logic for the 3-Pillar AI Study Companion (v2.2.0).
 * Kept Android-free so JVM unit tests verify all mascot cues, subject-aware
 * Socratic gates, non-empty diagram nodes, and video roadmap chunking directly.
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
            "Focus here! Core mechanism simplifies everything."
        ),
        CompanionMood.THINKING to listOf(
            "Socho zara... 1 line mein batao yeh kyun work karta hai?",
            "Feynman check! Apne words mein explain karo — no textbook jargon.",
            "Dimag lagao! What happens at the boundary or regulatory step here?"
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
// Subject Detection (Shared by Socratic Whiteboard & Video Roadmap)
// ---------------------------------------------------------------------------

enum class CompanionSubject(
    val displayName: String,
    val fallbackNodes: List<String>
) {
    BIOLOGY(
        displayName = "Biology",
        fallbackNodes = listOf("Precursor / Stimulus", "Physiological Pathway", "NCERT Output")
    ),
    ORGANIC_CHEMISTRY(
        displayName = "Organic Chemistry",
        fallbackNodes = listOf("Substrate + Reagent", "Intermediate / TS", "Major Product")
    ),
    PHYSICAL_CHEMISTRY(
        displayName = "Physical Chemistry",
        fallbackNodes = listOf("Initial State", "Governing Law", "Equilibrium / Yield")
    ),
    INORGANIC_CHEMISTRY(
        displayName = "Inorganic Chemistry",
        fallbackNodes = listOf("Valence / Ligands", "Orbital / CFT Split", "Geometry & Trend")
    ),
    PHYSICS(
        displayName = "Physics",
        fallbackNodes = listOf("Forces / Field", "Conservation Law", "Target Quantity")
    ),
    MATHS(
        displayName = "Maths",
        fallbackNodes = listOf("Domain & Setup", "Key Transform", "Exact Solution")
    ),
    IP_CODING(
        displayName = "IP / Coding",
        fallbackNodes = listOf("Input / Schema", "Logic / Query", "Output & Complexity")
    )
}

object SubjectDetector {
    private val bioTerms = listOf(
        "biolog", "neet", "botan", "zoolog", "respirat", "alveol", "hemoglobin",
        "oxyhemoglobin", "breathing", "gas exchange", "photosynth", "calvin", "krebs",
        "glycolys", "nephron", "cardiac", "synapse", "neuron", "mitosis", "meiosis",
        "dna", "rna", "transcript", "translat", "genetics", "mendel", "enzyme",
        "endocrine", "hormone", "kidney", "heart", "circulation", "digestion",
        "plant physio", "human physio", "ecology", "biomolecul", "cell cycle", "ncert bio"
    )
    private val organicTerms = listOf(
        "organic", "goc", "hydrocarbon", "alkane", "alkene", "alkyne", "haloa",
        "alcohol", "phenol", "ether", "aldehyde", "ketone", "carboxyl", "amine",
        "isomer", "sn1", "sn2", "aldol", "cannizzaro", "carbocation", "resonance",
        "inductive", "aromatic", "benzene", "iupac", "grignard", "reaction mech"
    )
    private val physicalChemTerms = listOf(
        "physical chem", "enthalpy", "entropy", "gibbs", "equilibr", "electrochem",
        "nernst", "kinetics", "rate law", "arrhenius", "mole concept", "stoichiometr",
        "atomic structure", "colligative", "raoult", "solid state", "surface chem",
        "thermochemistry", "ionic eq"
    )
    private val inorganicChemTerms = listOf(
        "inorganic", "periodic", "p-block", "d-block", "f-block", "s-block",
        "coordination", "ligand", "vsepr", "hybridiz", "metallurg", "chemical bonding",
        "crystal field", "molecular orbital"
    )
    private val codingTerms = listOf(
        "informatics", "python", "pandas", "dataframe", "sql", "mysql", "database",
        "coding", "programming", "algorithm", "data structure", "binary search",
        "recursion", "linked list", "stack", "queue", "computer science", "kotlin",
        "javascript"
    )
    private val mathsTerms = listOf(
        "math", "calcul", "integr", "different", "algebra", "matrix", "matrices",
        "determinant", "vector", "3d geom", "conic", "parabola", "ellipse",
        "hyperbola", "trigon", "probab", "permut", "combinat", "complex number",
        "quadratic", "sequence", "series", "continuity", "king property"
    )
    private val physicsTerms = listOf(
        "phys", "rotat", "torque", "rolling", "gauss", "electrostat", "flux",
        "kinematic", "newton", "gravitat", "fluid", "optic", "magnet", "semiconductor",
        "current elec", "capacit", "induct", "moment of inertia"
    )

    fun detect(
        title: String,
        category: String = "",
        tags: List<String> = emptyList()
    ): CompanionSubject {
        val titleAndTags = (listOf(title) + tags).joinToString(" ").lowercase(Locale.US)
        val catLow = category.trim().lowercase(Locale.US)
        val combined = "$titleAndTags $catLow".trim()

        // Explicit title/tag signal takes precedence over mismatched category tags
        if (bioTerms.any { it in titleAndTags }) return CompanionSubject.BIOLOGY
        if (organicTerms.any { it in titleAndTags }) return CompanionSubject.ORGANIC_CHEMISTRY
        if (inorganicChemTerms.any { it in titleAndTags }) return CompanionSubject.INORGANIC_CHEMISTRY
        if (physicalChemTerms.any { it in titleAndTags }) return CompanionSubject.PHYSICAL_CHEMISTRY
        if (codingTerms.any { it in titleAndTags }) return CompanionSubject.IP_CODING
        if (mathsTerms.any { it in titleAndTags }) return CompanionSubject.MATHS
        if (physicsTerms.any { it in titleAndTags }) return CompanionSubject.PHYSICS

        // Category/subject hints next
        return when {
            "bio" in catLow || "botan" in catLow || "zool" in catLow -> CompanionSubject.BIOLOGY
            "organic" in catLow -> CompanionSubject.ORGANIC_CHEMISTRY
            "inorganic" in catLow -> CompanionSubject.INORGANIC_CHEMISTRY
            "physical chem" in catLow || "chem" in catLow || "chem" in combined -> CompanionSubject.PHYSICAL_CHEMISTRY
            "informatic" in catLow || "comp" in catLow || "cod" in catLow || catLow == "ip" -> CompanionSubject.IP_CODING
            "math" in catLow -> CompanionSubject.MATHS
            "phys" in catLow -> CompanionSubject.PHYSICS
            else -> CompanionSubject.PHYSICS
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

data class WhiteboardEdge(
    val from: String,
    val to: String,
    val relation: String
)

data class WhiteboardStep(
    val badge: String,
    val title: String,
    val diagramKind: WhiteboardDiagramKind,
    val formula: String,
    val callout: String,
    val gate: SocraticGate,
    val diagramNodes: List<String> = emptyList(),
    val edges: List<WhiteboardEdge> = emptyList(),
    val examTrap: String = ""
)

data class WhiteboardDeck(
    val id: String,
    val subject: String,
    val title: String,
    val steps: List<WhiteboardStep>,
    val source: String = "offline"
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

    /**
     * Strict non-empty node validation: guarantees every rendered diagram box
     * receives a concise, non-blank label and never displays `[ ] — [ ] — [ ]`.
     */
    fun validateDiagramNodes(
        nodes: List<String>,
        subject: CompanionSubject = CompanionSubject.PHYSICS
    ): List<String> {
        val fallback = subject.fallbackNodes
        return (0 until 3).map { idx ->
            val candidate = nodes.getOrNull(idx)?.trim().orEmpty()
            if (candidate.isNotBlank()) candidate else fallback[idx]
        }
    }

    fun hasAllNonEmptyNodes(deck: WhiteboardDeck): Boolean =
        deck.steps.isNotEmpty() && deck.steps.all { step ->
            step.diagramNodes.size >= 3 && step.diagramNodes.all { it.isNotBlank() }
        }

    private fun normalizedDeck(
        id: String,
        subject: CompanionSubject,
        title: String,
        steps: List<WhiteboardStep>,
        source: String = "offline"
    ): WhiteboardDeck = WhiteboardDeck(
        id = id,
        subject = subject.displayName,
        title = title,
        steps = steps.map { step ->
            step.copy(diagramNodes = validateDiagramNodes(step.diagramNodes, subject))
        },
        source = source
    )

    private val rotationalDeck = normalizedDeck(
        id = "torque-equilibrium",
        subject = CompanionSubject.PHYSICS,
        title = "Rotational Torque & Rolling Condition",
        steps = listOf(
            WhiteboardStep(
                badge = "Step 1 · Visual Setup",
                title = "Free-Body Diagram on an Incline",
                diagramKind = WhiteboardDiagramKind.INCLINE,
                diagramNodes = listOf("mg sin(theta)", "Static Friction f_s", "Pure Rolling v = wR"),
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
                diagramNodes = listOf("Torque = f_s * R", "I * alpha Coupling", "Linear a = alpha * R"),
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
                diagramNodes = listOf("Sphere (k^2/R^2 = 2/5)", "Cylinder (1/2)", "Ring (1)"),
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

    private val gaussDeck = normalizedDeck(
        id = "gauss-law",
        subject = CompanionSubject.PHYSICS,
        title = "Electrostatics · Gauss Law Symmetry",
        steps = listOf(
            WhiteboardStep(
                badge = "Step 1 · Gaussian Surface",
                title = "Pick Symmetry Where |E| Is Constant",
                diagramKind = WhiteboardDiagramKind.SPHERE,
                diagramNodes = listOf("+Q Enclosed", "Gaussian Surface", "Flux = Q / eps_0"),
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
                diagramNodes = listOf("Inside: E ~ r", "Surface: Peak kQ/R^2", "Outside: E ~ 1/r^2"),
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

    private val integrationDeck = normalizedDeck(
        id = "kings-property",
        subject = CompanionSubject.MATHS,
        title = "Definite Integration · King Property",
        steps = listOf(
            WhiteboardStep(
                badge = "Step 1 · Reflection Trick",
                title = "Mirror Limits with x -> (a + b - x)",
                diagramKind = WhiteboardDiagramKind.GRAPH,
                diagramNodes = listOf("f(x) on [a, b]", "Mirror f(a + b - x)", "2I = int 1 dx"),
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
                diagramNodes = listOf("Test f(2a - x)", "Check Odd / Even", "Collapse or Double"),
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

    private val biologyRespirationDeck = normalizedDeck(
        id = "bio-respiration",
        subject = CompanionSubject.BIOLOGY,
        title = "Breathing & Exchange of Gases (NCERT)",
        steps = listOf(
            WhiteboardStep(
                badge = "Step 1 · Physiological Pathway",
                title = "Alveolar Diffusion & Oxygen Binding",
                diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                diagramNodes = listOf("Alveolar Air", "Partial Pressure Gradient", "Oxyhemoglobin"),
                formula = "pO2: Alveoli (104 mmHg) ---> Capillary (40 mmHg)  |  Hb + 4 O2 <-> Hb(O2)4",
                callout = "Oxygen diffuses across the thin 3-layer respiratory membrane down its partial pressure gradient to form oxyhemoglobin.",
                gate = SocraticGate(
                    prompt = "In 1 line, what drives O2 diffusion from alveoli into pulmonary capillary blood?",
                    keywords = listOf("partial", "pressure", "gradient", "104", "40", "high", "low", "diffuse", "alveoli"),
                    hint = "Compare pO2 in alveolar air (104 mmHg) vs deoxygenated blood (40 mmHg).",
                    revealAnswer = "A steep partial pressure gradient (pO2 104 mmHg in alveoli vs 40 mmHg in blood) drives passive diffusion."
                )
            ),
            WhiteboardStep(
                badge = "Step 2 · NCERT Curve Check",
                title = "Bohr Effect & Dissociation Shift",
                diagramKind = WhiteboardDiagramKind.GRAPH,
                diagramNodes = listOf("High pCO2 & H+", "Right Shift of Hb", "O2 Tissue Release"),
                formula = "High pCO2 + Low pH + High Temp  --->  Right Shift (O2 Dissociation)",
                callout = "Metabolically active tissues elevate pCO2 and H+, shifting the sigmoid curve right to unload O2.",
                gate = SocraticGate(
                    prompt = "Which way does the oxygen-hemoglobin curve shift during intense exercise, and why?",
                    keywords = listOf("right", "unload", "release", "co2", "acid", "ph", "bohr", "affinity"),
                    hint = "Active muscles produce more CO2 and H+, reducing Hb affinity for O2.",
                    revealAnswer = "It shifts right (Bohr effect) because high pCO2 and H+ lower Hb affinity for O2, promoting tissue unloading."
                )
            )
        )
    )

    private fun buildBiologyDeck(cleanTitle: String): WhiteboardDeck {
        val low = cleanTitle.lowercase(Locale.US)
        if ("respirat" in low || "breath" in low || "alveol" in low || "gas" in low || "hemoglobin" in low) {
            return biologyRespirationDeck
        }
        val nodes1 = when {
            "photosynth" in low || "calvin" in low -> listOf("Photosystem II & I", "ATP & NADPH Synth", "Calvin Cycle (RuBisCO)")
            "dna" in low || "rna" in low || "transcript" in low || "genetic" in low -> listOf("DNA Template (3'->5')", "RNA Polymerase", "mRNA Transcript")
            "nephron" in low || "kidney" in low || "excret" in low -> listOf("Glomerular Filtrate", "PCT / Loop Reabsorb", "Concentrated Urine")
            "heart" in low || "cardiac" in low || "circul" in low -> listOf("SA Node Impulse", "Atrial -> Ventricular", "Systemic Aorta Flow")
            else -> listOf("Stimulus / Substrate", "Enzyme / Receptor Step", "NCERT Output")
        }
        val nodes2 = when {
            "photosynth" in low || "calvin" in low -> listOf("RuBP + CO2 Fixation", "3-PGA Reduction", "Glucose + RuBP Regen")
            "dna" in low || "rna" in low || "transcript" in low || "genetic" in low -> listOf("Promoter Binding", "5' Cap & Splicing", "Ribosome Translation")
            else -> listOf("Normal Homeostasis", "Hormonal / Feedback", "NCERT Exception")
        }
        return normalizedDeck(
            id = "bio-${low.replace(Regex("[^a-z0-9]+"), "-").take(24)}",
            subject = CompanionSubject.BIOLOGY,
            title = cleanTitle,
            steps = listOf(
                WhiteboardStep(
                    badge = "Step 1 · Physiological Pathway",
                    title = "NCERT Sequence: ${cleanTitle.take(34)}",
                    diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                    diagramNodes = nodes1,
                    formula = "${nodes1[0]}  --->  ${nodes1[1]}  --->  ${nodes1[2]}",
                    callout = "Map each biological structure, enzyme, and directional transport step strictly as stated in NCERT.",
                    gate = SocraticGate(
                        prompt = "Explain in 1 line the key biological trigger or regulatory step in this pathway.",
                        keywords = listOf("enzyme", "hormone", "receptor", "gradient", "membrane", "cell", "atp", "signal", "blood", "transport", "active", "passive", "ncert", "tissue"),
                        hint = "Name the enzyme, membrane gradient, or hormonal signal connecting the first and final node.",
                        revealAnswer = "Identify the regulatory enzyme, membrane gradient, or signaling hormone driving ${nodes1[1]} toward ${nodes1[2]}."
                    )
                ),
                WhiteboardStep(
                    badge = "Step 2 · NCERT Checkpoint",
                    title = "Feedback Control & Exam Exceptions",
                    diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                    diagramNodes = nodes2,
                    formula = "Check: Enzyme optimum, cofactor/ion & NCERT bold-line exception",
                    callout = "NEET questions hinge on exact NCERT exceptions, anatomical locations, and feedback direction.",
                    gate = SocraticGate(
                        prompt = "Name 1 NCERT exception, cofactor, or feedback trap tested in this chapter.",
                        keywords = listOf("exception", "feedback", "inhibit", "activate", "ph", "temp", "ion", "negative", "positive", "location", "ncert", "absent", "only"),
                        hint = "Think of negative feedback direction, anatomical site, or an organism/enzyme exception.",
                        revealAnswer = "Verify the exact anatomical location, cofactor/pH optimum, and negative-feedback rule from NCERT."
                    )
                )
            )
        )
    }

    private fun buildSubjectFallbackDeck(
        cleanTitle: String,
        detected: CompanionSubject
    ): WhiteboardDeck {
        val low = cleanTitle.lowercase(Locale.US)
        val slug = low.replace(Regex("[^a-z0-9]+"), "-").take(24).ifBlank { "topic" }
        return when (detected) {
            CompanionSubject.BIOLOGY -> buildBiologyDeck(cleanTitle)
            CompanionSubject.ORGANIC_CHEMISTRY -> normalizedDeck(
                id = "org-$slug",
                subject = detected,
                title = cleanTitle,
                steps = listOf(
                    WhiteboardStep(
                        badge = "Step 1 · Mechanism Flow",
                        title = "Reagent & Intermediate: ${cleanTitle.take(30)}",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Substrate + Reagent", "Carbocation / TS", "Major Product"),
                        formula = "Nucleophile / Electrophile  --->  Most Stable Intermediate  --->  Major Product",
                        callout = "Always compare +I, +M/Resonance, and hyperconjugation before choosing the reaction pathway.",
                        gate = SocraticGate(
                            prompt = "In 1 line, which electronic effect or intermediate stability decides the major product?",
                            keywords = listOf("resonance", "carbocation", "stability", "inductive", "steric", "nucleophile", "electrophile", "hyperconjugation", "leaving"),
                            hint = "Check whether resonance, hyperconjugation, or steric hindrance stabilizes the key intermediate.",
                            revealAnswer = "The pathway proceeds through the most resonance/hyperconjugation-stabilized intermediate with minimal steric clash."
                        )
                    ),
                    WhiteboardStep(
                        badge = "Step 2 · Selectivity Trap",
                        title = "Regio- & Stereochemistry Check",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Solvent / Temp", "Syn / Anti / Inversion", "Rearrangement Check"),
                        formula = "Polar Protic (SN1/E1) vs Polar Aprotic (SN2)  |  Check 1,2-Hydride Shift",
                        callout = "Test for carbocation rearrangement and Walden inversion / anti-periplanar geometry before locking answers.",
                        gate = SocraticGate(
                            prompt = "Name 1 stereochemical or rearrangement check to run before picking the product.",
                            keywords = listOf("shift", "rearrange", "inversion", "racemic", "anti", "syn", "markovnikov", "solvent", "aprotic", "protic"),
                            hint = "Ask: can the carbocation undergo a 1,2-hydride/methyl shift, or does SN2 invert configuration?",
                            revealAnswer = "Check for 1,2-hydride/methyl rearrangement in carbocations and inversion/anti geometry in concerted steps."
                        )
                    )
                )
            )
            CompanionSubject.PHYSICAL_CHEMISTRY -> normalizedDeck(
                id = "pchem-$slug",
                subject = detected,
                title = cleanTitle,
                steps = listOf(
                    WhiteboardStep(
                        badge = "Step 1 · Governing Law",
                        title = "State & Units: ${cleanTitle.take(34)}",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Initial State (P,V,T)", "Delta G / Rate Law", "Equilibrium / Yield"),
                        formula = "Check Units (K, J/mol, L-atm)  |  R = 8.314 J/mol-K vs 0.0821 L-atm/mol-K",
                        callout = "Most Physical Chemistry errors come from mismatched R constants, Celsius instead of Kelvin, or sign conventions.",
                        gate = SocraticGate(
                            prompt = "In 1 line, what sign convention or unit trap must you verify in this formula?",
                            keywords = listOf("kelvin", "unit", "sign", "joule", "atm", "log", "ln", "molar", "standard", "negative", "positive"),
                            hint = "Check temperature in Kelvin, work/heat sign convention, or R = 8.314 vs 0.0821.",
                            revealAnswer = "Convert temperature to Kelvin, match R units with pressure/energy, and verify IUPAC work/enthalpy sign."
                        )
                    ),
                    WhiteboardStep(
                        badge = "Step 2 · Approximation & Graph",
                        title = "Limiting Curves & Small-x Check",
                        diagramKind = WhiteboardDiagramKind.GRAPH,
                        diagramNodes = listOf("Low Conc / T Limit", "Slope / Intercept", "5% Approx Check"),
                        formula = "Linearize y = mx + c  |  Valid approximation when x / C < 0.05",
                        callout = "Verify whether the 5% dilution/dissociation approximation holds before skipping the quadratic.",
                        gate = SocraticGate(
                            prompt = "When must you drop the small-x approximation and solve the full quadratic?",
                            keywords = listOf("5%", "0.05", "large", "dilute", "quadratic", "comparable", "fail", "alpha"),
                            hint = "Check the ratio of dissociated x (or alpha) relative to initial concentration C.",
                            revealAnswer = "Drop the small-x shortcut whenever alpha > 5% (0.05) or concentration is very dilute."
                        )
                    )
                )
            )
            CompanionSubject.INORGANIC_CHEMISTRY -> normalizedDeck(
                id = "inorg-$slug",
                subject = detected,
                title = cleanTitle,
                steps = listOf(
                    WhiteboardStep(
                        badge = "Step 1 · Structure & Bonding",
                        title = "Electronic Config: ${cleanTitle.take(32)}",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Valence e- / Ligands", "Hybridization / CFT", "Geometry & Magnetism"),
                        formula = "Steric Number = sigma + LP  |  Strong Field Ligand -> Pairing (Low Spin)",
                        callout = "Count valence electrons and ligand field strength before predicting geometry or unpaired electrons.",
                        gate = SocraticGate(
                            prompt = "In 1 line, how do lone pairs or strong-field ligands alter geometry or spin?",
                            keywords = listOf("lone", "pair", "repulsion", "ligand", "strong", "spin", "hybrid", "unpaired", "geometry", "d-orbital"),
                            hint = "Recall VSEPR lone-pair repulsion or spectrochemical series pairing energy vs Delta_o.",
                            revealAnswer = "Lone pairs compress bond angles (VSEPR) and strong-field ligands increase Delta_o > P to force electron pairing."
                        )
                    ),
                    WhiteboardStep(
                        badge = "Step 2 · NCERT Exceptions",
                        title = "Anomalous Trends & Colour Tests",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Group Trend", "d/f Shielding Effect", "NCERT Exception"),
                        formula = "Lanthanoid Contraction / Inert Pair Effect  --->  Stability of Lower Oxidation State",
                        callout = "Heavy p-block elements favour lower oxidation states due to poor s-orbital shielding (inert pair effect).",
                        gate = SocraticGate(
                            prompt = "Name 1 periodic exception (inert pair, back-bonding, or contraction) relevant here.",
                            keywords = listOf("inert", "pair", "contraction", "shield", "back", "bonding", "size", "ionization", "exception", "oxidation"),
                            hint = "Think of inert pair effect down p-block, lanthanoid contraction, or p-pi d-pi back-bonding.",
                            revealAnswer = "Poor d/f shielding causes lanthanoid contraction and stabilizes lower oxidation states via the inert pair effect."
                        )
                    )
                )
            )
            CompanionSubject.IP_CODING -> normalizedDeck(
                id = "code-$slug",
                subject = detected,
                title = cleanTitle,
                steps = listOf(
                    WhiteboardStep(
                        badge = "Step 1 · Data & Control Flow",
                        title = "Trace Logic: ${cleanTitle.take(34)}",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Input / SQL Schema", "Filter / Loop Transform", "Output & O(n)"),
                        formula = "SQL Order: FROM -> WHERE -> GROUP BY -> HAVING -> SELECT -> ORDER BY",
                        callout = "Trace data types, index bounds, and query execution order step-by-step on a 3-row sample.",
                        gate = SocraticGate(
                            prompt = "In 1 line, why does data order or filtering BEFORE grouping matter in this logic?",
                            keywords = listOf("where", "having", "group", "filter", "before", "after", "aggregate", "complexity", "index", "loop", "null"),
                            hint = "Think about filtering individual rows before aggregation or avoiding nested O(n^2) scans.",
                            revealAnswer = "Filtering rows early (WHERE / pre-check) reduces work before aggregation or inner loops, preventing wrong totals."
                        )
                    ),
                    WhiteboardStep(
                        badge = "Step 2 · Edge-Case Audit",
                        title = "NULLs, Empty Inputs & Off-by-One",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("NULL / Empty Input", "Boundary Index [0..n-1]", "Verified Dry-Run"),
                        formula = "Guard: len == 0, NULL != 0, and range(start, stop) excludes stop",
                        callout = "Board & coding bugs hide in NULL comparisons (`IS NULL`), empty collections, and off-by-one slices.",
                        gate = SocraticGate(
                            prompt = "Name 1 edge case (NULL, empty input, or slice bound) to test before finalizing.",
                            keywords = listOf("null", "empty", "zero", "index", "bound", "slice", "duplicate", "overflow", "off-by-one", "nan"),
                            hint = "Consider how COUNT(*), NaN/NULL, or Python exclusive end-index behaves on edge inputs.",
                            revealAnswer = "Test empty/NULL rows (IS NULL), duplicate keys, and exclusive upper slice bounds on a small dry-run."
                        )
                    )
                )
            )
            CompanionSubject.MATHS -> normalizedDeck(
                id = "math-$slug",
                subject = detected,
                title = cleanTitle,
                steps = listOf(
                    WhiteboardStep(
                        badge = "Step 1 · Domain & Form",
                        title = "Structure: ${cleanTitle.take(36)}",
                        diagramKind = WhiteboardDiagramKind.GRAPH,
                        diagramNodes = listOf("Domain & Constraints", "Identity / Transform", "Exact Solution"),
                        formula = "Check Domain (denom != 0, log arg > 0, sqrt >= 0) BEFORE simplifying",
                        callout = "Always lock the domain first so algebraic squaring or log merging never introduces extraneous roots.",
                        gate = SocraticGate(
                            prompt = "In 1 line, what domain restriction or symmetry check simplifies this problem?",
                            keywords = listOf("domain", "zero", "positive", "symmetry", "odd", "even", "substitute", "identity", "root", "range"),
                            hint = "Check denominator != 0, positivity inside log/sqrt, or odd/even symmetry.",
                            revealAnswer = "Enforce domain constraints first and apply symmetry or substitution to reduce degree."
                        )
                    ),
                    WhiteboardStep(
                        badge = "Step 2 · Boundary Check",
                        title = "Endpoints & Extraneous Roots",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Candidate Roots", "Endpoint / Equality Test", "Final Solution Set"),
                        formula = "Verify endpoints (<= vs <) and substitute back into original equation",
                        callout = "JEE options intentionally include extraneous roots from squaring or missed boundary equalities.",
                        gate = SocraticGate(
                            prompt = "Name 1 boundary check to verify before locking your final answer.",
                            keywords = listOf("endpoint", "extraneous", "square", "equality", "zero", "infinity", "sign", "plug", "boundary"),
                            hint = "Think of plugging roots back in or testing open vs closed interval endpoints.",
                            revealAnswer = "Substitute candidate roots into the original equation and check open/closed boundary endpoints."
                        )
                    )
                )
            )
            CompanionSubject.PHYSICS -> normalizedDeck(
                id = "phys-$slug",
                subject = detected,
                title = cleanTitle,
                steps = listOf(
                    WhiteboardStep(
                        badge = "Step 1 · Core Model",
                        title = "First Principles: ${cleanTitle.take(32)}",
                        diagramKind = WhiteboardDiagramKind.CAUSE_EFFECT,
                        diagramNodes = listOf("Free-Body / Forces", "Conservation Law", "Target Kinematics"),
                        formula = "Identify System  --->  Check Net External Force / Torque  --->  Solve",
                        callout = "Spot whether energy, linear momentum, or angular momentum is conserved before writing equations.",
                        gate = SocraticGate(
                            prompt = "Explain in 1 line: what stays conserved or constant in this physical system?",
                            keywords = listOf("constant", "conserv", "equal", "rate", "law", "energy", "momentum", "charge", "flux", "balance", "zero"),
                            hint = "Ask what quantity does NOT change when external force or torque is zero.",
                            revealAnswer = "Identify the conserved quantity (energy, momentum, or charge) when net external impulse/flux vanishes."
                        )
                    ),
                    WhiteboardStep(
                        badge = "Step 2 · Trap Check",
                        title = "Boundary Conditions & Units",
                        diagramKind = WhiteboardDiagramKind.GRAPH,
                        diagramNodes = listOf("Limit x -> 0", "Sign & Direction", "Dimension Check"),
                        formula = "Check limits: x -> 0, x -> infinity, and dimensional consistency",
                        callout = "Exam traps live at extreme boundaries and sign flips. Verify dimensions on both sides.",
                        gate = SocraticGate(
                            prompt = "Name 1 boundary check or sign trap to verify before locking an answer.",
                            keywords = listOf("sign", "unit", "zero", "limit", "infinity", "dimension", "direction", "minus", "trap", "boundary"),
                            hint = "Think about extreme values (0 or infinity), vector direction, or dimensional consistency.",
                            revealAnswer = "Verify extreme limits (x -> 0 or infinity), vector sign convention, and dimensional equality."
                        )
                    )
                )
            )
        }
    }

    fun buildDeck(
        topicTitle: String,
        subject: String,
        tags: List<String> = emptyList()
    ): WhiteboardDeck {
        val clean = topicTitle.trim()
        val low = clean.lowercase(Locale.US)
        val detected = SubjectDetector.detect(clean, subject, tags)

        if (detected == CompanionSubject.PHYSICS) {
            if ("gauss" in low || "electrostat" in low || "flux" in low) return gaussDeck
            if ("rotat" in low || "torque" in low || "rolling" in low || clean.isBlank()) return rotationalDeck
        }
        if (detected == CompanionSubject.MATHS && ("integr" in low || "king" in low || "calculus" in low)) {
            return integrationDeck
        }
        if (detected == CompanionSubject.BIOLOGY) {
            return buildBiologyDeck(clean.ifBlank { "Biology NCERT Pathway" })
        }
        return buildSubjectFallbackDeck(clean.ifBlank { detected.displayName }, detected)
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
        return false to "Close! Tie your 1-liner to the core concept — Hint & Reveal are now unlocked."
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

    fun parseDynamicWhiteboardJson(
        rawJson: String,
        title: String,
        subject: String,
        tags: List<String> = emptyList()
    ): WhiteboardDeck? {
        val detected = SubjectDetector.detect(title, subject, tags)
        val root = SimpleJsonParser.parseObject(rawJson) ?: return null
        val schemaVersion = SimpleJsonParser.asInt(root["schemaVersion"]) ?: return null
        if (schemaVersion != 1) return null
        val rawSteps = SimpleJsonParser.asList(root["steps"]) ?: return null
        if (rawSteps.isEmpty()) return null

        val kinds = listOf(
            WhiteboardDiagramKind.CAUSE_EFFECT,
            WhiteboardDiagramKind.GRAPH,
            WhiteboardDiagramKind.CAUSE_EFFECT
        )
        val steps = mutableListOf<WhiteboardStep>()
        rawSteps.take(4).forEachIndexed { idx, item ->
            val obj = SimpleJsonParser.asObject(item) ?: return@forEachIndexed
            val stepTitle = SimpleJsonParser.asString(obj["title"]).trim()
            if (stepTitle.isBlank()) return@forEachIndexed

            val rawNodes = SimpleJsonParser.asList(obj["nodes"]).orEmpty()
            val validNodeLabels = rawNodes.mapNotNull { n ->
                val nObj = SimpleJsonParser.asObject(n)
                if (nObj != null) {
                    val nid = SimpleJsonParser.asString(nObj["id"]).trim()
                    val nLabel = SimpleJsonParser.asString(nObj["label"]).trim()
                    if (nid.isNotBlank() && nLabel.isNotBlank()) nLabel else null
                } else {
                    SimpleJsonParser.asString(n).trim().takeIf { it.isNotBlank() }
                }
            }
            if (validNodeLabels.isEmpty()) return@forEachIndexed

            val edges = SimpleJsonParser.asList(obj["edges"]).orEmpty().mapNotNull { e ->
                val eObj = SimpleJsonParser.asObject(e) ?: return@mapNotNull null
                val from = SimpleJsonParser.asString(eObj["from"]).trim()
                val to = SimpleJsonParser.asString(eObj["to"]).trim()
                val relation = SimpleJsonParser.asString(eObj["relation"]).trim().ifBlank { "leads to" }
                if (from.isNotBlank() && to.isNotBlank()) WhiteboardEdge(from, to, relation) else null
            }

            val keywords = SimpleJsonParser.asList(obj["acceptableKeywords"]).orEmpty()
                .map { SimpleJsonParser.asString(it).trim().lowercase(Locale.US) }
                .filter { it.isNotBlank() }
                .ifEmpty { listOf("because", "rate", "law", "equal", "change", "zero", "same", "gradient") }

            val explanation = SimpleJsonParser.asString(obj["explanation"]).trim()
            val examTrap = SimpleJsonParser.asString(obj["examTrap"]).trim()
            val callout = listOfNotNull(
                explanation.takeIf { it.isNotBlank() },
                examTrap.takeIf { it.isNotBlank() }?.let { "Exam Trap: $it" }
            ).joinToString(" ").ifBlank { "Trace the nodes and governing equation above." }

            val formula = SimpleJsonParser.asString(obj["keyFormulaOrPathway"]).trim()
                .ifBlank { "Core principle: $stepTitle" }

            val recallQuestion = SimpleJsonParser.asString(obj["recallQuestion"]).trim()
                .ifBlank { "Explain why this step holds in 1 line." }
            val hint = SimpleJsonParser.asString(obj["hint"]).trim()
                .ifBlank { "Focus on the governing pathway or equation above." }
            val expectedAnswer = SimpleJsonParser.asString(obj["expectedAnswer"]).trim()
                .ifBlank { "Step holds from the governing principle above." }

            steps += WhiteboardStep(
                badge = "Step ${steps.size + 1} · AI Live",
                title = stepTitle,
                diagramKind = kinds[idx % kinds.size],
                formula = formula,
                callout = callout,
                gate = SocraticGate(
                    prompt = recallQuestion,
                    keywords = keywords,
                    hint = hint,
                    revealAnswer = expectedAnswer
                ),
                diagramNodes = validateDiagramNodes(validNodeLabels, detected),
                edges = edges,
                examTrap = examTrap
            )
        }

        if (steps.isEmpty()) return null
        val conceptTitle = SimpleJsonParser.asString(root["conceptTitle"]).trim().ifBlank { title }
        return normalizedDeck(
            id = "gemini-${title.hashCode()}",
            subject = detected,
            title = conceptTitle,
            steps = steps,
            source = "gemini"
        )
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
    val blocks: List<RoadmapBlock>,
    val source: String = "offline",
    val summary: String = ""
)

data class RoadmapProgressSummary(
    val doneCount: Int,
    val totalCount: Int,
    val percent: Int,
    val nextBlock: RoadmapBlock?
)

object VideoRoadmapPlanner {

    private fun phasesFor(subject: CompanionSubject): List<Triple<String, String, String>> = when (subject) {
        CompanionSubject.BIOLOGY -> listOf(
            Triple("NCERT Core Terms & Organelles", "Map definitions, structures & NCERT lines", "Summarize this biological mechanism in 1 line without looking."),
            Triple("Physiological Pathway & Steps", "Trace substrate -> intermediate -> output flow", "Which enzyme, gradient, or hormone drives this step?"),
            Triple("NCERT Diagrams & Exceptions", "Label diagrams, cofactors & bold NCERT facts", "Name 1 NCERT exception or regulatory site from this block."),
            Triple("NEET PYQ & Assertion-Reason", "Eliminate distractors & check NCERT wording", "Which NCERT fact directly resolves the assertion trap?")
        )
        CompanionSubject.ORGANIC_CHEMISTRY -> listOf(
            Triple("Reagents & Electronic Effects", "Track +M/-M, +I/-I & steric hindrance", "Which nucleophile or electrophile drives this reaction?"),
            Triple("Mechanism & Intermediates", "Follow arrow pushing & carbocation stability", "What intermediate forms and can it rearrange?"),
            Triple("Stereo & Regioselectivity", "Check R/S inversion, syn/anti & Markovnikov", "How does stereochemistry decide the major product?"),
            Triple("Named Reactions & Conversions", "Chain multi-step synthetic pathways", "Which selective reagent prevents unwanted side products?")
        )
        CompanionSubject.PHYSICAL_CHEMISTRY -> listOf(
            Triple("System Setup & Sign Convention", "Verify state variables, units & standard states", "State the governing equation and sign convention here."),
            Triple("Derivations & Approximations", "Track ideal limits & small-x conditions", "When does the small-x approximation fail here?"),
            Triple("Graphs, Units & R Constants", "Check Kelvin, J/mol & L-atm unit swaps", "What unit conversion trap appears most in this topic?"),
            Triple("Numerical & PYQ Sprint", "Fast ratio & log estimation drills", "What ratio shortcut sped up the solved numerical?")
        )
        CompanionSubject.INORGANIC_CHEMISTRY -> listOf(
            Triple("Periodic & Bonding Basics", "Track size, electronegativity & oxidation state", "Explain the core periodic or hybridization rule in 1 line."),
            Triple("Coordination & CFT Split", "Count d-electrons, ligand strength & spin", "How does ligand strength change pairing and magnetism?"),
            Triple("NCERT Reactions & Exceptions", "Flag anomalous trends, colours & ores", "Name 1 classic NCERT exception or colour test here."),
            Triple("Direct NCERT PYQ Recall", "Rapid elimination by oxidation & stability", "Which trend exception settled the PYQ?")
        )
        CompanionSubject.MATHS -> listOf(
            Triple("Domain & Visual Intuition", "Sketch curve, check domain & symmetry", "What domain restriction or symmetry applies first?"),
            Triple("Standard Forms & Identities", "Spot algebraic substitutions & transforms", "Which substitution collapses the expression fastest?"),
            Triple("Boundary & Extraneous Traps", "Check endpoints, division by zero & squaring", "Name 1 boundary check where extraneous roots appear."),
            Triple("JEE Pattern & Shortcut Sprint", "Apply symmetry & graphical shortcuts", "What pattern signaled the fastest solution method?")
        )
        CompanionSubject.IP_CODING -> listOf(
            Triple("Spec, Types & Schema", "Check input types, keys & constraints", "What data structure or SQL key models this problem?"),
            Triple("Core Logic, Loops & Queries", "Trace clause order, joins & state updates", "Trace what changes on each loop step or query clause."),
            Triple("Edge Cases & Complexity", "Test NULLs, empty inputs & index bounds", "Name 1 edge case (NULL, empty, off-by-one) that breaks naive code."),
            Triple("Dry-Run Output & Debug", "Predict exact output & Big-O complexity", "What is the time complexity and exact dry-run output?")
        )
        CompanionSubject.PHYSICS -> listOf(
            Triple("Theory & Core Intuition", "Build mental model & free-body setup", "Summarize the core law from this chunk in 1 line."),
            Triple("Derivations & Key Formulas", "Track assumptions & boundary conditions", "Which variable cancels out or stays conserved here?"),
            Triple("Edge Cases & Exam Traps", "Spot sign flips & non-ideal conditions", "Name one common exam trap shown in this part."),
            Triple("PYQ Sprint & Mixed Drills", "Timed application & speed checks", "What was the fastest shortcut in the solved PYQ?")
        )
    }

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

    fun buildRoadmap(
        videoId: String,
        title: String,
        subject: String,
        durationSec: Int,
        tags: List<String> = emptyList()
    ): StudyRoadmap {
        val detected = SubjectDetector.detect(title, subject, tags)
        val phases = phasesFor(detected)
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
            subject = detected.displayName,
            durationSec = safeDuration,
            blocks = blocks,
            source = "offline",
            summary = "Subject-aware offline study roadmap for ${detected.displayName}"
        )
    }

    fun parseDynamicRoadmapJson(
        rawJson: String,
        videoId: String,
        title: String,
        subject: String,
        durationSec: Int,
        tags: List<String> = emptyList()
    ): StudyRoadmap? {
        val detected = SubjectDetector.detect(title, subject, tags)
        val safeDuration = durationSec.coerceAtLeast(300)
        val root = SimpleJsonParser.parseObject(rawJson) ?: return null
        val schemaVersion = SimpleJsonParser.asInt(root["schemaVersion"]) ?: return null
        if (schemaVersion != 1) return null
        val rawBlocks = SimpleJsonParser.asList(root["blocks"]) ?: return null
        if (rawBlocks.isEmpty()) return null

        val blocks = mutableListOf<RoadmapBlock>()
        var partNum = 0
        rawBlocks.take(6).forEach { item ->
            val obj = SimpleJsonParser.asObject(item) ?: return@forEach
            val bTitle = SimpleJsonParser.asString(obj["title"]).trim()
            if (bTitle.isBlank()) return@forEach
            partNum += 1
            val startSec = (SimpleJsonParser.asInt(obj["startSec"]) ?: 0).coerceIn(0, safeDuration - 30)
            val rawEnd = SimpleJsonParser.asInt(obj["endSec"]) ?: 0
            val defaultSlice = (safeDuration / rawBlocks.size.coerceAtLeast(1)).coerceAtLeast(120)
            val endSec = if (rawEnd > startSec) rawEnd.coerceAtMost(safeDuration) else (startSec + defaultSlice).coerceAtMost(safeDuration)
            val concept = SimpleJsonParser.asString(obj["concept"]).trim()
                .ifBlank { "Core concept breakdown" }
            val focusPrompt = SimpleJsonParser.asString(obj["focusPrompt"]).trim()
                .ifBlank { "Summarize this segment in 1 line without looking." }
            val baseId = SimpleJsonParser.asString(obj["id"]).trim().ifBlank { "part_$partNum" }

            blocks += RoadmapBlock(
                id = "${videoId}_$baseId",
                type = RoadmapBlockType.VIDEO_CHUNK,
                partNumber = partNum,
                title = "Part $partNum: $bTitle",
                rangeLabel = "${formatTimestamp(startSec)} – ${formatTimestamp(endSec)}",
                startSec = startSec,
                endSec = endSec,
                focusHint = concept
            )
            blocks += RoadmapBlock(
                id = "${videoId}_recall_$partNum",
                type = RoadmapBlockType.ACTIVE_RECALL,
                partNumber = partNum,
                title = "5-min Active Recall & Practice Check",
                rangeLabel = "Checkpoint #$partNum",
                startSec = endSec,
                endSec = endSec,
                focusHint = focusPrompt
            )
        }

        if (blocks.isEmpty()) return null
        val summary = SimpleJsonParser.asString(root["summary"]).trim()
            .ifBlank { "Personalized roadmap for ${detected.displayName}" }
        return StudyRoadmap(
            videoId = videoId,
            title = title,
            subject = detected.displayName,
            durationSec = safeDuration,
            blocks = blocks,
            source = "gemini",
            summary = summary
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

object AiCompanionDynamicPrompts {
    fun roadmapPrompt(
        videoId: String,
        title: String,
        channel: String,
        subject: String,
        durationSec: Int,
        currentSec: Int,
        examTarget: String,
        weakSubjects: List<String>
    ): Pair<String, String> {
        val system = "You are LOCKED-IN Study AI Planner. Return ONLY valid JSON matching schemaVersion 1 with no markdown fences."
        val weak = if (weakSubjects.isEmpty()) "None flagged" else weakSubjects.joinToString(", ")
        val safeDur = durationSec.coerceAtLeast(300)
        val user = """
            Schema: {"schemaVersion":1,"videoId":"$videoId","summary":"1-line overview","blocks":[{"id":"part_1","title":"short concept title","startSec":0,"endSec":900,"concept":"key idea","focusPrompt":"personalized recall question"}]}
            Lecture: "$title" | Channel: "${channel.ifBlank { "YouTube Educator" }}" | Subject: $subject | DurationSec: $safeDur | CurrentSec: ${currentSec.coerceAtLeast(0)}
            Student profile: Target=${examTarget.ifBlank { "JEE / NEET" }}, WeakSubjects=$weak
            Create 3 to 4 non-overlapping timestamped blocks covering 0 to $safeDur seconds.
        """.trimIndent()
        return system to user
    }

    fun whiteboardPrompt(
        title: String,
        channel: String,
        subject: String,
        currentSec: Int,
        examTarget: String,
        weakSubjects: List<String>,
        doubtText: String
    ): Pair<String, String> {
        val system = "You are LOCKED-IN Study Socratic Whiteboard Tutor. Return ONLY valid JSON matching schemaVersion 1 with no markdown fences."
        val weak = if (weakSubjects.isEmpty()) "None flagged" else weakSubjects.joinToString(", ")
        val doubt = doubtText.trim().ifBlank { "Explain this exact lecture moment clearly with 2-3 steps." }
        val user = """
            Schema: {"schemaVersion":1,"conceptTitle":"string","steps":[{"title":"string","explanation":"concise 1-2 line explanation","nodes":[{"id":"n1","label":"non-empty label"},{"id":"n2","label":"non-empty label"},{"id":"n3","label":"non-empty label"}],"edges":[{"from":"n1","to":"n2","relation":"verb"}],"keyFormulaOrPathway":"formula or pathway","examTrap":"common trap","recallQuestion":"1-line check","hint":"1-line hint","expectedAnswer":"concise answer","acceptableKeywords":["kw1","kw2"]}]}
            Topic: "$title" ($subject) | Channel: "${channel.ifBlank { "YouTube Educator" }}" | TimestampSec: ${currentSec.coerceAtLeast(0)}
            Student profile: Target=${examTarget.ifBlank { "JEE / NEET" }}, WeakSubjects=$weak
            Student doubt: "$doubt"
        """.trimIndent()
        return system to user
    }
}

/**
 * Lightweight pure-Kotlin JSON parser so JVM unit tests verify Gemini schema
 * parsing without Android framework mocks or extra dependencies.
 */
internal object SimpleJsonParser {
    fun parseObject(raw: String): Map<String, Any?>? {
        val cleaned = stripMarkdownFences(raw)
        if (cleaned.isBlank()) return null
        val start = cleaned.indexOf('{')
        if (start < 0) return null
        return try {
            val state = ParserState(cleaned, start)
            val result = state.readValue()
            result as? Map<String, Any?>
        } catch (_: Exception) {
            null
        }
    }

    fun asObject(value: Any?): Map<String, Any?>? =
        @Suppress("UNCHECKED_CAST")
        (value as? Map<String, Any?>)

    fun asList(value: Any?): List<Any?>? = value as? List<Any?>

    fun asString(value: Any?): String = when (value) {
        null -> ""
        is String -> value
        else -> value.toString()
    }

    fun asInt(value: Any?): Int? = when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull()
        else -> null
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        val closeIdx = withoutOpen.lastIndexOf("```")
        return (if (closeIdx >= 0) withoutOpen.substring(0, closeIdx) else withoutOpen).trim()
    }

    private class ParserState(private val src: String, private var idx: Int = 0) {
        fun readValue(): Any? {
            skipWs()
            if (idx >= src.length) throw IllegalArgumentException("Unexpected EOF")
            return when (src[idx]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNull()
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            idx++ // '{'
            skipWs()
            val map = linkedMapOf<String, Any?>()
            if (idx < src.length && src[idx] == '}') {
                idx++
                return map
            }
            while (idx < src.length) {
                skipWs()
                val key = readString()
                skipWs()
                if (idx >= src.length || src[idx] != ':') throw IllegalArgumentException("Expected ':'")
                idx++
                val value = readValue()
                map[key] = value
                skipWs()
                if (idx < src.length && src[idx] == ',') {
                    idx++
                } else if (idx < src.length && src[idx] == '}') {
                    idx++
                    return map
                } else {
                    throw IllegalArgumentException("Malformed object")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun readArray(): List<Any?> {
            idx++ // '['
            skipWs()
            val list = mutableListOf<Any?>()
            if (idx < src.length && src[idx] == ']') {
                idx++
                return list
            }
            while (idx < src.length) {
                list += readValue()
                skipWs()
                if (idx < src.length && src[idx] == ',') {
                    idx++
                } else if (idx < src.length && src[idx] == ']') {
                    idx++
                    return list
                } else {
                    throw IllegalArgumentException("Malformed array")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun readString(): String {
            if (src[idx] != '"') throw IllegalArgumentException("Expected '\"'")
            idx++
            val sb = StringBuilder()
            while (idx < src.length) {
                val ch = src[idx++]
                if (ch == '"') return sb.toString()
                if (ch == '\\') {
                    if (idx >= src.length) throw IllegalArgumentException("Bad escape")
                    when (val esc = src[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            val hex = src.substring(idx, (idx + 4).coerceAtMost(src.length))
                            sb.append(hex.toInt(16).toChar())
                            idx += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readBoolean(): Boolean {
            return if (src.startsWith("true", idx)) {
                idx += 4
                true
            } else if (src.startsWith("false", idx)) {
                idx += 5
                false
            } else {
                throw IllegalArgumentException("Invalid boolean")
            }
        }

        private fun readNull(): Any? {
            if (src.startsWith("null", idx)) {
                idx += 4
                return null
            }
            throw IllegalArgumentException("Invalid null")
        }

        private fun readNumber(): Number {
            val start = idx
            while (idx < src.length && src[idx] in "-0123456789.eE+") {
                idx++
            }
            val token = src.substring(start, idx)
            return token.toLongOrNull() ?: token.toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid number: $token")
        }

        private fun skipWs() {
            while (idx < src.length && src[idx].isWhitespace()) idx++
        }
    }
}
