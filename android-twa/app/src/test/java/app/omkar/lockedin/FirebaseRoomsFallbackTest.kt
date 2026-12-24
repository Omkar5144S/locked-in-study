package app.omkar.lockedin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FirebaseRoomsFallbackTest {
    @Test
    fun joinRoomFallbackUsesTargetedRunQueryLimit1InsteadOf50DocScan() {
        val candidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt")
        )
        val src = candidates.first { it.exists() }.readText()
        assertFalse(
            "Fallback must not scan /rooms?pageSize=50",
            src.contains("/rooms?pageSize=50")
        )
        assertTrue(src.contains(":runQuery"))
        assertTrue(src.contains(".put(\"limit\", 1)"))
    }
}
