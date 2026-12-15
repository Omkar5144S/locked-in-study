package app.omkar.lockedin.nativeui.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.home.MascotVisibilityPrefs
import app.omkar.lockedin.nativeui.ui.theme.AdaptiveThemePrefs
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    onOpenThemeStore: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val adaptiveFlow by AdaptiveThemePrefs.enabledFlow.collectAsState()
    val adaptiveOn = remember(context, adaptiveFlow) {
        adaptiveFlow ?: AdaptiveThemePrefs.isEnabled(context)
    }
    val mascotVisibleFlow by MascotVisibilityPrefs.visibleFlow.collectAsState()
    val mascotVisible = remember(context, mascotVisibleFlow) {
        mascotVisibleFlow ?: MascotVisibilityPrefs.isVisible(context)
    }

    GlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Adaptive time-of-day background",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Shifts ambient background subtly from morning amber to night blue",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = adaptiveOn,
                    onCheckedChange = { enabled ->
                        AdaptiveThemePrefs.setEnabled(context, enabled)
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Hide mascot",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Remove the companion overlay from the Focus screen",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = !mascotVisible,
                    onCheckedChange = { hidden ->
                        MascotVisibilityPrefs.setVisible(context, !hidden)
                    }
                )
            }
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenThemeStore()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Browse Themes")
            }
        }
    }
}
