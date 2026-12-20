package app.omkar.lockedin.nativeui.ui.stem

/**
 * M11: Metadata catalog for 30 common JEE/NEET molecules (PubChem CC0 CIDs + formulas).
 * Note: pre-rendered 3D WebP assets are deferred pending offline RDKit/Blender build tooling.
 */
data class MoleculeEntry(
    val slug: String,
    val name: String,
    val formula: String,
    val pubChemCid: Int
)

object MoleculeCatalog {
    val ALL: List<MoleculeEntry> = listOf(
        MoleculeEntry("benzene", "Benzene", "C6H6", 241),
        MoleculeEntry("toluene", "Toluene", "C7H8", 1140),
        MoleculeEntry("phenol", "Phenol", "C6H6O", 996),
        MoleculeEntry("aniline", "Aniline", "C6H7N", 6115),
        MoleculeEntry("benzoic_acid", "Benzoic acid", "C7H6O2", 243),
        MoleculeEntry("glucose", "Glucose", "C6H12O6", 5793),
        MoleculeEntry("fructose", "Fructose", "C6H12O6", 2723872),
        MoleculeEntry("sucrose", "Sucrose", "C12H22O11", 5988),
        MoleculeEntry("atp", "ATP", "C10H16N5O13P3", 5957),
        MoleculeEntry("adp", "ADP", "C10H15N5O10P2", 6022),
        MoleculeEntry("adenine", "Adenine", "C5H5N5", 190),
        MoleculeEntry("thymine", "Thymine", "C5H6N2O2", 1135),
        MoleculeEntry("guanine", "Guanine", "C5H5N5O", 135398637),
        MoleculeEntry("cytosine", "Cytosine", "C4H5N3O", 597),
        MoleculeEntry("uracil", "Uracil", "C4H4N2O2", 1174),
        MoleculeEntry("glycine", "Glycine", "C2H5NO2", 750),
        MoleculeEntry("alanine", "Alanine", "C3H7NO2", 5950),
        MoleculeEntry("valine", "Valine", "C5H11NO2", 6287),
        MoleculeEntry("leucine", "Leucine", "C6H13NO2", 6106),
        MoleculeEntry("serine", "Serine", "C3H7NO3", 5951),
        MoleculeEntry("cysteine", "Cysteine", "C3H7NO2S", 5862),
        MoleculeEntry("palmitic_acid", "Palmitic acid", "C16H32O2", 985),
        MoleculeEntry("oleic_acid", "Oleic acid", "C18H34O2", 445639),
        MoleculeEntry("methane", "Methane", "CH4", 297),
        MoleculeEntry("ethanol", "Ethanol", "C2H6O", 702),
        MoleculeEntry("acetic_acid", "Acetic acid", "C2H4O2", 176),
        MoleculeEntry("acetone", "Acetone", "C3H6O", 180),
        MoleculeEntry("ammonia", "Ammonia", "NH3", 222),
        MoleculeEntry("water", "Water", "H2O", 962),
        MoleculeEntry("carbon_dioxide", "Carbon dioxide", "CO2", 280)
    )

    fun detectMentions(text: String): List<MoleculeEntry> {
        val lower = text.lowercase()
        return ALL.filter { entry ->
            Regex("\\b${Regex.escape(entry.name.lowercase())}\\b").containsMatchIn(lower)
        }
    }
}
