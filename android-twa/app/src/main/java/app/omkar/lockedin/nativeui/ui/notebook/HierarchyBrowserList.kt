package app.omkar.lockedin.nativeui.ui.notebook

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.omkar.lockedin.data.db.NodeWithDepthRow
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Distinct slot-reuse row types for [HierarchyBrowserList].
 */
enum class HierarchyRowType {
    FOLDER,
    NOTE,
    TAG_HEADER;

    companion object {
        fun fromRaw(raw: String): HierarchyRowType = when (raw) {
            FOLDER.name -> FOLDER
            TAG_HEADER.name -> TAG_HEADER
            else -> NOTE
        }
    }
}

/**
 * Pure tree-flattening helper executed on `Dispatchers.Default` whenever closure-table rows or
 * `expandedIds` change, never on every recomposition.
 */
fun flattenVisibleHierarchyRows(
    allRows: List<NodeWithDepthRow>,
    expandedIds: Set<String>
): List<NodeWithDepthRow> {
    if (allRows.isEmpty()) return emptyList()
    val presentIds = HashSet<String>(allRows.size)
    val childrenByParent = HashMap<String?, ArrayList<NodeWithDepthRow>>()
    for (row in allRows) {
        presentIds.add(row.nodeId)
    }
    for (row in allRows) {
        val parentKey = row.parentId?.takeIf { it in presentIds }
        childrenByParent.getOrPut(parentKey) { ArrayList() }.add(row)
    }
    for (children in childrenByParent.values) {
        children.sortWith(compareBy<NodeWithDepthRow> { it.rowType != HierarchyRowType.TAG_HEADER.name }.thenBy { it.title }.thenBy { it.nodeId })
    }

    val out = ArrayList<NodeWithDepthRow>(allRows.size)
    val visited = HashSet<String>(allRows.size)

    fun visit(node: NodeWithDepthRow) {
        if (!visited.add(node.nodeId)) return
        out.add(node)
        val type = HierarchyRowType.fromRaw(node.rowType)
        if (type == HierarchyRowType.TAG_HEADER || node.nodeId in expandedIds) {
            val children = childrenByParent[node.nodeId] ?: return
            for (child in children) {
                visit(child)
            }
        }
    }

    val roots = childrenByParent[null].orEmpty()
    for (root in roots) {
        visit(root)
    }
    return out
}

/**
 * v3.6.13 G2: Closure-table-backed `LazyColumn` browser for folder, note, and tag-header rows.
 * - Streams rows via Room `Flow<List<NodeWithDepthRow>>` from a single indexed join.
 * - Flattens `visibleRows` on `Dispatchers.Default` when `expandedIds` or Room rows change.
 * - Uses `key = { row -> row.nodeId }`, `contentType = { row -> row.rowType }`, `remember(row.nodeId)`
 *   callbacks, and `Modifier.animateItem` with `spring(stiffness = Spring.StiffnessMediumLow)`.
 * - Deliberately omits `@Immutable`/`@Stable` on large collection models and avoids aggressive
 *   `nestedPrefetchItemCount` tuning for 4GB/6GB RAM SKUs.
 */
@Composable
fun HierarchyBrowserList(
    rowsFlow: Flow<List<NodeWithDepthRow>>,
    expandedIds: Set<String>,
    onToggleExpanded: (String) -> Unit,
    onSelectRow: (NodeWithDepthRow) -> Unit,
    modifier: Modifier = Modifier
) {
    val allRows by rowsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val visibleRows by produceState<List<NodeWithDepthRow>>(
        initialValue = emptyList(),
        allRows,
        expandedIds
    ) {
        value = withContext(Dispatchers.Default) {
            flattenVisibleHierarchyRows(allRows, expandedIds)
        }
    }

    val latestOnToggle by rememberUpdatedState(onToggleExpanded)
    val latestOnSelect by rememberUpdatedState(onSelectRow)

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.space1)
    ) {
        items(
            items = visibleRows,
            key = { row -> row.nodeId },
            contentType = { row -> row.rowType }
        ) { row ->
            val rowType = HierarchyRowType.fromRaw(row.rowType)
            val isExpanded = row.nodeId in expandedIds
            val onToggle = remember(row.nodeId) { { latestOnToggle(row.nodeId) } }
            val onSelect = remember(row.nodeId) { { latestOnSelect(row) } }
            HierarchyBrowserRowItem(
                row = row,
                rowType = rowType,
                isExpanded = isExpanded,
                onToggle = onToggle,
                onSelect = onSelect,
                modifier = Modifier.animateItem(
                    fadeInSpec = tween(durationMillis = 160),
                    placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    fadeOutSpec = tween(durationMillis = 120)
                )
            )
        }
    }
}

@Composable
private fun HierarchyBrowserRowItem(
    row: NodeWithDepthRow,
    rowType: HierarchyRowType,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    val indentDp = (row.depth.coerceIn(0, 8) * 14).dp
    val clickHandler = if (rowType == HierarchyRowType.FOLDER) onToggle else onSelect
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = clickHandler)
            .padding(
                start = Dimens.space3 + indentDp,
                end = Dimens.space3,
                top = Dimens.space2,
                bottom = Dimens.space2
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (rowType == HierarchyRowType.FOLDER) {
            Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                contentDescription = if (isExpanded) "Collapse ${row.title}" else "Expand ${row.title}",
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(Dimens.space1))
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = palette.primary,
                modifier = Modifier.size(18.dp)
            )
        } else if (rowType == HierarchyRowType.TAG_HEADER) {
            Icon(
                imageVector = Icons.Rounded.Style,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(Dimens.space2))
        Text(
            text = row.title,
            style = when (rowType) {
                HierarchyRowType.TAG_HEADER -> MaterialTheme.typography.labelMedium
                HierarchyRowType.FOLDER -> MaterialTheme.typography.bodyMedium
                HierarchyRowType.NOTE -> MaterialTheme.typography.bodySmall
            },
            fontWeight = when (rowType) {
                HierarchyRowType.TAG_HEADER, HierarchyRowType.FOLDER -> FontWeight.SemiBold
                HierarchyRowType.NOTE -> FontWeight.Normal
            },
            color = if (rowType == HierarchyRowType.TAG_HEADER) palette.textSecondary else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
