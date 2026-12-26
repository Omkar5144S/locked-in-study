package app.omkar.lockedin.nativeui.ui.insights

import app.omkar.lockedin.nativeui.haptics.hapticClickable

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ink.CheatSheetEntry
import app.omkar.lockedin.nativeui.ink.CheatSheetLogic
import app.omkar.lockedin.nativeui.ink.ExtraBlock
import app.omkar.lockedin.nativeui.ink.PdfExporter
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * v3.4.1.5 G6: Exam Eve Cheat Sheet screen aggregating all starred Text/Formula/Image blocks
 * grouped by chapter, with subject filter, jump-to-source-block navigation, and PDF export.
 */
@Composable
fun CheatSheetScreen(
    onBack: () -> Unit,
    onOpenEntry: (CheatSheetEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val context = LocalContext.current
    val hostView = LocalView.current
    val scope = rememberCoroutineScope()
    var selectedSubject by rememberSaveable { mutableStateOf("All") }
    var exporting by remember { mutableStateOf(false) }

    val allEntries by produceState(initialValue = emptyList<CheatSheetEntry>(), context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val decks = NotesStorage.loadAllExistingDecks(context, hydrateAllPages = false)
                CheatSheetLogic.collectCheatSheetEntries(decks)
            }.getOrDefault(emptyList())
        }
    }
    val subjects = remember(allEntries) { CheatSheetLogic.collectSubjects(allEntries) }
    val filteredEntries = remember(allEntries, selectedSubject) {
        CheatSheetLogic.filterBySubject(allEntries, selectedSubject)
    }
    val grouped = remember(filteredEntries) { CheatSheetLogic.groupByChapter(filteredEntries) }
    val headerSubject = if (selectedSubject == "All") {
        stringResource(R.string.cheat_sheet_all_subjects)
    } else {
        selectedSubject
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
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
                text = stringResource(R.string.cheat_sheet_header_subject, headerSubject),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            )
            Button(
                enabled = !exporting && filteredEntries.isNotEmpty(),
                onClick = {
                    exporting = true
                    scope.launch {
                        val outFile = File(
                            PdfExporter.resolveExportDir(context),
                            PdfExporter.buildCheatSheetFilename(headerSubject)
                        )
                        val ok = withContext(Dispatchers.IO) {
                            PdfExporter.exportCheatSheetToPdf(
                                context = context,
                                cheatsheetEntries = filteredEntries,
                                outputFile = outFile,
                                subject = headerSubject
                            )
                        }
                        exporting = false
                        if (ok) {
                            PdfExporter.sharePdfWithFeedback(
                                context = context,
                                pdfFile = outFile,
                                title = "Exam Eve — $headerSubject",
                                view = hostView
                            )
                        } else {
                            PdfExporter.handleExportFailure(context, hostView)
                        }
                    }
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.cheat_sheet_export_pdf),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (subjects.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                item {
                    val active = selectedSubject == "All"
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (active) palette.primaryDim else palette.surface,
                        border = BorderStroke(1.dp, if (active) palette.primary else palette.border),
                        modifier = Modifier.hapticClickable { selectedSubject = "All" }
                    ) {
                        Text(
                            text = stringResource(R.string.cheat_sheet_all_subjects),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) palette.primary else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                items(subjects) { subj ->
                    val active = selectedSubject.equals(subj, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (active) palette.primaryDim else palette.surface,
                        border = BorderStroke(1.dp, if (active) palette.primary else palette.border),
                        modifier = Modifier.hapticClickable { selectedSubject = subj }
                    ) {
                        Text(
                            text = subj,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) palette.primary else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(Dimens.space1))
        if (grouped.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.space6),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.cheat_sheet_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(Dimens.space2),
                contentPadding = PaddingValues(bottom = Dimens.space6)
            ) {
                grouped.forEach { (chapter, items) ->
                    item(key = "hdr_$chapter") {
                        Text(
                            text = chapter,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.secondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(items, key = { "${it.deckId}_${it.pageIndex}_${it.blockId}" }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(Dimens.radiusMd),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .hapticClickable { onOpenEntry(entry) }
                        ) {
                            Column(
                                modifier = Modifier.padding(Dimens.space3),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (entry.type) {
                                    ExtraBlock.TYPE_IMAGE -> {
                                        entry.imageUri?.let { path ->
                                            AsyncImage(
                                                model = File(path),
                                                contentDescription = entry.noteTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(140.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                    }
                                    ExtraBlock.TYPE_FORMULA -> {
                                        Text(
                                            text = entry.content,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                            color = palette.textPrimary
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = entry.content.ifBlank { "(empty)" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                                Text(
                                    text = "${entry.subject.orEmpty().ifBlank { "Notes" }} · ${entry.noteTitle} (p.${entry.pageIndex + 1})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Compact Insights entry card opening the Exam Eve Cheat Sheet overlay. */
@Composable
fun CheatSheetEntryCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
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
            text = stringResource(R.string.cheat_sheet_open),
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.cheat_sheet_open_hint),
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}
