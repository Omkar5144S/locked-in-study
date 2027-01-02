package app.omkar.lockedin.nativeui.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

/**
 * v3.6.13 G2 + v3.6.17 G2: Settings -> Privacy -> Data & Storage disclosure.
 * Explains local-first storage, optional encrypted sync, exports, and BYOK key handling.
 */
object DataDisclosureCopy {
    const val SUMMARY =
        "Your notes are stored locally. If you enable account sync, data is encrypted and synced. You can export all data anytime."
    const val TITLE = "Data & Storage"
    const val EXPORT_ALL_BUTTON = "Export All Data"
    const val LOCAL_HEADING = "Stored on this device"
    const val LOCAL_BODY =
        "Notes, notebooks, recordings, transcripts, study history, preferences, and locked-note artifacts are stored on this device first."
    const val SYNC_HEADING = "Only if you enable account sync"
    const val SYNC_BODY =
        "When you sign in and turn on sync, study data is transmitted over HTTPS/TLS and stored in Firebase Firestore under your user ID. Sync is optional and can be turned off or signed out at any time."
    const val EXPORT_HEADING = "Export and delete anytime"
    const val EXPORT_BODY =
        "Use Settings -> Backup & Data to export your data. Delete individual items, clear local data, or delete your account whenever you choose."
    const val BYOK_HEADING = "AI API keys (BYOK)"
    const val BYOK_BODY =
        "Your AI provider keys are stored only on-device in encrypted storage. They are never included in exports, logs, crash reports, or cloud backups, and never uploaded to us."
    const val LOCKED_HEADING = "Locked notes"
    const val LOCKED_BODY =
        "Locked-note transcripts, audio paths, recognized text, and content are encrypted at rest. Covers, thumbnails, and search snippets are redacted."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataDisclosureScreen(
    onBack: () -> Unit,
    onExportAllData: () -> Unit = {}
) {
    GlassModalBottomSheet(onDismissRequest = onBack) {
        DataDisclosureContent(onExportAllData = onExportAllData)
    }
}

@Composable
fun DataDisclosureContent(
    modifier: Modifier = Modifier,
    onExportAllData: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.space5, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = DataDisclosureCopy.TITLE,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = DataDisclosureCopy.SUMMARY,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
        Button(
            onClick = onExportAllData,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Export all local study data and backups"
                }
        ) {
            Text(DataDisclosureCopy.EXPORT_ALL_BUTTON)
        }
        DisclosureRow(DataDisclosureCopy.LOCAL_HEADING, DataDisclosureCopy.LOCAL_BODY)
        DisclosureRow(DataDisclosureCopy.SYNC_HEADING, DataDisclosureCopy.SYNC_BODY)
        DisclosureRow(DataDisclosureCopy.EXPORT_HEADING, DataDisclosureCopy.EXPORT_BODY)
        DisclosureRow(DataDisclosureCopy.BYOK_HEADING, DataDisclosureCopy.BYOK_BODY)
        DisclosureRow(DataDisclosureCopy.LOCKED_HEADING, DataDisclosureCopy.LOCKED_BODY)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "No account is required for core features. Last updated: January 1, 2027",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun DisclosureRow(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}
