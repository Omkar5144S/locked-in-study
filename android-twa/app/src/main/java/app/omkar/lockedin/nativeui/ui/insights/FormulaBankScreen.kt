package app.omkar.lockedin.nativeui.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.data.db.FormulaBankEntryEntity
import app.omkar.lockedin.nativeui.data.FormulaBankLogic
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/** Milestone D3: grouped, searchable Formula Bank opened from Insights. */
@Composable
fun FormulaBankScreen(
    entries: List<FormulaBankEntryEntity>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(entries, query) { FormulaBankLogic.search(entries, query) }
    val grouped = remember(filtered) { FormulaBankLogic.groupBySubject(filtered) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = Dimens.space3)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.space1),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.formula_bank_back))
            }
            Text(
                text = stringResource(R.string.formula_bank_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.formula_bank_count, filtered.size),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.formula_bank_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(Dimens.space2))
        if (grouped.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.space6),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.formula_bank_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Dimens.space2),
                contentPadding = PaddingValues(bottom = Dimens.space6)
            ) {
                grouped.forEach { (subject, cards) ->
                    item(key = "subject_$subject") {
                        Text(
                            text = subject,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = Dimens.space2)
                        )
                    }
                    items(cards, key = { it.id }) { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Dimens.radiusMd))
                                .background(palette.surface)
                                .padding(Dimens.space3),
                            verticalArrangement = Arrangement.spacedBy(Dimens.space1)
                        ) {
                            Text(
                                text = entry.formulaText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                text = entry.chapter,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            val expansionPrompt = remember(entry.id) {
                                app.omkar.lockedin.nativeui.data.FormulaExpansionLogic.prompt(
                                    formulaText = entry.formulaText,
                                    chapter = entry.chapter,
                                    subject = entry.subject
                                )
                            }
                            var showExpansionHint by remember(entry.id) { mutableStateOf(false) }
                            TextButton(
                                onClick = { showExpansionHint = !showExpansionHint },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = if (showExpansionHint) "Hide related formulas prompt" else "Add related formulas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.StepByStepCyan
                                )
                            }
                            if (showExpansionHint) {
                                Text(
                                    text = expansionPrompt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Compact Insights entry row that opens the bank. */
@Composable
fun FormulaBankEntryCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(Dimens.space3),
        verticalArrangement = Arrangement.spacedBy(Dimens.space1)
    ) {
        Text(
            text = stringResource(R.string.formula_bank_open),
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.formula_bank_open_hint),
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}
