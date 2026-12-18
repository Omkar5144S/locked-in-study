package app.omkar.lockedin.core.model

enum class SubjectAmbientTheme(
    val displayName: String,
    val primaryHex: Long,
    val secondaryHex: Long
) {
    PHYSICS("Physics", 0xFF38BDF8, 0xFF6366F1),
    CHEMISTRY("Chemistry", 0xFF10B981, 0xFF14B8A6),
    MATHS("Mathematics", 0xFFF59E0B, 0xFFFB923C),
    BIOLOGY("Biology", 0xFFEC4899, 0xFFA855F7),
    GENERAL("General", 0xFF818CF8, 0xFF22D3EE)
}

fun resolveSubjectAmbientTheme(rawSubject: String?): SubjectAmbientTheme {
    val normalized = rawSubject?.trim()?.lowercase().orEmpty()
    return when {
        normalized.contains("phys") -> SubjectAmbientTheme.PHYSICS
        normalized.contains("chem") || normalized.contains("organic") || normalized.contains("inorganic") ->
            SubjectAmbientTheme.CHEMISTRY
        normalized.contains("math") || normalized.contains("calc") || normalized.contains("algebra") ->
            SubjectAmbientTheme.MATHS
        normalized.contains("bio") || normalized.contains("botany") || normalized.contains("zoology") ->
            SubjectAmbientTheme.BIOLOGY
        else -> SubjectAmbientTheme.GENERAL
    }
}
