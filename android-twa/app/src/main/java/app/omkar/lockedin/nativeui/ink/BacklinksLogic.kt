package app.omkar.lockedin.nativeui.ink

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * v3.4.1.3 G4: Chapter-based related notes / backlinks resolver.
 * External entities (checkpoints, PYQs, retros) do not currently store a `noteId`, so v1
 * backlinks surface other notes sharing the same chapter/folder.
 */
object BacklinksLogic {
    fun findRelatedNotes(
        currentDeck: NoteDeck,
        allDecks: List<NoteDeck>,
        limit: Int = 8
    ): List<NoteDeck> {
        if (limit <= 0) return emptyList()
        val folderKey = currentDeck.folderName.trim()
        val titleKey = currentDeck.title.trim()
        if (folderKey.isEmpty() && titleKey.isEmpty()) return emptyList()
        return allDecks
            .filter { other ->
                other.deckId != currentDeck.deckId && (
                    (folderKey.isNotEmpty() && other.folderName.trim().equals(folderKey, ignoreCase = true)) ||
                        (titleKey.isNotEmpty() && other.title.trim().equals(titleKey, ignoreCase = true))
                    )
            }
            .sortedByDescending { it.updatedAtMs }
            .take(limit)
    }
}

@Composable
fun RelatedNotesPanel(
    relatedNotes: List<NoteDeck>,
    onOpenNote: (NoteDeck) -> Unit,
    modifier: Modifier = Modifier
) {
    if (relatedNotes.isEmpty()) return
    val palette = LocalLockedInPalette.current
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = palette.surface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.clickable { expanded = !expanded }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = palette.primaryBright,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.related_notes_title_count, relatedNotes.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        if (expanded) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                relatedNotes.forEach { deck ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.6f)),
                        modifier = Modifier.clickable { onOpenNote(deck) }
                    ) {
                        Text(
                            text = deck.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
