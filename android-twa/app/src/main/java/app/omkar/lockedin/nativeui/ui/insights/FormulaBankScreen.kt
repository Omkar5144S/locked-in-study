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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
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
    onAddFormula: (FormulaBankEntryEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val classConfig = remember(context) { app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(context) }
    val scopedEntries = remember(entries, classConfig) {
        entries.filter {
            app.omkar.lockedin.nativeui.data.ClassLevelFilter.isChapterVisible(it.subject, it.chapter, classConfig)
        }
    }
    val filtered = remember(scopedEntries, query) { FormulaBankLogic.search(scopedEntries, query) }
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
                            var isExpanding by remember(entry.id) { mutableStateOf(false) }
                            var expandError by remember(entry.id) { mutableStateOf<String?>(null) }
                            var suggestions by remember(entry.id) {
                                mutableStateOf<List<app.omkar.lockedin.nativeui.data.FormulaExpansionLogic.FormulaSuggestion>>(emptyList())
                            }
                            TextButton(
                                onClick = {
                                    if (isExpanding) return@TextButton
                                    val keyStore = app.omkar.lockedin.nativeui.ai.AiKeyStore(context)
                                    val provider = keyStore.activeProvider()
                                    if (provider == null || keyStore.getKey(provider).isNullOrBlank()) {
                                        expandError = "No suggestions available"
                                        suggestions = emptyList()
                                        return@TextButton
                                    }
                                    isExpanding = true
                                    expandError = null
                                    val prompt = app.omkar.lockedin.nativeui.data.FormulaExpansionLogic.prompt(
                                        formulaText = entry.formulaText,
                                        chapter = entry.chapter,
                                        subject = entry.subject
                                    )
                                    scope.launch {
                                        val byok = app.omkar.lockedin.nativeui.ai.ByokVault.getConfigAsync(context)
                                        val streamed = StringBuilder()
                                        val res = if (byok.isConfigured) {
                                            val sErr = runCatching {
                                                app.omkar.lockedin.nativeui.ai.AiRestClient.streamFlow(
                                                    config = byok,
                                                    systemPrompt = "Return one related formula per line, plain text or LaTeX.",
                                                    userPrompt = prompt,
                                                    maxOutputTokens = 320
                                                ).collect { chunk -> streamed.append(chunk) }
                                            }.exceptionOrNull()
                                            if (sErr == null && streamed.isNotBlank()) {
                                                Result.success(streamed.toString())
                                            } else {
                                                withContext(Dispatchers.IO) {
                                                    app.omkar.lockedin.nativeui.ai.ByokClient(keyStore).call(
                                                        provider = provider,
                                                        prompt = prompt,
                                                        systemContext = "Return one related formula per line, plain text only.",
                                                        taskType = app.omkar.lockedin.nativeui.ai.AiTaskType.QUICK_FORMULA
                                                    )
                                                }
                                            }
                                        } else {
                                            withContext(Dispatchers.IO) {
                                                app.omkar.lockedin.nativeui.ai.ByokClient(keyStore).call(
                                                    provider = provider,
                                                    prompt = prompt,
                                                    systemContext = "Return one related formula per line, plain text only.",
                                                    taskType = app.omkar.lockedin.nativeui.ai.AiTaskType.QUICK_FORMULA
                                                )
                                            }
                                        }
                                        isExpanding = false
                                        res.onSuccess { raw ->
                                            val parsed = app.omkar.lockedin.nativeui.data.FormulaExpansionLogic.parseSuggestions(
                                                raw = raw,
                                                chapter = entry.chapter,
                                                subject = entry.subject
                                            )
                                            val existing = entries.map { it.formulaText }
                                            val deduped = app.omkar.lockedin.nativeui.data.FormulaExpansionLogic.dedupe(existing, parsed)
                                            if (deduped.isEmpty()) {
                                                expandError = "No suggestions available"
                                            }
                                            suggestions = deduped
                                        }.onFailure {
                                            expandError = "No suggestions available"
                                            suggestions = emptyList()
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = if (isExpanding) "Finding related formulas…" else "Add related formulas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.StepByStepCyan
                                )
                            }
                            if (expandError != null) {
                                Text(
                                    text = expandError!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (suggestions.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${suggestions.size} suggestions",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                    TextButton(
                                        onClick = {
                                            val now = System.currentTimeMillis()
                                            suggestions.forEach { s ->
                                                onAddFormula(
                                                    FormulaBankEntryEntity(
                                                        id = UUID.randomUUID().toString(),
                                                        subject = s.subject,
                                                        chapter = s.chapter,
                                                        formulaText = s.formulaText,
                                                        sourceId = entry.id,
                                                        createdAt = now
                                                    )
                                                )
                                            }
                                            suggestions = emptyList()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            text = "Accept all",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary
                                        )
                                    }
                                }
                                suggestions.forEach { suggestion ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = suggestion.formulaText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = {
                                                onAddFormula(
                                                    FormulaBankEntryEntity(
                                                        id = UUID.randomUUID().toString(),
                                                        subject = suggestion.subject,
                                                        chapter = suggestion.chapter,
                                                        formulaText = suggestion.formulaText,
                                                        sourceId = entry.id,
                                                        createdAt = System.currentTimeMillis()
                                                    )
                                                )
                                                suggestions = suggestions.filterNot { it.formulaText == suggestion.formulaText }
                                            },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                        ) {
                                            Text(
                                                text = "Accept",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.StepByStepCyan
                                            )
                                        }
                                    }
                                }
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
