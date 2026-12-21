package app.omkar.lockedin.nativeui.ui.insights
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.data.db.NotebookPageEntity
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Milestone G1: Rough-Work History section in Insights Overview. */
@Composable
fun RoughWorkHistorySection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf<List<NotebookPageEntity>>(emptyList()) }
    var previewPage by remember { mutableStateOf<NotebookPageEntity?>(null) }

    LaunchedEffect(expanded, query) {
        if (expanded) {
            pages = withContext(Dispatchers.IO) {
                val repo = (context.applicationContext as? Application)?.getContainer()?.notebookPageRepository
                repo?.search(query).orEmpty()
            }
        }
    }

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
                Text("Rough Work History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                Text("Searchable archive of notebook pages", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }
            Text(if (expanded) "Hide" else "Open", style = MaterialTheme.typography.labelMedium, color = palette.primary, fontWeight = FontWeight.Bold)
        }
        if (expanded) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search rough work") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (pages.isEmpty()) {
                Text("No archived notebook pages yet.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            } else {
                pages.take(20).forEach { page ->
                    val dateLabel = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(page.savedAtMs))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surface2.copy(alpha = 0.4f))
                            .clickable { previewPage = page }
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${page.subject}${page.chapter?.let { " · $it" }.orEmpty()} · $dateLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = page.pageText.ifBlank { "(Empty page text)" },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    previewPage?.let { page ->
        GlassAlertDialog(
            onDismissRequest = { previewPage = null },
            title = { Text("${page.subject}${page.chapter?.let { " · $it" }.orEmpty()}") },
            text = { Text(page.pageText.ifBlank { "(No extracted text)" }) },
            confirmButton = { TextButton(onClick = { previewPage = null }) { Text("Close") } }
        )
    }
}
