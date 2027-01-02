package app.omkar.lockedin.nativeui.ui.onboarding

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.FirstWinOnboardingStore
import app.omkar.lockedin.nativeui.data.ProductMetricsStore
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

/**
 * First-launch setup optimized for one first win: a 5-minute focus or a scan.
 * v3.6.16 G2.3: Uses semantic RadioButton/selectable, Checkbox/toggleable, and Material 3
 * Button/OutlinedButton/TextButton controls for TalkBack and keyboard accessibility.
 */
@Composable
fun FirstWinOnboardingSheet(
    onStartFocus: () -> Unit,
    onScan: () -> Unit,
    reducedMotion: Boolean = false
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val prefs = remember(context) {
        context.getSharedPreferences(app.omkar.lockedin.nativeui.ui.home.FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)
    }
    val streams = remember(prefs) { AcademicStreams.getAllStreams(prefs) }
    var streamId by remember { mutableStateOf(streams.first().id) }
    var examYear by remember { mutableStateOf("2027") }
    var examDate by remember { mutableStateOf("") }
    var subjects by remember { mutableStateOf(streams.first().subjects.take(4)) }
    val activeStream = streams.firstOrNull { it.id == streamId } ?: streams.first()

    fun finish(action: () -> Unit) {
        FirstWinOnboardingStore.save(context, streamId, examYear, examDate, subjects)
        ProductMetricsStore.record(context, ProductMetricsStore.Event.ONBOARDING_COMPLETE)
        action()
    }

    Dialog(
        onDismissRequest = { finish {} },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(SlateElevated)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.onboarding_fw_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
            Text(
                text = stringResource(R.string.onboarding_fw_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(12.dp))

            streams.forEach { stream ->
                val selected = stream.id == streamId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (selected) palette.primary.copy(alpha = 0.18f) else SlateBorder.copy(alpha = 0.12f))
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                streamId = stream.id
                                subjects = stream.subjects.take(4)
                            }
                        )
                        .semantics { stateDescription = if (selected) "Selected" else "Not selected" }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(
                        text = stream.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) palette.primaryBright else TextSecondary
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = examYear,
                onValueChange = { examYear = it.take(4) },
                label = { Text(stringResource(R.string.onboarding_fw_exam_year)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = examDate,
                onValueChange = { examDate = it.take(10) },
                label = { Text(stringResource(R.string.onboarding_fw_exam_date)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_fw_subjects),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            activeStream.subjects.forEach { subject ->
                val checked = subject in subjects
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = checked,
                            role = Role.Checkbox,
                            onValueChange = { isChecked ->
                                subjects = if (isChecked) (subjects + subject).distinct() else subjects - subject
                            }
                        )
                        .semantics { stateDescription = if (checked) "Selected" else "Not selected" }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Text(
                        text = subject,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (checked) palette.primaryBright else TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { finish(onStartFocus) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.capture_start_focus))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { finish(onScan) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.onboarding_fw_scan))
            }
            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = { finish {} },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.onboarding_fw_skip_byok))
            }
        }
    }
}
