package app.omkar.lockedin.nativeui.ui.notebook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.6.3 G1: Breadcrumb navigation bar backed by [CategoryTreeClosure].
 */
@Composable
fun FolderBreadcrumbBar(
    breadcrumbs: List<CategoryFolderNode>,
    onSelectRoot: () -> Unit,
    onSelectFolder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .semantics { contentDescription = "Folder Breadcrumbs" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "All",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (breadcrumbs.isEmpty()) palette.textPrimary else palette.primary,
            modifier = Modifier
                .clickable(onClick = onSelectRoot)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
        breadcrumbs.forEachIndexed { idx, node ->
            Text("›", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            val isLast = idx == breadcrumbs.lastIndex
            Text(
                text = node.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                color = if (isLast) palette.textPrimary else palette.primary,
                modifier = Modifier
                    .clickable { onSelectFolder(node.id) }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * v3.6.3 G1: Multi-tag filter bar supporting unlimited tags.
 */
@Composable
fun TagFilterBar(
    allTags: List<String>,
    selectedTags: Set<String>,
    onToggleTag: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (allTags.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .semantics { contentDescription = "Tag Filter Bar" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectedTags.isNotEmpty()) {
            FilterChip(
                selected = false,
                onClick = onClearAll,
                label = { Text("Clear (${selectedTags.size})") }
            )
        }
        allTags.forEach { tag ->
            val selected = tag in selectedTags
            FilterChip(
                selected = selected,
                onClick = { onToggleTag(tag) },
                label = { Text("#$tag") }
            )
        }
    }
}

/**
 * v3.6.3 G1: Two-click confirmation control for explicitly emptying Trash.
 */
@Composable
fun EmptyTrashConfirmButton(
    trashedCount: Int,
    onConfirmEmptyTrash: () -> Unit,
    modifier: Modifier = Modifier
) {
    var armed by remember(trashedCount) { mutableStateOf(false) }
    if (trashedCount <= 0) return

    if (!armed) {
        OutlinedButton(
            onClick = { armed = true },
            modifier = modifier
        ) {
            Text("Empty Trash ($trashedCount)", color = CrimsonAlert)
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                onClick = {
                    armed = false
                    onConfirmEmptyTrash()
                }
            ) {
                Text("Confirm Empty")
            }
            OutlinedButton(onClick = { armed = false }) {
                Text("Cancel")
            }
        }
    }
}
