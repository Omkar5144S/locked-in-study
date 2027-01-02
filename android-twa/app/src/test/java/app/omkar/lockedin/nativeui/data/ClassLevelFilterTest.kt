package app.omkar.lockedin.nativeui.data

import app.omkar.lockedin.data.ChapterClassCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassLevelFilterTest {
    @Test
    fun defaultsNewUsersToClass11AndHidesClass12() {
        val config = ClassLevelFilter.Config()
        assertEquals("11", config.userClass)
        assertFalse(config.showAllClasses)
        assertTrue(ClassLevelFilter.isVisible("11", config))
        assertTrue(ClassLevelFilter.isVisible("both", config))
        assertFalse(ClassLevelFilter.isVisible("12", config))
    }

    @Test
    fun showAllClassesRevealsEverything() {
        val config = ClassLevelFilter.Config(userClass = "11", showAllClasses = true)
        assertTrue(ClassLevelFilter.isVisible("12", config))
        assertTrue(ClassLevelFilter.isVisible("11", config))
        assertTrue(ClassLevelFilter.isVisible("both", config))
    }

    @Test
    fun class12UserSeesClass12AndBothOnly() {
        val config = ClassLevelFilter.Config(userClass = "12", showAllClasses = false)
        assertFalse(ClassLevelFilter.isVisible("11", config))
        assertTrue(ClassLevelFilter.isVisible("12", config))
        assertTrue(ClassLevelFilter.isVisible("both", config))
    }

    @Test
    fun infersClassFromExamTargetForExistingUsers() {
        assertEquals("12", ClassLevelFilter.inferClassFromTarget("Class 12 • JEE 2027"))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget("Class 11 • JEE 2028"))
        assertEquals("12", ClassLevelFilter.inferClassFromTarget("Class 12"))
        assertEquals("12", ClassLevelFilter.inferClassFromTarget("Dropper"))
        assertEquals("12", ClassLevelFilter.inferClassFromTarget("JEE 2027", currentYear = 2026))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget("JEE 2028", currentYear = 2026))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget("NEET 2028", currentYear = 2026))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget(""))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget(null))
    }

    @Test
    fun coachingBatchIsTrimmedAndCappedAt40Chars() {
        val long = "A".repeat(80)
        val clean = ClassLevelFilter.sanitizeCoachingBatch("  $long  ")
        assertEquals(40, clean.length)
        assertEquals("Allen DLP", ClassLevelFilter.sanitizeCoachingBatch("  Allen DLP "))
    }

    @Test
    fun chapterClassUsesCatalogAndUnknownChaptersStayVisible() {
        assertEquals("11", ClassLevelFilter.chapterClass("Physics", "Kinematics"))
        assertEquals("12", ClassLevelFilter.chapterClass("Physics", "Current Electricity"))
        assertEquals("both", ClassLevelFilter.chapterClass("Physics", "Unknown Future Chapter"))
    }

    @Test
    fun bundledCatalogHasFullSyllabusAndValidClassLevels() {
        val jee = ChapterClassCatalog.chaptersForExam("jee_main")
        val neet = ChapterClassCatalog.chaptersForExam("neet")
        assertEquals(99, jee.size)
        assertEquals(135, neet.size)
        val valid = setOf("11", "12", "both")
        assertTrue((jee + neet).all { it.classLevel in valid })
        // The original 48 JEE chapters remain present and question-backed.
        assertEquals(48, jee.count { !it.noQuestions })
        assertEquals(51, jee.count { it.noQuestions })
        assertEquals(0, neet.count { it.noQuestions })
    }

    @Test
    fun newClassPrefsAreSynced() {
        val keys = SyncSerializer.SYNCED_PREF_EXACT_KEYS
        assertTrue("user_class_level" in keys)
        assertTrue("user_coaching_batch" in keys)
        assertTrue("show_all_classes" in keys)
    }

    @Test
    fun inferClassFromTargetRespectsDynamicCurrentYear() {
        assertEquals("12", ClassLevelFilter.inferClassFromTarget("JEE 2027", currentYear = 2026))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget("JEE 2028", currentYear = 2026))
        assertEquals("12", ClassLevelFilter.inferClassFromTarget("JEE 2028", currentYear = 2027))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget("JEE 2029", currentYear = 2027))
        val calendarYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        assertEquals("12", ClassLevelFilter.inferClassFromTarget("JEE ${calendarYear + 1}"))
        assertEquals("11", ClassLevelFilter.inferClassFromTarget("JEE ${calendarYear + 2}"))
    }

    @Test
    fun filterQuestionsMatchesClassFilterForDailyAndSearch() {
        val q11 = PyqQuestion(
            id = "q11",
            subject = "Physics",
            chapter = "Kinematics",
            exam = "JEE Main",
            difficulty = "Easy",
            q = "Velocity problem",
            opts = listOf("a", "b", "c", "d"),
            ans = 0,
            solution = "",
            trap = "",
            tags = emptyList(),
            source = "bundled"
        )
        val q12 = PyqQuestion(
            id = "q12",
            subject = "Physics",
            chapter = "Current Electricity",
            exam = "JEE Main",
            difficulty = "Medium",
            q = "Resistor problem",
            opts = listOf("a", "b", "c", "d"),
            ans = 0,
            solution = "",
            trap = "",
            tags = emptyList(),
            source = "bundled"
        )
        val class11Only = ClassLevelFilter.filterQuestions(
            listOf(q11, q12),
            ClassLevelFilter.Config(userClass = "11", showAllClasses = false)
        )
        assertEquals(listOf("q11"), class11Only.map { it.id })

        val class12Only = ClassLevelFilter.filterQuestions(
            listOf(q11, q12),
            ClassLevelFilter.Config(userClass = "12", showAllClasses = false)
        )
        assertEquals(listOf("q12"), class12Only.map { it.id })

        val showAll = ClassLevelFilter.filterQuestions(
            listOf(q11, q12),
            ClassLevelFilter.Config(userClass = "11", showAllClasses = true)
        )
        assertEquals(listOf("q11", "q12"), showAll.map { it.id })
    }
}
