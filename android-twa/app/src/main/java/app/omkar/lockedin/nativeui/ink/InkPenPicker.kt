package app.omkar.lockedin.nativeui.ink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * Compact 6-pen picker bar with color swatch row (including theme primary/bright/dim
 * and Warm Ember option) and width slider.
 */
@Composable
fun InkPenPickerBar(
    selectedStyle: PenStyle,
    onStyleChange: (PenStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val swatches = listOf(
        palette.primary,
        palette.primaryBright,
        palette.primaryDim,
        Color(AccentChoices.WARM_EMBER_FALLBACK_PRIMARY),
        palette.textPrimary,
        Color(0xFF00F5D4L),
        Color(0xFFFACC15L),
        Color(0xFFFF5C72L),
        Color(0xFF34D399L)
    ).distinct()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface, RoundedCornerShape(12.dp))
            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: 6 pen type buttons.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PenStyle.allTypes.forEach { penType ->
                val isSelected = selectedStyle.type == penType
                val icon = penIconFor(penType)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) palette.primaryDim else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) palette.primaryBright else palette.border,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            if (penType == PenType.ERASER && selectedStyle.type == PenType.ERASER) {
                                onStyleChange(selectedStyle.copy(eraserMode = selectedStyle.eraserMode.toggle()))
                            } else {
                                onStyleChange(PenStyle.presetFor(penType, selectedStyle.color))
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(penType.labelResId),
                        tint = if (isSelected) palette.primaryBright else palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = stringResource(penType.labelResId),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) palette.primaryBright else palette.textPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (penType == PenType.ERASER && isSelected) {
                            Text(
                                text = stringResource(selectedStyle.eraserMode.labelResId),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Row 2: Color swatches.
        if (selectedStyle.type != PenType.ERASER) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ink_color_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                swatches.forEach { swatchColor ->
                    val isSelected = selectedStyle.color == swatchColor
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) palette.textPrimary else palette.border,
                                shape = CircleShape
                            )
                            .clickable {
                                onStyleChange(selectedStyle.copy(color = swatchColor))
                            }
                    )
                }
            }
        }

        // Row 3: Width slider.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.ink_width_label),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Slider(
                value = selectedStyle.baseWidthDp,
                onValueChange = { nextWidth ->
                    onStyleChange(selectedStyle.copy(baseWidthDp = nextWidth))
                },
                valueRange = if (selectedStyle.type == PenType.HIGHLIGHTER || selectedStyle.type == PenType.ERASER) {
                    6f..28f
                } else {
                    0.8f..10f
                },
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${String.format(java.util.Locale.US, "%.1f", selectedStyle.baseWidthDp)}dp",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary
            )
        }
    }
}

private fun penIconFor(type: PenType): ImageVector = when (type) {
    PenType.BALLPOINT -> Icons.Rounded.Create
    PenType.FOUNTAIN -> Icons.Rounded.Gesture
    PenType.PENCIL -> Icons.Rounded.Edit
    PenType.HIGHLIGHTER -> Icons.Rounded.BorderColor
    PenType.MARKER -> Icons.Rounded.Brush
    PenType.ERASER -> Icons.Rounded.AutoFixHigh
}
