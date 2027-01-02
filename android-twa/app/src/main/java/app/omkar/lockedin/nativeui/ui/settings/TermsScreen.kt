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
fun TermsScreen(onBack: () -> Unit) {
    GlassModalBottomSheet(onDismissRequest = onBack) {
        TermsContent()
    }
}

@Composable
fun TermsContent(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val assetLines = remember(context) {
        runCatching {
            context.assets.open("terms_of_service.md").bufferedReader().use { it.readLines() }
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
            text = stringResource(R.string.terms_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        if (!assetLines.isNullOrEmpty()) {
            assetLines.forEach { rawLine ->
                val line = rawLine.trim()
                when {
                    line.isEmpty() || line.startsWith("# ") || line == "---" -> Unit
                    line.startsWith("## ") -> Text(
                        text = line.removePrefix("## ").trim(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    line.startsWith("- ") -> TermsBullet(line.removePrefix("- ").replace("**", "").trim())
                    else -> TermsBullet(line.replace("**", "").trim())
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        } else {

        TermsBullet("The app is free and provided as-is, without warranties of any kind.")
        TermsBullet("Your notes, recordings and study data belong to you.")
        TermsBullet("You are responsible for content you create, sync or share.")
        TermsBullet("Do not use rooms to harass, spam or share illegal content.")
        TermsBullet("Study rooms are peer-to-peer; we do not record them.")
        TermsBullet("AI output may be inaccurate — verify formulas and solutions.")
        TermsBullet("BYOK keys stay encrypted on-device and are never uploaded to us.")
        TermsBullet("Locked notes are encrypted at rest; we cannot recover a lost passphrase.")
        TermsBullet("Sync is optional; keep backups of important data.")
        TermsBullet("Content from YouTube belongs to its creators under Google's terms.")
        TermsBullet("We are not liable for indirect or consequential damages, including data loss.")
        TermsBullet("No warranty is given on exam outcomes.")
        TermsBullet("See the full Privacy Policy in Settings -> About -> Privacy Policy.")

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Contact: omkarpatel082010@gmail.com",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
        }
    }
}

@Composable
private fun TermsBullet(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )
}