package app.omkar.lockedin.nativeui.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Release195AdminLogicTest {

    @Test
    fun pyqValidationRejectsShortQuestionAndMissingExamOrDifficulty() {
        val shortQ = PyqBankLogic.validateCustomQuestion(
            subject = "Physics",
            chapter = "Electrostatics",
            q = "Too short",
            opts = listOf("A", "B", "C", "D"),
            ans = 0,
            solution = "E = kq/r^2",
            trap = "Sign",
            exam = "JEE Main",
            difficulty = "medium"
        )
        assertNotNull(shortQ)

        val blankExam = PyqBankLogic.validateCustomQuestion(
            subject = "Physics",
            chapter = "Electrostatics",
            q = "Find the electric field at distance r.",
            opts = listOf("A", "B", "C", "D"),
            ans = 0,
            solution = "E = kq/r^2",
            trap = "Sign",
            exam = "",
            difficulty = "medium"
        )
        assertNotNull(blankExam)

        val valid = PyqBankLogic.validateCustomQuestion(
            subject = "Physics",
            chapter = "Electrostatics",
            q = "Find the electric field at distance r.",
            opts = listOf("A", "B", "C", "D"),
            ans = 2,
            solution = "E = kq/r^2",
            trap = "Sign",
            exam = "JEE Main",
            difficulty = "hard"
        )
        assertNull(valid)
    }

    @Test
    fun pyqSortNewestFirstOrdersByCustomTimestampDesc() {
        val q1 = PyqQuestion("custom-1000", "Physics", "Kinematics", "JEE Main", "easy", "Question one text", listOf("A", "B", "C", "D"), 0, "sol", "trap", listOf("custom"), "custom")
        val q2 = PyqQuestion("custom-3000", "Physics", "Kinematics", "JEE Main", "easy", "Question two text", listOf("A", "B", "C", "D"), 0, "sol", "trap", listOf("custom"), "custom")
        val q3 = PyqQuestion("custom-2000", "Physics", "Kinematics", "JEE Main", "easy", "Question three text", listOf("A", "B", "C", "D"), 0, "sol", "trap", listOf("custom"), "custom")

        val sorted = PyqBankLogic.sortCustomNewestFirst(listOf(q1, q2, q3))
        assertEquals(listOf("custom-3000", "custom-2000", "custom-1000"), sorted.map { it.id })
    }

    @Test
    fun channelIdExtractionHandlesRawIdAndUrls() {
        val id = "UCiGyWN6DEbnj2alu7iapuKQ"
        assertEquals(id, AdminYouTubeChannelsLogic.extractChannelId(id))
        assertEquals(id, AdminYouTubeChannelsLogic.extractChannelId("https://www.youtube.com/channel/$id"))
        assertEquals(id, AdminYouTubeChannelsLogic.extractChannelId("https://youtube.com/channel/$id?sub_confirmation=1"))
        assertNull(AdminYouTubeChannelsLogic.extractChannelId("https://www.youtube.com/@PhysicsWallah"))
        assertNull(AdminYouTubeChannelsLogic.extractChannelId(""))
    }

    @Test
    fun channelMergePrefersRemoteOnIdCollision() {
        val bundled = listOf(
            AdminYouTubeChannel("UC1111111111111111111111", "Old Name", "Physics", "hi", "bundled"),
            AdminYouTubeChannel("UC2222222222222222222222", "Channel Two", "Maths", "en", "bundled")
        )
        val remote = listOf(
            AdminYouTubeChannel("UC1111111111111111111111", "Updated Name", "Physics", "en", "firestore"),
            AdminYouTubeChannel("UC3333333333333333333333", "Channel Three", "Chemistry", "hi", "firestore")
        )
        val merged = AdminYouTubeChannelsLogic.mergeChannels(bundled, remote)
        assertEquals(3, merged.size)
        assertEquals("Updated Name", merged.first { it.id == "UC1111111111111111111111" }.name)
        assertEquals("firestore", merged.first { it.id == "UC1111111111111111111111" }.source)
    }

    @Test
    fun studyAppAllowlistRespectsYouTubeToggleAndCustomApps() {
        val protectedPkgs = setOf("app.omkar.lockedin")
        assertTrue(
            StudyAppAllowlistLogic.isPackageAllowed(
                pkg = "com.google.android.youtube",
                allowYouTube = true,
                allowPhysicsWallah = false,
                customAllowlist = emptySet(),
                protectedPackages = protectedPkgs,
                blockedPackages = emptySet(),
                isFocusing = true,
                isStrictMode = true
            )
        )
        assertFalse(
            StudyAppAllowlistLogic.isPackageAllowed(
                pkg = "com.google.android.youtube",
                allowYouTube = false,
                allowPhysicsWallah = false,
                customAllowlist = emptySet(),
                protectedPackages = protectedPkgs,
                blockedPackages = emptySet(),
                isFocusing = true,
                isStrictMode = true
            )
        )
        assertTrue(
            StudyAppAllowlistLogic.isPackageAllowed(
                pkg = "org.anki.droid",
                allowYouTube = false,
                allowPhysicsWallah = false,
                customAllowlist = setOf("org.anki.droid"),
                protectedPackages = protectedPkgs,
                blockedPackages = emptySet(),
                isFocusing = true,
                isStrictMode = true
            )
        )
    }
}
