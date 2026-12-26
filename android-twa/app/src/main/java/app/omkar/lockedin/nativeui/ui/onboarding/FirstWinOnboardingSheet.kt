package app.omkar.lockedin.nativeui.ui.onboarding

import app.omkar.lockedin.nativeui.haptics.hapticClickable

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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

/** First-launch setup optimized for one first win: a 5-minute focus or a scan. */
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
                Text(
                    text = stream.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) palette.primaryBright else TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (selected) palette.primary.copy(alpha = 0.18f) else SlateBorder.copy(alpha = 0.12f))
                        .hapticClickable {
                            streamId = stream.id
                            subjects = stream.subjects.take(4)
                        }
                        .padding(10.dp)
                )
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
            subjects.forEach { subject ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .hapticClickable {
                            subjects = if (subject in subjects) subjects - subject else subjects + subject
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = if (subject in subjects) "✓ $subject" else "○ $subject",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (subject in subjects) palette.primaryBright else TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.capture_start_focus),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryBright,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.primary.copy(alpha = 0.2f))
                    .hapticClickable { finish(onStartFocus) }
                    .padding(12.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.onboarding_fw_scan),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(SlateBorder.copy(alpha = 0.16f))
                    .hapticClickable { finish(onScan) }
                    .padding(12.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.onboarding_fw_skip_byok),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .hapticClickable { finish {} }
                    .padding(8.dp)
            )
        }
    }
}
