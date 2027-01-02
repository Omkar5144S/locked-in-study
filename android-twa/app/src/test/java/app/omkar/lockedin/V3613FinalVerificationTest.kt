package app.omkar.lockedin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class V3613FinalVerificationTest {
    private fun repositoryRoot(): File {
        var current = File(System.getProperty("user.dir")).canonicalFile
        while (true) {
            if (File(current, "docs/PRIVACY_POLICY.md").isFile) return current
            current = current.parentFile ?: error("Could not locate repository root")
        }
    }

    @Test
    fun `privacy policy file exists`() {
        val content = File(repositoryRoot(), "docs/PRIVACY_POLICY.md").readText()
        assertTrue("Must mention local-first", content.contains("Local-First Storage"))
        assertTrue("Must mention no tracking", content.contains("No Tracking"))
    }

    @Test
    fun `terms of service file exists`() {
        val content = File(repositoryRoot(), "docs/TERMS_OF_SERVICE.md").readText()
        assertTrue("Must mention acceptance", content.contains("Acceptance"))
        assertTrue("Must mention no warranty", content.contains("No Warranty"))
    }

    @Test
    fun `tombstone GC requires 2 replica acks`() {
        val content = File(
            repositoryRoot(),
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/sync/TombstoneGarbageCollector.kt"
        ).readText()
        assertTrue(content.contains("DEFAULT_MIN_REPLICA_ACK_COUNT: Int = 2"))
    }

    @Test
    fun `economy ledger has mutation epoch guard`() {
        val content = File(
            repositoryRoot(),
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/EconomyAndPetStore.kt"
        ).readText()
        assertTrue(content.contains("mutationEpoch"))
        assertTrue(content.contains("replaceIfEpochUnchanged"))
    }

    @Test
    fun `manifest permissions are scoped to least privilege`() {
        val content = File(repositoryRoot(), "android-twa/app/src/main/AndroidManifest.xml").readText()
        // v3.6.18 G1: REQUEST_INSTALL_PACKAGES is intentionally declared for self-update only.
        assertTrue(Regex("<uses-permission[^>]+android:name=\\\"android.permission.REQUEST_INSTALL_PACKAGES\\\"").containsMatchIn(content))
        assertFalse(Regex("<uses-permission[^>]+android:name=\\\"android.permission.SYSTEM_ALERT_WINDOW\\\"").containsMatchIn(content))
    }
}
