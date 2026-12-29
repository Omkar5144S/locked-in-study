package app.omkar.lockedin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RulesSecurityTest {
    private fun loadRules(): String {
        val candidates = listOf(
            File("../firestore.rules"),
            File("firestore.rules"),
            File("../../firestore.rules")
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun rulesHaveBalancedBracesAndVersion2() {
        val rules = loadRules()
        assertTrue(rules.startsWith("rules_version = '2';"))
        val open = rules.count { it == '{' }
        val close = rules.count { it == '}' }
        assertEquals("firestore.rules braces must balance", open, close)
    }

    @Test
    fun roomsHaveNoUnauthBypass() {
        val rules = loadRules()
        val roomsStart = rules.indexOf("match /rooms/{roomId}")
        val doubtsStart = rules.indexOf("match /doubts/{doubtId}")
        assertTrue(roomsStart > 0 && doubtsStart > roomsStart)
        val roomsBlock = rules.substring(roomsStart, doubtsStart)
        assertFalse("Must not contain !isAuthenticated() bypass", roomsBlock.contains("!isAuthenticated()"))
        assertFalse("Room read must not be public if true", roomsBlock.contains("allow read: if true;"))
    }

    @Test
    fun securityHardeningHelpersAndRulesExist() {
        val rules = loadRules()
        assertTrue(rules.contains("function isValidEconomyOnCreate("))
        assertTrue(rules.contains("function isValidNativePresence("))
        assertTrue(rules.contains("function isValidPublicProfile("))
        assertTrue(rules.contains("function isValidFriendRequest("))
        assertTrue(rules.contains("function isValidGuild("))
        assertTrue(rules.contains("function isValidGuildInvite("))
        assertTrue(rules.contains("function isValidGuildMemberCreate("))
        assertTrue(rules.contains("function isRoomMemberFast("))
        assertTrue(rules.contains("match /exam_demand/{examId}"))
        assertTrue(rules.contains("allow create: if isAuthenticated() &&"))
        assertTrue(rules.contains("joinedViaCode"))
    }

    @Test
    fun preservedSyncCollectionsRemainIntact() {
        val rules = loadRules()
        assertTrue(rules.contains("'pyq_attempts'"))
        assertTrue(rules.contains("'body_checkins'"))
        assertTrue(rules.contains("'cards'"))
        assertTrue(rules.contains("'student_context'"))
        assertTrue(rules.contains("'lecture_checkpoints'"))
        assertTrue(rules.contains("match /economy/{docId}"))
    }
}
