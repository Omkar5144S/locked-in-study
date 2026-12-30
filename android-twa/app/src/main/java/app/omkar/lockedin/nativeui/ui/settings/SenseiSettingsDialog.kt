package app.omkar.lockedin.nativeui.ui.settings
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.SenseiFrequency
import app.omkar.lockedin.nativeui.data.SenseiPreferences
import app.omkar.lockedin.nativeui.data.SenseiSettings
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.LockedInPalette

@Composable
fun SenseiSettingsDialog(
    palette: LockedInPalette,
    aiKeyConnected: Boolean,
    onOpenAiKeyConfig: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(SenseiPreferences.load(context)) }
    var showLocalModelDialog by remember { mutableStateOf(false) }

    if (showLocalModelDialog) {
        SenseiModelSettingsDialog(
            palette = palette,
            onDismiss = { showLocalModelDialog = false }
        )
    }

    fun save(updated: SenseiSettings) {
        settings = updated
        SenseiPreferences.update(context, updated)
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sensei", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SenseiToggleRow("Weekly plan", settings.weeklyPlanEnabled) {
                    save(settings.copy(weeklyPlanEnabled = it))
                }
                SenseiToggleRow("Cross-day patterns", settings.patternsEnabled) {
                    save(settings.copy(patternsEnabled = it))
                }
                SenseiToggleRow("Exam countdown nudges", settings.examNudgesEnabled) {
                    save(settings.copy(examNudgesEnabled = it))
                }
                SenseiToggleRow("Daily digest notification", settings.dailyDigestEnabled) {
                    save(settings.copy(dailyDigestEnabled = it))
                }
                SenseiToggleRow("Rich notifications", settings.richNotificationsEnabled) {
                    save(settings.copy(richNotificationsEnabled = it))
                }

                Text(
                    "Frequency",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SenseiFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = settings.frequency == freq,
                            onClick = { save(settings.copy(frequency = freq)) },
                            label = { Text(freq.label) }
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showLocalModelDialog = true }
                ) {
                    Text("Local AI Model (LiteRT-LM v0.21.0)")
                }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenAiKeyConfig
                ) {
                    Text(if (aiKeyConnected) "Manage AI Key (connected)" else "Configure AI Key (optional)")
                }

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        SenseiPreferences.resetSenseiState(context)
                        Toast.makeText(context, "Sensei plans and dismissals cleared", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Reset Sensei state", color = CrimsonAlert)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun SenseiToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
