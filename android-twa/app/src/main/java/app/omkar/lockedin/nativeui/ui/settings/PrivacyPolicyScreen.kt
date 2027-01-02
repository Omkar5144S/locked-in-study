package app.omkar.lockedin.nativeui.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    GlassModalBottomSheet(onDismissRequest = onBack) {
        PrivacyPolicyContent()
    }
}

@Composable
fun PrivacyPolicyContent(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val assetLines = remember(context) {
        runCatching {
            context.assets.open("privacy_policy.md").bufferedReader().use { it.readLines() }
        }.getOrNull()
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.space5, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.privacy_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        if (!assetLines.isNullOrEmpty()) {
            assetLines.forEach { rawLine ->
                val line = rawLine.trim()
                when {
                    line.isEmpty() || line.startsWith("# ") || line == "---" -> Unit
                    line.startsWith("## ") -> LegalSection(line.removePrefix("## ").trim())
                    line.startsWith("### ") -> LegalSection(line.removePrefix("### ").trim())
                    line.startsWith("- ") -> LegalBullet(line.removePrefix("- ").replace("**", "").trim())
                    else -> LegalBullet(line.replace("**", "").trim())
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        } else {

        LegalSection("Plain-language summary")
        LegalBullet("LOCKED-IN is local-first: notes, study history, recordings and preferences are stored on your device first.")
        LegalBullet("No account is required for core study features. Sync is optional, encrypted in transit, and limited to your own Firebase account.")
        LegalBullet("You can export your data anytime and delete your data or account from Settings.")
        LegalBullet("We never sell your data or use it for advertising.")

        LegalSection("What we collect")
        LegalBullet("Firebase uid and display name (only if you sign in)")
        LegalBullet("Study minutes and daily focus goal")
        LegalBullet("Streak information")
        LegalBullet("Cloud sync/backup data, only if enabled")
        LegalBullet("Weekly review rating and optional comment")

        LegalSection("How we use your data")
        LegalBullet("Sync your study logs across your devices (per-field HLC merge)")
        LegalBullet("Generate AI explanations and suggestions you request")
        LegalBullet("Show progress, streak and analytics views")
        LegalBullet("Fix crashes and improve performance")
        LegalBullet("Never sold; never used for advertising")

        LegalSection("What stays on your device")
        LegalBullet("Your notes and notebooks (locked notes encrypt sensitive artifacts at rest)")
        LegalBullet("Audio recordings, transcripts, recognized text and audio paths")
        LegalBullet("Photos you attach")
        LegalBullet("Your preference settings and BYOK API keys (encrypted, never in exports/logs/backups)")

        LegalSection("Your rights and choices")
        LegalBullet("Access and export your data from Settings -> Backup & Data")
        LegalBullet("Disable sync or sign out at any time in Settings -> Account")
        LegalBullet("Delete your account and synced data in Settings -> Account")
        LegalBullet("Clear all local data from Settings -> Data & Storage")

        LegalSection("Camera and microphone")
        LegalBullet("Rooms feature only; never recorded")
        LegalBullet("No background audio recording")
        LegalBullet("No screen content reading")

        LegalSection("Accessibility service")
        LegalBullet("Detects distracting apps during focus sessions")
        LegalBullet("Does not read screen content")
        LegalBullet("Only active while a focus session runs")

        LegalSection("Usage statistics")
        LegalBullet("Screen time per app, stored locally")
        LegalBullet("Aggregate study session durations")
        LegalBullet("Never shared without consent")

        LegalSection("Cloud backup")
        LegalBullet("Optional backup to appDataFolder")
        LegalBullet("User-initiated; no automatic sync")

        LegalSection("YouTube embedded player")
        LegalBullet("Embedded player with rel=0")
        LegalBullet("Google's terms apply")
        LegalBullet("No video content stored or logged")

        LegalSection("Third-party services")
        LegalBullet("Firebase: authentication and database")
        LegalBullet("Cloud backup: optional backup")
        LegalBullet("AI providers (Gemini/OpenAI): your prompt is sent only when you trigger an AI action")
        LegalBullet("YouTube IFrame API: playback")

        LegalSection("Data retention")
        LegalBullet("Cloud study data is kept until you delete your account")
        LegalBullet("Feedback ratings and comments are kept until you request deletion")
        LegalBullet("Local notes and recordings stay on your device until you clear app data or uninstall")
        LegalBullet("Queued offline feedback is removed after it uploads")

        LegalSection("Delete your account and data")
        LegalBullet("Firebase account and cloud profile removed")
        LegalBullet("Room history and participant data deleted")
        LegalBullet("Leaderboard entries cleared")
        LegalBullet("Local notes preserved unless app data is also cleared")
        LegalBullet("Action: Settings, Account, Delete account")

        LegalSection("Contact")
        LegalBullet("omkarpatel082010@gmail.com")

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Last updated: January 1, 2027",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )

        Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LegalSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    )
}

@Composable
private fun LegalBullet(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = TextSecondary
    )
}
