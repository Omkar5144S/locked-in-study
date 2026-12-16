package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.AppThemeId

@Composable
private fun ComponentGalleryContent() {
    val palette = LocalLockedInPalette.current
    LockedInBase(modifier = Modifier.padding(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LockedInSectionHeader(
                title = stringResource(R.string.appearance_theme_preview),
                action = {
                    LockedInChip(
                        selected = true,
                        onClick = {},
                        label = stringResource(R.string.focus_done)
                    )
                }
            )
            LockedInCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.appearance_browse_themes),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LockedInChip(
                            selected = true,
                            onClick = {},
                            label = stringResource(R.string.pyq_start_practice),
                            icon = Icons.Rounded.PlayArrow
                        )
                        LockedInChip(
                            selected = false,
                            onClick = {},
                            label = stringResource(R.string.settings_cancel)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LockedInButton(onClick = {}, variant = ButtonVariant.Primary) {
                            Text(stringResource(R.string.settings_save))
                        }
                        LockedInButton(onClick = {}, variant = ButtonVariant.Secondary) {
                            Text(stringResource(R.string.rooms_close))
                        }
                    }
                }
            }
            LockedInRaised(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text(
                    text = stringResource(R.string.usage_monthly_pdf),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
            LockedInOverlay(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Text(
                    text = stringResource(R.string.appearance_browse_themes),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
            LockedInEmptyState(
                icon = Icons.Rounded.Star,
                message = stringResource(R.string.pyq_no_attempts),
                actionLabel = stringResource(R.string.pyq_start_practice),
                onAction = {}
            )
            LockedInSkeletonList(count = 2)
        }
    }
}

@Preview(name = "Component Gallery — Dark", showBackground = true)
@Composable
fun ComponentGalleryDarkPreview() {
    LockedInTheme(activeTheme = AppThemeId.MIDNIGHT_OBSIDIAN) {
        ComponentGalleryContent()
    }
}

@Preview(name = "Component Gallery — Light", showBackground = true)
@Composable
fun ComponentGalleryLightPreview() {
    LockedInTheme(activeTheme = AppThemeId.E_INK_PAPER) {
        ComponentGalleryContent()
    }
}
