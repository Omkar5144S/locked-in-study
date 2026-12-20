package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConceptGraphLogicTest {

    private val sampleEdges = listOf(
        ConceptGraphLogic.Edge("work_energy_power", "centre_of_mass_collisions"),
        ConceptGraphLogic.Edge("centre_of_mass_collisions", "rotational_motion"),
        ConceptGraphLogic.Edge("thermodynamics", "chemical_kinetics")
    )

    @Test
    fun prerequisitesAndDependentsResolve() {
        assertEquals(
            listOf("work_energy_power"),
            ConceptGraphLogic.prerequisitesOf("centre_of_mass_collisions", sampleEdges)
        )
        assertEquals(
            listOf("rotational_motion"),
            ConceptGraphLogic.dependentsOf("centre_of_mass_collisions", sampleEdges)
        )
    }

    @Test
    fun buildViewFlagsLowMasteryPrerequisites() {
        val view = ConceptGraphLogic.buildView(
            chapterId = "rotational_motion",
            edges = sampleEdges,
            accuracyByChapter = mapOf("centre_of_mass_collisions" to 0.25f)
        )
        assertEquals(listOf("centre_of_mass_collisions"), view.missingPrerequisites)
        assertTrue(ConceptGraphLogic.formatGapMessage(view.missingPrerequisites)!!.contains("Centre Of Mass Collisions"))
    }

    @Test
    fun noGapsWhenPrerequisiteMastered() {
        val view = ConceptGraphLogic.buildView(
            chapterId = "chemical_kinetics",
            edges = sampleEdges,
            accuracyByChapter = mapOf("thermodynamics" to 0.8f)
        )
        assertTrue(view.missingPrerequisites.isEmpty())
        assertNull(ConceptGraphLogic.formatGapMessage(view.missingPrerequisites))
    }
}
