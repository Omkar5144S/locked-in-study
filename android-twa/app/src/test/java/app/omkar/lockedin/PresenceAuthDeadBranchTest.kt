package app.omkar.lockedin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class PresenceAuthDeadBranchTest {

    @Test
    fun noDuplicateTokenExpiredOrUnreachableUppercaseUserDisabled() {
        val candidates = listOf(
            File("src/main/java/app/omkar/lockedin/PresenceAuth.java"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/PresenceAuth.java")
        )
        val source = candidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate PresenceAuth.java")

        val tokenExpiredMatches = Regex("""e\.contains\("token_expired"\)""").findAll(source).count()
        assertEquals(1, tokenExpiredMatches)
        assertFalse(source.contains("""e.contains("USER_DISABLED")"""))
    }
}
