package app.omkar.lockedin.nativeui.ui.placeholders
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.omkar.lockedin.AppPickerActivity
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.CrashLogger
import app.omkar.lockedin.FocusConfigStore
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.data.AdminYouTubeChannel
import app.omkar.lockedin.nativeui.data.AdminYouTubeChannelsLogic
import app.omkar.lockedin.nativeui.data.AdminYouTubeChannelsStore
import app.omkar.lockedin.nativeui.data.ProductMetricsStore
import app.omkar.lockedin.nativeui.data.PyqBankLogic
import app.omkar.lockedin.nativeui.data.PyqBankStore
import app.omkar.lockedin.nativeui.data.PyqQuestion
import app.omkar.lockedin.nativeui.data.SigningSha1Helper
import app.omkar.lockedin.nativeui.data.YouTubeStudyCatalogStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdminPyqEditorDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var customList by remember {
        mutableStateOf(PyqBankLogic.sortCustomNewestFirst(PyqBankStore.loadCachedCustom(context)))
    }
    var editing by remember { mutableStateOf<PyqQuestion?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PyqQuestion?>(null) }
    var statusMsg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        customList = PyqBankLogic.sortCustomNewestFirst(PyqBankStore.syncCustomFromFirestore(context))
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        GlassAlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.admin_delete_pyq_q), fontWeight = FontWeight.Bold) },
            text = { Text("${target.subject} • ${target.chapter}\n\n${target.q}") },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            val res = PyqBankStore.deleteCustomQuestion(context, target.id)
                            busy = false
                            pendingDelete = null
                            res.onSuccess {
                                customList = PyqBankLogic.sortCustomNewestFirst(PyqBankStore.loadCachedCustom(context))
                                statusMsg = "Deleted ${target.id}"
                            }.onFailure {
                                statusMsg = it.message ?: "Delete failed"
                            }
                        }
                    }
                ) { Text(stringResource(R.string.admin_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.nb_cancel)) }
            }
        )
    }

    if (showForm) {
        PyqFormDialog(
            initial = editing,
            busy = busy,
            onDismiss = { showForm = false; editing = null },
            onSave = { question ->
                busy = true
                scope.launch {
                    val res = PyqBankStore.saveCustomQuestion(context, question)
                    busy = false
                    res.onSuccess {
                        customList = PyqBankLogic.sortCustomNewestFirst(PyqBankStore.loadCachedCustom(context))
                        statusMsg = "Saved ${it.id}"
                        showForm = false
                        editing = null
                    }.onFailure {
                        statusMsg = it.message ?: "Save failed"
                    }
                }
            }
        )
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_pyq_editor_count, customList.size), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { editing = null; showForm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.admin_add_custom_pyq))
                }
                if (statusMsg.isNotBlank()) {
                    Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                if (customList.isEmpty()) {
                    Text(stringResource(R.string.admin_no_custom_pyqs), style = MaterialTheme.typography.bodySmall)
                } else {
                    customList.forEach { item ->
                        val preview = if (item.q.length > 60) "${item.q.take(60)}…" else item.q
                        Surface(
                            tonalElevation = 2.dp,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { editing = item; showForm = true },
                                    onLongClick = { pendingDelete = item }
                                )
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${item.subject} • ${item.chapter}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(preview, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { editing = item; showForm = true }) { Text(stringResource(R.string.admin_edit)) }
                                    OutlinedButton(onClick = { pendingDelete = item }) { Text(stringResource(R.string.admin_delete)) }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_close)) }
        }
    )
}

@Composable
private fun DropdownField(
    label: String,
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$label: $selected")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun PyqFormDialog(
    initial: PyqQuestion?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (PyqQuestion) -> Unit
) {
    val context = LocalContext.current
    val subjects = listOf("Physics", "Chemistry", "Maths", "Biology")
    val exams = listOf("JEE Main", "JEE Advanced", "NEET")
    val difficulties = listOf("easy", "medium", "hard")

    var subject by remember(initial) { mutableStateOf(initial?.subject?.takeIf { it in subjects } ?: "Physics") }
    var chapter by remember(initial) { mutableStateOf(initial?.chapter ?: "") }
    var exam by remember(initial) { mutableStateOf(initial?.exam?.takeIf { it in exams } ?: "JEE Main") }
    var difficulty by remember(initial) { mutableStateOf(initial?.difficulty?.takeIf { it in difficulties } ?: "medium") }
    var q by remember(initial) { mutableStateOf(initial?.q ?: "") }
    var opt0 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(0) ?: "") }
    var opt1 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(1) ?: "") }
    var opt2 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(2) ?: "") }
    var opt3 by remember(initial) { mutableStateOf(initial?.opts?.getOrNull(3) ?: "") }
    var ans by remember(initial) { mutableIntStateOf(initial?.ans ?: 0) }
    var solution by remember(initial) { mutableStateOf(initial?.solution ?: "") }
    var trap by remember(initial) { mutableStateOf(initial?.trap ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val bundledChapters = remember(context) {
        runCatching { PyqBankStore.loadBundledOnly(context) }.getOrDefault(emptyList())
            .groupBy { it.subject }
            .mapValues { (_, list) -> list.map { it.chapter }.distinct().sorted() }
    }
    val chapterSuggestions = remember(subject, chapter, bundledChapters) {
        val pool = bundledChapters[subject].orEmpty()
        val query = chapter.trim()
        if (query.isEmpty()) pool.take(6)
        else pool.filter { it.contains(query, ignoreCase = true) && !it.equals(query, ignoreCase = true) }.take(6)
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Custom PYQ" else "Edit ${initial.id}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DropdownField("Subject", subject, subjects) { subject = it }
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text(stringResource(R.string.admin_chapter)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (chapterSuggestions.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chapterSuggestions.forEach { suggestion ->
                            FilterChip(
                                selected = chapter == suggestion,
                                onClick = { chapter = suggestion },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                }
                DropdownField("Exam", exam, exams) { exam = it }
                DropdownField("Difficulty", difficulty, difficulties) { difficulty = it }
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    label = { Text(stringResource(R.string.admin_question_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                listOf(
                    0 to opt0,
                    1 to opt1,
                    2 to opt2,
                    3 to opt3
                ).forEach { (idx, value) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        RadioButton(selected = ans == idx, onClick = { ans = idx })
                        OutlinedTextField(
                            value = value,
                            onValueChange = { next ->
                                when (idx) {
                                    0 -> opt0 = next
                                    1 -> opt1 = next
                                    2 -> opt2 = next
                                    3 -> opt3 = next
                                }
                            },
                            label = { Text(stringResource(R.string.admin_option_n, idx + 1)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = solution,
                    onValueChange = { solution = it },
                    label = { Text(stringResource(R.string.admin_solution)) },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trap,
                    onValueChange = { trap = it },
                    label = { Text(stringResource(R.string.admin_trap_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    val opts = listOf(opt0.trim(), opt1.trim(), opt2.trim(), opt3.trim())
                    val err = PyqBankLogic.validateCustomQuestion(
                        subject = subject.trim(),
                        chapter = chapter.trim(),
                        q = q.trim(),
                        opts = opts,
                        ans = ans,
                        solution = solution.trim(),
                        trap = trap.trim(),
                        exam = exam.trim(),
                        difficulty = difficulty.trim()
                    )
                    if (err != null) {
                        errorMsg = err
                    } else {
                        errorMsg = null
                        onSave(
                            PyqQuestion(
                                id = initial?.id ?: "custom-${System.currentTimeMillis()}",
                                subject = subject.trim(),
                                chapter = chapter.trim(),
                                exam = exam.trim(),
                                difficulty = difficulty.trim(),
                                q = q.trim(),
                                opts = opts,
                                ans = ans,
                                solution = solution.trim(),
                                trap = trap.trim(),
                                tags = initial?.tags ?: listOf("custom"),
                                source = "custom"
                            )
                        )
                    }
                }
            ) { Text(if (busy) "Saving…" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_cancel)) }
        }
    )
}

@Composable
fun AdminDiagnosticsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ytStore = remember(context) { YouTubeStudyCatalogStore(context.applicationContext) }
    var catalog by remember { mutableStateOf(runCatching { ytStore.loadBundled() }.getOrNull()) }
    var customPyq by remember { mutableIntStateOf(PyqBankStore.customCount(context)) }
    var firestoreOk by remember { mutableStateOf<Boolean?>(null) }
    var refreshStatus by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        firestoreOk = PyqBankStore.testFirestoreReachable()
    }

    val uid = PresenceAuth.getUid(context).ifBlank { "(none)" }
    val email = AccountMigrationManager.getSignedInEmail(context).ifBlank { "(guest)" }
    val signingSha1 = remember(context) { SigningSha1Helper.getAppSigningSha1(context) }
    val videoCount = catalog?.videos?.size ?: 0
    val channelCount = catalog?.channels?.size ?: 0
    val otherPct = if (videoCount > 0) {
        (catalog!!.videos.count { it.chapter.equals("Other", ignoreCase = true) } * 100) / videoCount
    } else 0
    val generatedDate = catalog?.generatedAt?.ifBlank { "(unknown)" } ?: "(unavailable)"
    val bundledPyq = remember(context) { PyqBankStore.bundledCount(context) }
    val lastCrash = remember(context) { CrashLogger.getLastCrashDateWithinDays(context, 365) ?: "None" }
    val turnConfigured = if (BuildConfig.TURN_URLS.isNotBlank()) "yes" else "no"
    val productMetrics = remember(context) { ProductMetricsStore.snapshot(context) }
    val firestoreLabel = when (firestoreOk) {
        true -> "yes"
        false -> "no"
        null -> "checking…"
    }

    val summaryText = buildString {
        appendLine("App: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Signing SHA-1: $signingSha1")
        appendLine("Firebase uid: $uid")
        appendLine("Signed-in email: $email")
        appendLine("YouTube catalog: $videoCount videos, $channelCount channels, $otherPct% Other")
        appendLine("Catalog generated: $generatedDate")
        appendLine("PYQ: $bundledPyq bundled, $customPyq custom")
        appendLine("Last crash: $lastCrash")
        appendLine("TURN configured: $turnConfigured")
        appendLine("Firestore reachable: $firestoreLabel")
        appendLine("Local product counters (never uploaded):")
        productMetrics.counts.forEach { (event, count) -> appendLine("  ${event.label}: $count") }
    }.trim()

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_diagnostics_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DiagRow("App version", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                DiagRow("Signing SHA-1", signingSha1)
                DiagRow("Firebase uid", uid)
                DiagRow("Signed-in email", email)
                DiagRow("YouTube catalog", "$videoCount videos • $channelCount ch • $otherPct% Other")
                DiagRow("Catalog generated", generatedDate)
                DiagRow("PYQ bank", "$bundledPyq bundled • $customPyq custom")
                DiagRow("Last crash", lastCrash)
                DiagRow("TURN configured", turnConfigured)
                DiagRow("Firestore reachable", firestoreLabel)
                productMetrics.counts.forEach { (event, count) ->
                    DiagRow(event.label, "$count (local only)")
                }

                if (refreshStatus.isNotBlank()) {
                    Text(refreshStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }

                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = {
                        refreshStatus = "Refreshing…"
                        scope.launch {
                            val updated = ytStore.forceRefresh(BuildConfig.YOUTUBE_CATALOG_URL)
                            if (updated != null) {
                                catalog = updated
                                refreshStatus = "Updated to v${updated.version} (${updated.videos.size} videos)"
                            } else {
                                catalog = runCatching { ytStore.loadBundled() }.getOrNull()
                                refreshStatus = if (BuildConfig.YOUTUBE_CATALOG_URL.isBlank()) {
                                    "YOUTUBE_CATALOG_URL not set; using bundled catalog."
                                } else {
                                    "Already up to date."
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.admin_refresh_yt)) }

                Button(
                    onClick = {
                        refreshStatus = "Syncing custom PYQs…"
                        scope.launch {
                            val synced = PyqBankStore.syncCustomFromFirestore(context)
                            customPyq = synced.size
                            firestoreOk = PyqBankStore.testFirestoreReachable()
                            refreshStatus = "Synced ${synced.size} custom PYQs."
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.admin_resync_pyqs)) }

                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Diagnostics", summaryText))
                        Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(
                        text = stringResource(R.string.admin_copy_diagnostics),
                        maxLines = 2
                    )
                }

                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Signing SHA-1", signingSha1))
                        Toast.makeText(context, "SHA-1 copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.admin_copy_sha1)) }

                OutlinedButton(
                    onClick = {
                        val latest = CrashLogger.getLatestCrashFile(context)
                        if (latest == null) {
                            Toast.makeText(context, "No crash logs recorded.", Toast.LENGTH_SHORT).show()
                        } else {
                            runCatching {
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    latest
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "LOCKED-IN Study Crash Log")
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share crash log"))
                            }.onFailure {
                                Toast.makeText(context, "Could not share crash log.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.admin_share_crash_log)) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_close)) }
        }
    )
}

@Composable
fun AdminYouTubeChannelsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bundled = remember(context) { AdminYouTubeChannelsStore.loadBundled(context) }
    var remote by remember { mutableStateOf<List<AdminYouTubeChannel>>(emptyList()) }
    val merged = remember(bundled, remote) { AdminYouTubeChannelsLogic.mergeChannels(bundled, remote) }

    var showAddForm by remember { mutableStateOf(false) }
    var showRebuildHelp by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    var urlOrId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Physics") }
    var language by remember { mutableStateOf("hi") }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        remote = AdminYouTubeChannelsStore.fetchRemote()
    }

    if (showRebuildHelp) {
        GlassAlertDialog(
            onDismissRequest = { showRebuildHelp = false },
            title = { Text(stringResource(R.string.admin_rebuild_yt_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Adding or removing a channel does not fetch videos on the phone.\n\n" +
                        "Run `node scripts/build-youtube-catalog.mjs` on a desktop to merge bundled + Firestore channels and rebuild `data/youtube-catalog.json`."
                )
            },
            confirmButton = {
                TextButton(onClick = { showRebuildHelp = false }) { Text(stringResource(R.string.admin_ok)) }
            }
        )
    }

    if (showAddForm) {
        val subjects = listOf("Physics", "Chemistry", "Maths", "Biology", "Mixed")
        val languages = listOf("hi", "en")
        GlassAlertDialog(
            onDismissRequest = { showAddForm = false },
            title = { Text(stringResource(R.string.admin_add_yt_channel), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = urlOrId,
                        onValueChange = { urlOrId = it },
                        label = { Text(stringResource(R.string.admin_channel_url_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.admin_channel_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownField("Subject", subject, subjects) { subject = it }
                    DropdownField("Language", language, languages) { language = it }
                    if (!formError.isNullOrBlank()) {
                        Text(formError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy,
                    onClick = {
                        val (extractedId, err) = AdminYouTubeChannelsLogic.validateChannelInput(
                            idOrUrl = urlOrId,
                            name = name,
                            subject = subject,
                            language = language
                        )
                        if (err != null || extractedId == null) {
                            formError = err ?: "Invalid channel."
                        } else {
                            formError = null
                            busy = true
                            scope.launch {
                                val res = AdminYouTubeChannelsStore.saveChannel(
                                    context,
                                    AdminYouTubeChannel(
                                        id = extractedId,
                                        name = name.trim(),
                                        subject = subject,
                                        language = language,
                                        source = "firestore"
                                    )
                                )
                                busy = false
                                res.onSuccess {
                                    remote = AdminYouTubeChannelsStore.fetchRemote()
                                    statusMsg = "Saved ${it.name}. Rebuild catalog on desktop."
                                    urlOrId = ""
                                    name = ""
                                    showAddForm = false
                                }.onFailure {
                                    formError = it.message ?: "Save failed"
                                }
                            }
                        }
                    }
                ) { Text(if (busy) "Saving…" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddForm = false }) { Text(stringResource(R.string.nb_cancel)) }
            }
        )
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_yt_channels_count, merged.size), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Adding a channel does not fetch videos on the phone. Rebuild the catalog on a desktop.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showAddForm = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.admin_add_channel_btn)) }
                    OutlinedButton(
                        onClick = { showRebuildHelp = true },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.admin_rebuild_catalog)) }
                }
                if (statusMsg.isNotBlank()) {
                    Text(statusMsg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                merged.forEach { ch ->
                    Surface(
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${ch.subject} • ${ch.language} • ${ch.source}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (ch.source == "firestore") {
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        scope.launch {
                                            val res = AdminYouTubeChannelsStore.deleteChannel(context, ch.id)
                                            busy = false
                                            res.onSuccess {
                                                remote = AdminYouTubeChannelsStore.fetchRemote()
                                                statusMsg = "Removed ${ch.name}"
                                            }.onFailure {
                                                statusMsg = it.message ?: "Remove failed"
                                            }
                                        }
                                    }
                                ) { Text(stringResource(R.string.admin_remove)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_close)) }
        }
    )
}

@Composable
fun AdminStudyAppsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager
    var allowlist by remember { mutableStateOf(FocusConfigStore.getAllowlist(context).sorted()) }
    var allowYouTube by remember { mutableStateOf(FocusConfigStore.isAllowYouTubeStudy(context)) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        allowlist = FocusConfigStore.getAllowlist(context).sorted()
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_study_apps_count, allowlist.size), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.admin_allow_yt_focus), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = allowYouTube,
                        onCheckedChange = { checked ->
                            allowYouTube = checked
                            FocusConfigStore.setAllowYouTubeStudy(context, checked)
                            allowlist = FocusConfigStore.getAllowlist(context).sorted()
                        }
                    )
                }

                Button(
                    onClick = {
                        pickerLauncher.launch(Intent(context, AppPickerActivity::class.java))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.admin_add_study_app))
                }

                HorizontalDivider()

                allowlist.forEach { pkg ->
                    val label = remember(pkg) {
                        runCatching {
                            val appInfo = pm.getApplicationInfo(pkg, 0)
                            pm.getApplicationLabel(appInfo).toString()
                        }.getOrDefault(pkg)
                    }
                    val isProtected = remember(pkg) { FocusConfigStore.isProtectedPackage(context, pkg) }
                    Surface(
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text(pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isProtected) {
                                Text(stringResource(R.string.admin_protected), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        val nextCsv = allowlist.filterNot { it == pkg }.joinToString(",")
                                        FocusConfigStore.setAllowlistFromCsv(context, nextCsv)
                                        allowlist = FocusConfigStore.getAllowlist(context).sorted()
                                    }
                                ) { Text(stringResource(R.string.admin_remove)) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.nb_close)) }
        }
    )
}

@Composable
private fun DiagRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
