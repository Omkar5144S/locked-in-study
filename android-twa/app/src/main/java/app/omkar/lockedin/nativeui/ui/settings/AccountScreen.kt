package app.omkar.lockedin.nativeui.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3 outlinedTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassSurface
import app.omkar.lockedin.nativeui.ui.theme.LockedInBase
import app.omkar.lockedin.nativeui.ui.theme.LockedInOverlay
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import androidx.compose.material3.ButtonDefaults
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import android.app.Activity
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.alertDialog
import androidx.compose.material3.outlinedTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AccountScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var confirmation by remember { mutableStateOf("") }
    var showingDeleteDialog by remember { mutableStateOf(false) }

    GlassModalBottomSheet(onDismissRequest = onBack) {
        LockedInOverlay(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.space5)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactileSheetEntrance()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.account_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                // Delete account action
                Text(
                    text = stringResource(R.string.account_delete_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrimsonAlert
                )

                // Confirmation entry
                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { confirmation = it },
                    label = { Text(stringResource(R.string.account_confirm_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors =OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CrimsonAlert,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                )

                // Delete button - primary action
                Button(
                    onClick = { showingDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                ) {
                    Text(stringResource(R.string.account_delete_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Delete confirmation dialog
    if (showingDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showingDeleteDialog = false },
            title = { Text(stringResource(R.string.account_delete_confirm_title)) },
            text = { Text(stringResource(R.string.account_delete_confirm_body, confirmation)) },
            confirmButton = {
                Button(
                    onClick = {
                        // Call Firebase accounts:delete with current id token
                        val idToken = AccountMigrationManager.getOrCreateGuestUid(context)
                        // TODO: Implement actual delete flow
                        showingDeleteDialog = false
                        onBack()
                        Toast.makeText(
                            context.applicationContext,
                            stringResource(R.string.account_deleted_toast),
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                ) {
                    Text(stringResource(R.string.account_delete_confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showingDeleteDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = SlateSurface)
                ) {
                    Text(stringResource(R.string.account_delete_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        )
    }
}