package app.omkar.lockedin.nativeui.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.DefinitionEntity
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Milestone G3: Definition Bank section in Insights Overview. */
@Composable
fun DefinitionBankSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var newTerm by remember { mutableStateOf("") }
    var newDef by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<DefinitionEntity>>(emptyList()) }

    suspend fun reload() {
        entries = withContext(Dispatchers.IO) {
            (context.applicationContext as? Application)
                ?.getContainer()?.definitionBankRepository?.search(query).orEmpty()
        }
    }

    LaunchedEffect(expanded, query) { if (expanded) reload() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Definition Bank", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text("Searchable glossary from notes, formulas & cards", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
            Text(if (expanded) "Hide" else "Open", style = MaterialTheme.typography.labelMedium, color = palette.primary, fontWeight = FontWeight.Bold)
        }
        if (expanded) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search definitions") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = newTerm, onValueChange = { newTerm = it }, label = { Text("Term") }, singleLine = true, modifier = Modifier.weight(0.4f))
                OutlinedTextField(value = newDef, onValueChange = { newDef = it }, label = { Text("Definition") }, singleLine = true, modifier = Modifier.weight(0.6f))
            }
            Button(
                enabled = newTerm.isNotBlank() && newDef.isNotBlank(),
                onClick = {
                    val t = newTerm; val d = newDef
                    newTerm = ""; newDef = ""
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            (context.applicationContext as? Application)
                                ?.getContainer()?.definitionBankRepository
                                ?.addIfMissing(t, d, "General", sourceType = "manual")
                        }
                        reload()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add Definition") }
            if (entries.isEmpty()) {
                Text("No definitions yet.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            } else {
                entries.take(25).forEach { e ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surfaceVariant.copy(alpha = 0.4f))
                            .padding(10.dp)
                    ) {
                        Text("${e.term} · ${e.subject}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Text(e.definition, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                }
            }
        }
    }
}
