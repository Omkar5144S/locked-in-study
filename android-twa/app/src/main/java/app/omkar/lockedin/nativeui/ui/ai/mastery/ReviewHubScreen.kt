package app.omkar.lockedin.nativeui.ui.ai.mastery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.data.RetentionLogic
import app.omkar.lockedin.nativeui.data.ReviewReminderScheduler
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.ReviewScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Review hub: today due card, decks with due/total, leech flags,
 * 10-minute session order, end summary. Due reminder respects the
 * [RetentionLogic.canSendDailyNotification] guard; no alarm is fabricated here.
 */
@Composable
fun ReviewHubScreen(
    onBack: () -> Unit,
    onOpenRevision: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<ReviewHubSnapshot?>(null) }
    var sessionIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var sessionDone by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var status by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val decks = withContext(Dispatchers.IO) { RevisionDeckStore.loadAllDecks(context) }
        val now = System.currentTimeMillis()
        val statuses = decks.map { deck ->
            val due = ReviewScheduler.dueCards(deck.cards, now).size
            val leech = deck.cards.count { it.reps >= 3 && it.dueAtMs <= now }
            DeckStatus(deck.deckId, deck.title, due, deck.cards.size, leech)
        }
        snapshot = ReviewHubLogic.summarize(statuses)
        val allCards = decks.flatMap { deck ->
            deck.cards.map { card ->
                card.id to (card.reps >= 3 && card.dueAtMs <= now)
            }
        }
        val dueIds = decks.flatMap { deck -> ReviewScheduler.dueCards(deck.cards, now) }.map { it.id }.toSet()
        sessionIds = ReviewHubLogic.sessionOrder(allCards, dueIds, maxCards = 20)
        loaded = true
    }

    val snap = snapshot
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Review Hub", style = MaterialTheme.typography.titleLarge)

        if (!loaded) {
            Text("Loading decks…", style = MaterialTheme.typography.bodyMedium)
        } else if (snap == null || snap.decks.isEmpty()) {
            Text("No decks yet. Capture something or finish a doubt to create cards.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Today due: ${snap.dueTotal}", style = MaterialTheme.typography.titleMedium)
                    snap.todayDeck?.let { Text("${it.title} • ${it.due}/${it.total} due", style = MaterialTheme.typography.bodyMedium) }
                    Text("Session: 10 minutes • up to ${sessionIds.size} cards", style = MaterialTheme.typography.bodySmall)
                }
            }

            snap.decks.forEach { deck ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(deck.title, style = MaterialTheme.typography.titleSmall)
                        Text("Due ${deck.due} / ${deck.total}", style = MaterialTheme.typography.bodyMedium)
                        if (deck.isLeech) Text("Leech risk: ${deck.leechCount} chronic cards", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (sessionIds.isNotEmpty()) {
                Text("10-minute session order (due first)", style = MaterialTheme.typography.titleSmall)
                sessionIds.take(10).forEachIndexed { index, id ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${index + 1}. …${id.takeLast(6)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        scope.launch {
                            sessionDone = (sessionDone + 1).coerceAtMost(sessionIds.size)
                            app.omkar.lockedin.nativeui.data.EconomyAndPetStore.awardReviewProgress(context, 1)
                            val reaction = app.omkar.lockedin.nativeui.data.DailyQuestEngine.reactionForReview(sessionDone)
                            status = "${reaction.title} • ${reaction.subtitle}"
                        }
                    }) { Text("Mark 1 reviewed") }
                    OutlinedButton(onClick = onOpenRevision) { Text("Open Revision") }
                }
                if (sessionDone > 0) {
                    Text("End summary: $sessionDone reviewed in this pass.", style = MaterialTheme.typography.bodyMedium)
                }
            }

            var reminderOn by remember { mutableStateOf(ReviewReminderScheduler.isEnabled(context)) }
            OutlinedButton(onClick = {
                if (reminderOn) {
                    ReviewReminderScheduler.cancel(context)
                    ReviewReminderScheduler.setEnabled(context, false)
                    reminderOn = false
                    status = "Due reminder off."
                } else {
                    ReviewReminderScheduler.setEnabled(context, true)
                    ReviewReminderScheduler.schedule(context)
                    reminderOn = true
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    val allowed = RetentionLogic.canSendDailyNotification(null, today, null)
                    status = "Due reminder on for 19:00 (exact alarm if permitted). " +
                        if (allowed) "Retention guard currently allows sending (${snap.dueTotal} due)."
                        else "Retention guard currently blocks sending; alarm still scheduled, notification suppressed honestly."
                }
            }) {
                Text(if (reminderOn) "Due reminder: ON (tap to turn off)" else "Due reminder: OFF (tap to enable)")
            }
            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
