package app.omkar.lockedin.core.design

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure WCAG 2.1 contrast ratio utilities for verifying v3 Aurora / Prism themes.
 */
object WcagContrast {
    private fun linearize(channel: Float): Double {
        val c = channel.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    fun relativeLuminance(color: Color): Double {
        val r = linearize(color.red)
        val g = linearize(color.green)
        val b = linearize(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun meetsWcagAA(
        foreground: Color,
        background: Color,
        isLargeText: Boolean = false
    ): Boolean {
        val threshold = if (isLargeText) 3.0 else 4.5
        return contrastRatio(foreground, background) >= threshold
    }

    /** Returns whichever foreground ink (dark or light) achieves higher WCAG contrast on [background]. */
    fun bestOnColor(
        background: Color,
        darkInk: Color = Color(0xFF0D1117),
        lightInk: Color = Color(0xFFFFFFFF)
    ): Color = if (contrastRatio(darkInk, background) >= contrastRatio(lightInk, background)) {
        darkInk
    } else {
        lightInk
    }
}
