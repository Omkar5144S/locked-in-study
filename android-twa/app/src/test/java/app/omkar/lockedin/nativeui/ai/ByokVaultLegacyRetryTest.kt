package app.omkar.lockedin.nativeui.ai

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ByokVaultLegacyRetryTest {

    @Test
    fun retryLegacyMigrationApiExistsAndIsWiredInDiagnostics() {
        val vaultCandidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ai/ByokVault.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ai/ByokVault.kt")
        )
        val vaultSrc = vaultCandidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate ByokVault.kt")
        assertTrue(vaultSrc.contains("fun retryLegacyMigration(context: Context): Boolean"))

        val settingsCandidates = listOf(
            File("src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt"),
            File("android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/settings/SettingsHub.kt")
        )
        val settingsSrc = settingsCandidates.firstOrNull { it.exists() }?.readText()
            ?: error("Could not locate SettingsHub.kt")
        assertTrue(settingsSrc.contains("ByokVault.hasUnencryptedLegacyKey(context)"))
        assertTrue(settingsSrc.contains("ByokVault.retryLegacyMigration(context)"))
    }
}
