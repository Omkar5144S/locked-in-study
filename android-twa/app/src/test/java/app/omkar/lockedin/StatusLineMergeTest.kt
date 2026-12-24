package app.omkar.lockedin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StatusLineMergeTest {
    @Test
    fun statusLineUsesSingleSharedBatteryReceiver() {
        val candidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/shell/StatusLine.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/shell/StatusLine.kt")
        )
        val src = candidates.first { it.exists() }.readText()
        assertTrue(src.contains("object TimeAndBatteryProvider"))
        assertTrue(src.contains("fun rememberTimeAndBatteryState()"))
        // Only the provider registers a BroadcastReceiver with IntentFilter (not the two composables).
        val receiverCount = Regex("object\\s*:\\s*BroadcastReceiver\\(\\)").findAll(src).count()
        assertEquals("Expected single BroadcastReceiver in StatusLine.kt", 1, receiverCount)
    }
}
