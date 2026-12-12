package app.omkar.lockedin.nativeui.ui.theme
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared component primitives used by every screen pass (Rooms, Notes, Focus,
 * Companion). Building screens on these keeps the design system in one place
 * and makes the E6/E11/E5 fixes consistent.
 */

/** How strong the optional card glow should be. */
enum class CardGlow { NONE, SUBTLE, STRONG }

/** A surface card: background + border + radius, with optional glow. */
@Composable
fun LockedInCard(
    modifier: Modifier = Modifier,
    radius: Dp = Dimens.radiusMd,
    borderColor: Color = SlateBorder,
    borderWidth: Dp = 1.dp,
    surfaceColor: Color = SlateSurface,
    glow: CardGlow = CardGlow.NONE,
    content: @Composable () -> Unit
) {
    val glowBrush = when (glow) {
        CardGlow.SUBTLE -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(IndigoPrimary.copy(alpha = 0.08f), IndigoPrimary.copy(alpha = 0f))
        )
        CardGlow.STRONG -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(IndigoBright.copy(alpha = 0.16f), IndigoBright.copy(alpha = 0f))
        )
        CardGlow.NONE -> null
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(surfaceColor)
            .border(borderWidth, borderColor, RoundedCornerShape(radius))
            .then(if (glowBrush != null) Modifier.background(glowBrush) else Modifier)
    ) {
        content()
    }
}

/** A pill-shaped chip, selected or unselected. */
@Composable
fun LockedInChip(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(if (selected) IndigoPrimary else SlateElevated)
            .border(1.dp, if (selected) IndigoBright else SlateBorder, RoundedCornerShape(Dimens.radiusPill))
            .padding(horizontal = Dimens.space3, vertical = Dimens.space1)
            .heightIn(min = 40.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Dimens.space1)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = TextPrimary, modifier = androidx.compose.ui.Modifier.size(16.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextSecondary,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal
        )
    }
}

/** Primary / secondary / ghost button with a minimum 44 dp touch target. */
@Composable
fun LockedInButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    variant: ButtonVariant = ButtonVariant.Primary,
    content: @Composable () -> Unit
) {
    val haptics = rememberLockedInHaptics()
    Button(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        onClick = { haptics.confirm(); onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(Dimens.radiusMd),
        colors = when (variant) {
            ButtonVariant.Primary -> ButtonDefaults.buttonColors(
                containerColor = if (enabled) IndigoPrimary else IndigoDim,
                contentColor = TextPrimary
            )
            ButtonVariant.Secondary -> ButtonDefaults.buttonColors(
                containerColor = if (enabled) SlateElevated else SlateBorder,
                contentColor = TextPrimary
            )
            ButtonVariant.Ghost -> ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = if (enabled) IndigoPrimary else TextMuted
            )
        }
    ) {
        content()
    }
}

enum class ButtonVariant { Primary, Secondary, Ghost }

/** A section header: title text with an optional trailing action. */
@Composable
fun LockedInSectionHeader(
    modifier: Modifier = Modifier,
    title: String,
    action: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Dimens.space3)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
        )
        if (action != null) {
            Spacer(modifier = Modifier.weight(1f))
            action()
        }
    }
}

