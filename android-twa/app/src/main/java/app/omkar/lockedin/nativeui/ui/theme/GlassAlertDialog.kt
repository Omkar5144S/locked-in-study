package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogProperties

/**
 * U4 rec 1: lets dialog buttons ask the wrapper to play its exit fade before the caller's
 * [GlassAlertDialog.onDismissRequest] removes the dialog from composition.
 */
val LocalGlassDialogDismiss = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * U4 rec 1: button that owns fade-out dismissal. [onClick] runs the action; closing is left to
 * the enclosing [GlassAlertDialog] so the 150ms exit animation is not skipped.
 */
@Composable
fun GlassDialogButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit = {}
) {
    val dismiss = LocalGlassDialogDismiss.current
    TextButton(
        enabled = enabled,
        onClick = {
            onClick()
            dismiss()
        }
    ) { Text(text) }
}

/**
 * S5: Uniform AlertDialog wrapper applying [DialogScaleEntry] (0.95 -> 1.0 scale + 200ms fade).
 * Drop-in replacement for Material3 AlertDialog with zero behavior changes.
 */
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    var entered by remember { mutableStateOf(false) }
    var dismissing by remember { mutableStateOf(false) }
    val currentOnDismiss by androidx.compose.runtime.rememberUpdatedState(onDismissRequest)
    LaunchedEffect(Unit) { entered = true }
    // T5: Two-phase dismiss so the exit fade actually plays before the dialog leaves composition.
    val beginDismiss: () -> Unit = {
        if (!dismissing) {
            dismissing = true
            entered = false
        }
    }
    LaunchedEffect(dismissing) {
        if (dismissing) {
            kotlinx.coroutines.delay(150L)
            currentOnDismiss()
        }
    }
    DialogScaleEntry(visible = entered) {
        CompositionLocalProvider(LocalGlassDialogDismiss provides beginDismiss) {
            AlertDialog(
                onDismissRequest = beginDismiss,
                confirmButton = confirmButton,
                modifier = modifier,
                dismissButton = dismissButton,
                icon = icon,
                title = title,
                text = text,
                shape = shape,
                containerColor = containerColor,
                iconContentColor = iconContentColor,
                titleContentColor = titleContentColor,
                textContentColor = textContentColor,
                tonalElevation = tonalElevation,
                properties = properties
            )
        }
    }
}
