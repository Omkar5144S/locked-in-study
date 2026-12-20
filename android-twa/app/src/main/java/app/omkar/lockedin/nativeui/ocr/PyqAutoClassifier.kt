package app.omkar.lockedin.nativeui.ocr

import app.omkar.lockedin.nativeui.data.PyqQuestion

data class PyqClassification(
    val subject: String,
    val chapter: String,
    val difficulty: String,
    val confidence: Float,
    val matchedKeywords: List<String>
)

data class PyqValidationResult(
    val isValid: Boolean,
    val issues: List<String>
)

/**
 * M13 & M14: Heuristic-first PYQ auto-classification (subject, chapter, difficulty, confidence)
 * and strict pre-save question validation.
 */
object PyqAutoClassifier {

    private data class ChapterRule(
        val subject: String,
        val chapter: String,
        val keywords: List<String>
    )

    private val CHAPTER_RULES = listOf(
        ChapterRule("Physics", "Units & Dimensions", listOf("dimensional", "dimension", "unit", "significant figure", "error")),
        ChapterRule("Physics", "Kinematics", listOf("velocity", "acceleration", "projectile", "displacement", "trajectory", "speed")),
        ChapterRule("Physics", "Laws of Motion", listOf("newton", "friction", "pulley", "tension", "incline", "normal force", "block")),
        ChapterRule("Physics", "Work, Energy & Power", listOf("kinetic energy", "potential energy", "work done", "spring", "collision", "momentum")),
        ChapterRule("Physics", "Rotational Motion", listOf("torque", "moment of inertia", "angular momentum", "rolling", "pivot")),
        ChapterRule("Physics", "Gravitation", listOf("gravitation", "escape velocity", "orbital", "kepler", "satellite")),
        ChapterRule("Physics", "Thermodynamics", listOf("adiabatic", "isothermal", "carnot", "entropy", "heat engine", "specific heat")),
        ChapterRule("Physics", "Electrostatics", listOf("coulomb", "gauss", "electric field", "potential", "dipole", "capacitor", "flux")),
        ChapterRule("Physics", "Current Electricity", listOf("resistor", "kirchhoff", "wheatstone", "ohm", "drift velocity", "meter bridge", "emf")),
        ChapterRule("Physics", "Magnetism & EMI", listOf("magnetic field", "lorentz", "faraday", "lenz", "inductor", "solenoid", "ampere")),
        ChapterRule("Physics", "Optics", listOf("refraction", "lens", "mirror", "prism", "interference", "diffraction", "snell", "focal length")),
        ChapterRule("Physics", "Modern Physics", listOf("photoelectric", "bohr", "de broglie", "half-life", "nuclear", "photon", "work function")),
        ChapterRule("Physics", "Semiconductors", listOf("diode", "transistor", "logic gate", "p-n junction", "zener", "rectifier")),

        ChapterRule("Chemistry", "Atomic Structure", listOf("orbital", "quantum number", "bohr radius", "heisenberg", "aufbau", "emission")),
        ChapterRule("Chemistry", "Chemical Bonding", listOf("hybridization", "vsepr", "bond order", "dipole moment", "molecular orbital", "hydrogen bond")),
        ChapterRule("Chemistry", "Chemical Thermodynamics", listOf("enthalpy", "gibbs", "hess", "entropy", "spontaneous", "bond energy")),
        ChapterRule("Chemistry", "Equilibrium", listOf("ph", "buffer", "ksp", "solubility", "le chatelier", "equilibrium constant")),
        ChapterRule("Chemistry", "Electrochemistry", listOf("nernst", "faraday", "electrode potential", "conductivity", "galvanic", "cell")),
        ChapterRule("Chemistry", "Chemical Kinetics", listOf("rate constant", "first order", "activation energy", "arrhenius", "half-life")),
        ChapterRule("Chemistry", "Solutions", listOf("molality", "molarity", "raoult", "colligative", "osmotic pressure", "vant hoff")),
        ChapterRule("Chemistry", "Coordination Compounds", listOf("ligand", "cft", "crystal field", "iupac", "chelate", "coordination number")),
        ChapterRule("Chemistry", "General Organic Chemistry", listOf("inductive", "resonance", "hyperconjugation", "carbocation", "aromatic", "nucleophile")),
        ChapterRule("Chemistry", "Hydrocarbons & Haloalkanes", listOf("sn1", "sn2", "alkene", "alkyne", "markovnikov", "benzene", "elimination")),
        ChapterRule("Chemistry", "Carbonyls & Biomolecules", listOf("aldehyde", "ketone", "aldol", "cannizzaro", "glucose", "amino acid", "tollens")),

        ChapterRule("Maths", "Sets, Relations & Functions", listOf("domain", "range", "bijective", "inverse function", "equivalence relation")),
        ChapterRule("Maths", "Quadratic Equations", listOf("roots", "discriminant", "quadratic", "sum of roots", "vieta")),
        ChapterRule("Maths", "Matrices & Determinants", listOf("matrix", "determinant", "eigen", "adjoint", "invertible", "cramer")),
        ChapterRule("Maths", "Permutations & Probability", listOf("probability", "bayes", "permutation", "combination", "binomial distribution", "variance")),
        ChapterRule("Maths", "Calculus — Limits & Derivatives", listOf("limit", "differentiable", "continuous", "derivative", "tangent", "maxima", "minima")),
        ChapterRule("Maths", "Calculus — Integrals & DE", listOf("integral", "integrate", "differential equation", "area under", "definite integral")),
        ChapterRule("Maths", "Coordinate Geometry", listOf("parabola", "ellipse", "hyperbola", "circle", "straight line", "eccentricity", "chord")),
        ChapterRule("Maths", "Vectors & 3D", listOf("dot product", "cross product", "direction cosine", "plane", "skew lines", "projection")),
        ChapterRule("Maths", "Complex Numbers", listOf("argand", "modulus", "argument", "complex", "roots of unity", "conjugate")),
        ChapterRule("Maths", "Sequences & Series", listOf("arithmetic progression", "geometric progression", "sum to n terms", "series", "harmonic"))
    )

    fun classify(questionText: String, options: List<String> = emptyList()): PyqClassification {
        val hay = (questionText + " " + options.joinToString(" ")).lowercase()
        var best: ChapterRule? = null
        var bestHits: List<String> = emptyList()

        for (rule in CHAPTER_RULES) {
            val hits = rule.keywords.filter { hay.contains(it) }
            if (hits.size > bestHits.size) {
                best = rule
                bestHits = hits
            }
        }

        val difficulty = when {
            hay.length > 260 || hay.contains("respectively") || hay.contains("statement i") || hay.contains("match list") -> "hard"
            hay.length < 110 && bestHits.size <= 1 -> "easy"
            else -> "medium"
        }

        if (best == null || bestHits.isEmpty()) {
            return PyqClassification(
                subject = "General",
                chapter = "Unclassified",
                difficulty = difficulty,
                confidence = 0.2f,
                matchedKeywords = emptyList()
            )
        }

        val confidence = (0.45f + bestHits.size * 0.18f).coerceAtMost(0.95f)
        return PyqClassification(
            subject = best.subject,
            chapter = best.chapter,
            difficulty = difficulty,
            confidence = confidence,
            matchedKeywords = bestHits
        )
    }

    fun validate(q: PyqQuestion): PyqValidationResult {
        val issues = mutableListOf<String>()
        if (q.q.trim().length < 10) issues.add("Question text is missing or too short")
        if (q.opts.size < 2) issues.add("At least 2 options are required")
        if (q.opts.any { it.trim().isEmpty() }) issues.add("Contains blank option")
        if (q.ans !in q.opts.indices) issues.add("Answer index out of range")
        if (q.chapter.trim().isEmpty() || q.chapter.equals("Unclassified", ignoreCase = true)) {
            issues.add("Chapter not assigned")
        }
        if (q.subject.trim().isEmpty() || q.subject.equals("General", ignoreCase = true)) {
            issues.add("Subject not assigned")
        }
        return PyqValidationResult(isValid = issues.isEmpty(), issues = issues)
    }
}
