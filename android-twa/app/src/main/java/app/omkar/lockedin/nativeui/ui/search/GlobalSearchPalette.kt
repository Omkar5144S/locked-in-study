package app.omkar.lockedin.nativeui.ui.search

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.data.CommandIndex
import app.omkar.lockedin.nativeui.data.GlobalSearchEngine
import app.omkar.lockedin.nativeui.data.ProductMetricsStore
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.YouTubeStudyCatalogStore
import app.omkar.lockedin.nativeui.ui.ai.AiDoubtViewModel
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.rooms.NotesPowerStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val RECENTS_PREFS = "lockedin_search_recents_v1"
private const val RECENTS_KEY = "ids"

/** Ctrl+K palette across notes, PYQs, decks, doubts, videos and commands. */
@Composable
fun GlobalSearchPalette(
    onDismiss: () -> Unit,
    onOpenResult: (GlobalSearchEngine.Item) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(emptyList<GlobalSearchEngine.Item>()) }
    var recentIds by remember { mutableStateOf(emptyList<String>()) }

    LaunchedEffect(Unit) {
        val built = withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(RECENTS_PREFS, Context.MODE_PRIVATE)
            val recents = prefs.getString(RECENTS_KEY, "")
                ?.split('|')?.filter { it.isNotBlank() }.orEmpty()
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            val notes = NotesPowerStore.loadIndex(context).map {
                CommandIndex.Entry(
                    id = "note:${it.deckId}:${it.pageId}",
                    title = it.deckTitle.ifBlank { "Untitled note" },
                    subtitle = it.folderName,
                    keywords = it.text.take(240),
                    recencyDays = ((now - it.updatedAtMs) / day).toInt().coerceAtLeast(0)
                )
            }
            val classConfig = app.omkar.lockedin.nativeui.data.ClassLevelFilter.readConfig(context)
            val questions = app.omkar.lockedin.nativeui.data.ClassLevelFilter.filterQuestions(
                PyqBankStore.loadBundled(context) +
                    PyqBankStore.loadImported(context) +
                    PyqBankStore.loadCachedCustom(context),
                classConfig
            )
            val pyqs = questions.take(400).map {
                CommandIndex.Entry(
                    id = "pyq:${it.id}",
                    title = it.q.take(90),
                    subtitle = "${it.subject} · ${it.chapter}",
                    keywords = "${it.subject} ${it.chapter} ${it.exam}"
                )
            }
            val decks = RevisionDeckStore.loadAllDecks(context).map {
                CommandIndex.Entry(
                    id = "deck:${it.deckId}",
                    title = it.title,
                    subtitle = "${it.cards.size} cards · ${it.subject}",
                    keywords = it.subject,
                    recencyDays = ((now - it.updatedAtMs) / day).toInt().coerceAtLeast(0)
                )
            }
            val doubts = AiDoubtViewModel.recentDoubtQuestions(context).map { (id, question) ->
                CommandIndex.Entry(id = "doubt:$id", title = question.take(90), subtitle = "AI Doubt")
            }
            val videos = YouTubeStudyCatalogStore(context).loadBundled().videos.map {
                CommandIndex.Entry(
                    id = "video:${it.id}",
                    title = it.title,
                    subtitle = "${it.subject} · ${it.chapter}",
                    keywords = "${it.channelName} ${it.subject} ${it.chapter}"
                )
            }
            Pair(CommandIndex.build(CommandIndex.Source(notes, pyqs, decks, doubts, videos, recents)), recents)
        }
        items = built.first
        recentIds = built.second
    }

    fun rememberResult(id: String) {
        val next = (listOf(id) + recentIds).distinct().take(8)
        context.getSharedPreferences(RECENTS_PREFS, Context.MODE_PRIVATE)
            .edit().putString(RECENTS_KEY, next.joinToString("|")).apply()
    }

    val results = GlobalSearchEngine.rank(query, items, recentIds, limit = 14)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(SlateElevated)
                .padding(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.today_search),
                        tint = palette.primaryBright
                    )
                },
                placeholder = { Text(stringResource(R.string.today_search), color = TextMuted) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(results, key = { it.item.id }) { result ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                rememberResult(result.item.id)
                                ProductMetricsStore.record(context, ProductMetricsStore.Event.SEARCH_SUCCESS)
                                onOpenResult(result.item)
                                onDismiss()
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = result.item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${result.item.type.name} · ${result.item.subtitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${result.score}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateBorder
                        )
                    }
                }
            }
        }
    }
}
