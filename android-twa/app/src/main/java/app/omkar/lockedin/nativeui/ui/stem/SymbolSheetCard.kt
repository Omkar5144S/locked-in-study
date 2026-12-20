package app.omkar.lockedin.nativeui.ui.stem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * M12: Quick-reference STEM Symbol Sheet card for the Study tab.
 */
@Composable
fun SymbolSheetCard(modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val entries = remember {
        listOf(
            "Physics" to "F = ma · v = u + at · τ = r×F · E = hν · Φ = B·A",
            "Chemistry" to "PV = nRT · ΔG = ΔH - TΔS · E = E° - (0.059/n)log Q · pH = -log[H⁺]",
            "Maths" to "∫xⁿ dx = xⁿ⁺¹/(n+1) · sin²θ + cos²θ = 1 · e^(iπ) + 1 = 0",
            "Constants" to "g = 9.81 m/s² · c = 3×10⁸ m/s · h = 6.626×10⁻³⁴ J·s · R = 8.314"
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Symbol Sheet",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide" else "Quick ref")
                }
            }
            if (expanded) {
                entries.forEach { (label, formula) ->
                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = formula,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            } else {
                Text(
                    text = "Physics, Chemistry, Maths formulas & constants",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
