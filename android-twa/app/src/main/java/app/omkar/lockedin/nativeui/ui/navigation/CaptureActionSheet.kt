package app.omkar.lockedin.nativeui.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassSheetScaffold
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.momentumPress

/** Center Capture action: four entry points, no sixth destination. */
@Composable
fun CaptureActionSheet(
    onDismiss: () -> Unit,
    onScan: () -> Unit,
    onNewNote: () -> Unit,
    onAskDoubt: () -> Unit,
    onStartFocus: () -> Unit,
    expanded: Boolean = false,
    reducedMotion: Boolean = false,
    onMasteryCapture: () -> Unit = {}
) {
    val palette = LocalLockedInPalette.current
    GlassSheetScaffold(
        onDismissRequest = onDismiss,
        expanded = expanded,
        reducedMotion = reducedMotion
    ) {
        Text(
            text = stringResource(R.string.today_capture),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.padding(bottom = Dimens.space2)
        )
        CaptureRow(R.string.capture_scan, Icons.Rounded.AddCircle, reducedMotion) { onScan(); onDismiss() }
        CaptureRow(R.string.capture_new_note, Icons.Rounded.EditNote, reducedMotion) { onNewNote(); onDismiss() }
        CaptureRow(R.string.capture_ask_doubt, Icons.Rounded.Psychology, reducedMotion) { onAskDoubt(); onDismiss() }
        CaptureRow(R.string.capture_start_focus, Icons.Rounded.Timer, reducedMotion) { onStartFocus(); onDismiss() }
        // R2 Mastery Loop entry: universal capture hub (photo/PDF/paste/type).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusSm))
                .background(SlateBorder.copy(alpha = 0.14f))
                .momentumPress(reducedMotion = reducedMotion)
                .clickable { onMasteryCapture(); onDismiss() }
                .padding(horizontal = Dimens.space3, vertical = Dimens.space3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Rounded.AddCircle, contentDescription = null, tint = palette.primaryBright) // decorative
            Spacer(Modifier.padding(horizontal = Dimens.space2))
            Text(text = "Mastery Capture", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Spacer(Modifier.height(Dimens.space2))
    }
}

@Composable
private fun CaptureRow(
    labelRes: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(SlateBorder.copy(alpha = 0.14f))
            .momentumPress(reducedMotion = reducedMotion)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.space3, vertical = Dimens.space3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = palette.primaryBright) // decorative
        Spacer(Modifier.padding(horizontal = Dimens.space2))
        Text(text = stringResource(labelRes), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}
