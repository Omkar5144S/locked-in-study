package app.omkar.lockedin.nativeui.ui.pods

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.Application
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.data.PodRepository
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Milestone F1: Peer Study Pods 2.0 screen.
 * Small async check-in groups (3-5 members) with 7-day check-in feed and shareable 6-char code.
 */
@Composable
fun StudyPodsDialogContent(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) {
        (context.applicationContext as? Application)?.getContainer()?.podRepository
    }
    val userId = remember(context) { PresenceAuth.getUid(context).ifBlank { "local_user" } }
    var pods by remember { mutableStateOf<List<PodRepository.PodSummary>>(emptyList()) }
    var newPodName by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        val r = repo ?: return
        pods = withContext(Dispatchers.IO) {
            r.listMyPods(userId).mapNotNull { r.getPodSummary(it.id, days = 7) }
        }
    }

    LaunchedEffect(repo, userId) { refresh() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Study Pods (3-5)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onDismiss) { Text("Close") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = newPodName,
                onValueChange = { newPodName = it },
                label = { Text("New pod name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                val r = repo ?: return@Button
                scope.launch {
                    val pod = withContext(Dispatchers.IO) {
                        r.createPod(newPodName, userId, "You")
                    }
                    newPodName = ""
                    statusMsg = "Created ${pod.name} • Code: ${pod.code}"
                    refresh()
                }
            }) { Text("Create") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = joinCode,
                onValueChange = { joinCode = it.uppercase().take(6) },
                label = { Text("Join code") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = {
                val r = repo ?: return@OutlinedButton
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        r.joinPodByCode(joinCode, userId, "You")
                    }
                    statusMsg = res.fold(
                        onSuccess = { "Joined ${it.name}" },
                        onFailure = { it.message ?: "Could not join" }
                    )
                    if (res.isSuccess) joinCode = ""
                    refresh()
                }
            }) { Text("Join") }
        }

        statusMsg?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(pods, key = { it.pod.id }) { summary ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${summary.pod.name} • Code: ${summary.pod.code}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${summary.members.size} member(s) • ${summary.recentCheckIns.size} check-in(s) last 7d",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val r = repo ?: return@TextButton
                                scope.launch {
                                    val today = StudyHistoryStore.todayKey()
                                    val mins = withContext(Dispatchers.IO) {
                                        StudyHistoryStore.getDailyMinutesMap(context)[today] ?: 0
                                    }
                                    withContext(Dispatchers.IO) {
                                        r.addCheckIn(summary.pod.id, userId, today, mins, 0)
                                    }
                                    statusMsg = "Checked in: ${mins}m today"
                                    refresh()
                                }
                            }) { Text("Check in today") }
                            TextButton(onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join my LockedIn Study Pod '${summary.pod.name}' with code: ${summary.pod.code}"
                                    )
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(share, "Share Pod Code"))
                                }
                            }) { Text("Share code") }
                            TextButton(onClick = {
                                val r = repo ?: return@TextButton
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        r.leavePod(summary.pod.id, userId)
                                    }
                                    refresh()
                                }
                            }) { Text("Leave") }
                        }
                    }
                }
            }
        }
    }
}
