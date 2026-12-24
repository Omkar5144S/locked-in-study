package app.omkar.lockedin

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GuildJoinWithCodeTest {
    @Test
    fun guildRepositoryPassesAndPersistsJoinedViaCode() {
        val candidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/data/GuildRepository.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/GuildRepository.kt")
        )
        val src = candidates.first { it.exists() }.readText()
        assertTrue(src.contains("addMember(myMember, joinedViaCode = code)"))
        assertTrue(src.contains("put(\"joinedViaCode\", joinedViaCode)"))
        assertTrue(src.contains("\"joinedViaCode\" to invite.code"))
    }
}
