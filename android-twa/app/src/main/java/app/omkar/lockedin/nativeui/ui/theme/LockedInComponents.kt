package app.omkar.lockedin.nativeui.ui.theme

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import app.omkar.lockedin.nativeui.haptics.rememberLockedInHaptics
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Tracks raised-layer nesting depth so screens never nest more than two raised layers. */
private val LocalRaisedDepth = staticCompositionLocalOf { 0 }

/**
 * Shared component primitives used by every screen pass (Rooms, Notes, Focus,
 * Companion). Building screens on these keeps the design system in one place
 * and makes the E6/E11/E5 fixes consistent.
 */

/** Base content plane: surface0, no shadow, 0 dp radius. */
@Composable
fun LockedInBase(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLockedInPalette.current
    Box(
        modifier = modifier.background(palette.surface0),
        content = content
    )
}

/** Raised card plane: 1 dp elevation + 0.08 white border luminance, surface1 (or surface2 when nested). */
@Composable
fun LockedInRaised(
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    active: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalLockedInPalette.current
    val depth = LocalRaisedDepth.current
    val nextDepth = (depth + 1).coerceAtMost(2)
    val surfaceColor = if (depth == 0) palette.surface1 else palette.surface2
    val borderColor = when {
        active -> palette.activeBorder
        palette.isLight -> palette.border
        else -> LockedInColors.RaisedBorderWhite
    }
    val shape = RoundedCornerShape(radius)
    CompositionLocalProvider(LocalRaisedDepth provides nextDepth) {
        Column(
            modifier = modifier
                .shadow(elevation = 1.dp, shape = shape, clip = false)
                .clip(shape)
                .background(surfaceColor)
                .border(1.dp, borderColor, shape)
        ) {
            content()
        }
    }
}

/** Overlay plane for sheets/dialogs: 8 dp elevation + scrim + 0.15 white border luminance on surface3. */
@Composable
fun LockedInOverlay(
    modifier: Modifier = Modifier,
    radius: Dp = Dimens.radiusLg,
    onDismiss: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalLockedInPalette.current
    val shape = RoundedCornerShape(radius)
    val borderColor = if (palette.isLight) palette.border else LockedInColors.OverlayBorderWhite
    val dismissModifier = if (onDismiss != null) {
        val interaction = remember { MutableInteractionSource() }
        Modifier.clickable(interactionSource = interaction, indication = null) { onDismiss() }
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LockedInColors.OverlayScrim)
            .then(dismissModifier),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = modifier
                .shadow(elevation = 8.dp, shape = shape, clip = false)
                .clip(shape)
                .background(palette.surface3)
                .border(1.dp, borderColor, shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* consume click inside overlay */ }
        ) {
            content()
        }
    }
}

/** How strong the optional card glow should be. */
enum class CardGlow { NONE, SUBTLE, STRONG }

/** A surface card: background + border + radius, with optional active state. */
@Composable
fun LockedInCard(
    modifier: Modifier = Modifier,
    radius: Dp = Dimens.radiusMd,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    surfaceColor: Color? = null,
    glow: CardGlow = CardGlow.NONE,
    content: @Composable () -> Unit
) {
    val palette = LocalLockedInPalette.current
    val depth = LocalRaisedDepth.current
    val resolvedSurface = surfaceColor ?: if (depth == 0) palette.surface1 else palette.surface2
    val resolvedBorder = borderColor ?: when {
        glow != CardGlow.NONE -> palette.activeBorder
        palette.isLight -> palette.border
        else -> LockedInColors.RaisedBorderWhite
    }
    val glowBrush = when (glow) {
        CardGlow.SUBTLE -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(palette.primary.copy(alpha = 0.08f), palette.primary.copy(alpha = 0f))
        )
        CardGlow.STRONG -> androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(palette.primaryBright.copy(alpha = 0.14f), palette.primaryBright.copy(alpha = 0f))
        )
        CardGlow.NONE -> null
    }
    val shape = RoundedCornerShape(radius)
    CompositionLocalProvider(LocalRaisedDepth provides (depth + 1).coerceAtMost(2)) {
        Column(
            modifier = modifier
                .shadow(elevation = 1.dp, shape = shape, clip = false)
                .clip(shape)
                .background(resolvedSurface)
                .border(borderWidth, resolvedBorder, shape)
                .then(if (glowBrush != null) Modifier.background(glowBrush) else Modifier)
        ) {
            content()
        }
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
    val palette = LocalLockedInPalette.current
    val borderColor = when {
        selected -> palette.activeBorder
        palette.isLight -> palette.border
        else -> LockedInColors.RaisedBorderWhite
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusPill))
            .background(if (selected) palette.primary else palette.surface2)
            .border(1.dp, borderColor, RoundedCornerShape(Dimens.radiusPill))
            .then(if (onClick != null) Modifier.hapticClickable { onClick() } else Modifier)
            .padding(horizontal = Dimens.space3, vertical = Dimens.space1)
            .heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Dimens.space1)
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null, // decorative
                tint = if (selected) Color.White else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else palette.textSecondary,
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
    val palette = LocalLockedInPalette.current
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
                containerColor = if (enabled) palette.primary else palette.primaryDim,
                contentColor = if (palette.isLight) Color.White else palette.textPrimary
            )
            ButtonVariant.Secondary -> ButtonDefaults.buttonColors(
                containerColor = if (enabled) palette.surface2 else palette.border,
                contentColor = palette.textPrimary
            )
            ButtonVariant.Ghost -> ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = if (enabled) palette.primary else palette.textMuted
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
    val palette = LocalLockedInPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Dimens.space3)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
        )
        if (action != null) {
            Spacer(modifier = Modifier.weight(1f))
            action()
        }
    }
}

