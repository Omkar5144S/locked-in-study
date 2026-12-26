package app.omkar.lockedin.nativeui.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.FormulaSprintSession
import app.omkar.lockedin.nativeui.motion.Motion
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

@Composable
fun FormulaSprintCardView(
    session: FormulaSprintSession,
    onReveal: () -> Unit,
    onGotIt: () -> Unit,
    onMissed: () -> Unit,
    onRestart: () -> Unit,
    onExportPdf: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(Motion.SPACE_16),
        verticalArrangement = Arrangement.spacedBy(Motion.SPACE_12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.formula_sprint_title),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onExportPdf != null) {
                    TextButton(onClick = onExportPdf) {
                        Text(
                            text = stringResource(R.string.formula_sprint_export_pdf),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                    }
                }
                if (session.cards.isNotEmpty() && !session.isComplete) {
                    Text(
                        text = "${session.currentIndex + 1}/${session.cards.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        val active = session.activeCard
        if (session.isComplete || active == null) {
            Text(
                text = stringResource(R.string.formula_sprint_done, session.gotItIds.size, session.cards.size),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            OutlinedButton(onClick = onRestart) {
                Text(stringResource(R.string.formula_sprint_restart))
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${active.subject} · ${active.chapter}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                if (active.fromNote) {
                    Text(
                        text = stringResource(R.string.formula_sprint_from_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primaryDim)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(palette.surface0)
                    .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                    .clickable(enabled = !session.revealed, onClick = onReveal)
                    .padding(Motion.SPACE_16),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (session.revealed) active.answer else active.prompt,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (!session.revealed) {
                Text(
                    text = stringResource(R.string.formula_sprint_tap_reveal),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Motion.SPACE_8)
                ) {
                    OutlinedButton(
                        onClick = onMissed,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.formula_sprint_missed))
                    }
                    Button(
                        onClick = onGotIt,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.formula_sprint_got_it))
                    }
                }
            }
        }
    }
}
