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
import androidx.compose.ui.Modifier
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

        LegalSection("What we collect")
        LegalBullet("Firebase uid and display name")
        LegalBullet("Study minutes and daily focus goal")
        LegalBullet("Streak information")
        LegalBullet("Google Drive backup data, if enabled")
        LegalBullet("Weekly review rating and optional comment")

        LegalSection("How we use your data")
        LegalBullet("Sync your study logs across your devices")
        LegalBullet("Generate AI explanations and suggestions you request")
        LegalBullet("Show progress, streak and analytics views")
        LegalBullet("Fix crashes and improve performance")
        LegalBullet("Never sold; never used for advertising")

        LegalSection("What stays on your device")
        LegalBullet("Your notes and notebooks")
        LegalBullet("Audio recordings you create")
        LegalBullet("Photos you attach")
        LegalBullet("Your preference settings")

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

        LegalSection("Google Drive backup")
        LegalBullet("Optional backup to appDataFolder")
        LegalBullet("User-initiated; no automatic sync")

        LegalSection("YouTube embedded player")
        LegalBullet("Embedded player with rel=0")
        LegalBullet("Google's terms apply")
        LegalBullet("No video content stored or logged")

        LegalSection("Third-party services")
        LegalBullet("Firebase: authentication and database")
        LegalBullet("Google Drive: optional backup")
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
            text = "Last updated: December 21, 2026",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )

        Spacer(modifier = Modifier.height(16.dp))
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