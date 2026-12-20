package app.omkar.lockedin.nativeui.ocr

import app.omkar.lockedin.nativeui.data.PyqQuestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PyqAutoClassifierTest {

    @Test
    fun classifiesPhysicsChemistryAndMathsByKeywords() {
        val phy = PyqAutoClassifier.classify("A block of mass m slides down an incline with friction and tension in pulley.")
        assertEquals("Physics", phy.subject)
        assertEquals("Laws of Motion", phy.chapter)
        assertTrue(phy.confidence >= 0.7f)

        val chem = PyqAutoClassifier.classify("Calculate the cell emf using the Nernst equation and electrode potential.")
        assertEquals("Chemistry", chem.subject)
        assertEquals("Electrochemistry", chem.chapter)

        val math = PyqAutoClassifier.classify("Find the eccentricity and chord length of the ellipse.")
        assertEquals("Maths", math.subject)
        assertEquals("Coordinate Geometry", math.chapter)
    }

    @Test
    fun validatesIncompleteAndValidQuestions() {
        val bad = PyqQuestion(
            id = "bad1",
            subject = "General",
            chapter = "Unclassified",
            exam = "JEE Main",
            difficulty = "easy",
            q = "Short?",
            opts = listOf("Only one"),
            ans = 2,
            solution = "",
            trap = "",
            tags = emptyList(),
            source = "ocr"
        )
        val badRes = PyqAutoClassifier.validate(bad)
        assertFalse(badRes.isValid)
        assertTrue(badRes.issues.size >= 4)

        val good = bad.copy(
            id = "ok1",
            subject = "Physics",
            chapter = "Kinematics",
            q = "A particle moves with constant acceleration of 2 m/s^2 from rest. Find velocity at 5 s.",
            opts = listOf("5 m/s", "10 m/s", "15 m/s", "20 m/s"),
            ans = 1
        )
        assertTrue(PyqAutoClassifier.validate(good).isValid)
    }
}
