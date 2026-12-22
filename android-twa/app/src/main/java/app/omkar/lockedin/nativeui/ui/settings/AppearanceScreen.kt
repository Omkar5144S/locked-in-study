package app.omkar.lockedin.nativeui.ui.settings

import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.AppThemeId
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.ui.home.MascotVisibilityPrefs
import app.omkar.lockedin.nativeui.ui.theme.AdaptiveThemePrefs
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassModalBottomSheet
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.paletteForTheme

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
    val economyState by EconomyAndPetStore.state.collectAsState()
    val palette = LocalLockedInPalette.current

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
                color = palette.textPrimary,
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
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Shifts ambient background subtly from morning amber to night blue",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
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
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Remove the companion overlay from the Focus screen",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Switch(
                    checked = !mascotVisible,
                    onCheckedChange = { hidden ->
                        MascotVisibilityPrefs.setVisible(context, !hidden)
                    }
                )
            }
            Text(
                text = stringResource(R.string.appearance_theme_preview),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(AppThemeId.PREMIUM_THEMES, key = { it.id }) { themeId ->
                    val themePalette = remember(themeId) { paletteForTheme(themeId) }
                    val isActive = economyState.activeTheme == themeId
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusMd))
                            .background(themePalette.surface0)
                            .border(
                                width = if (isActive) 2.dp else 1.dp,
                                color = if (isActive) themePalette.primary else themePalette.border,
                                shape = RoundedCornerShape(Dimens.radiusMd)
                            )
                            .clickable {
                                EconomyAndPetStore.purchaseOrSelectTheme(context, themeId)
                            }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(themePalette.surface1)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Aa",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = themePalette.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(themePalette.primary)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(themePalette.accent)
                                )
                            }
                        }
                        Text(
                            text = themeId.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            color = themePalette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenThemeStore()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.appearance_browse_themes))
            }
        }
    }
}
