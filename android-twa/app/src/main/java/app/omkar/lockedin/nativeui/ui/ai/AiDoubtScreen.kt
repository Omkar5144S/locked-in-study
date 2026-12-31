package app.omkar.lockedin.nativeui.ui.ai

import app.omkar.lockedin.nativeui.haptics.hapticClickable
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LockedInEmptyState
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import app.omkar.lockedin.nativeui.ui.theme.LockedInColors

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.omkar.lockedin.nativeui.motion.LocalReducedMotion
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.omkar.lockedin.nativeui.ai.TutorMode
import app.omkar.lockedin.nativeui.ui.theme.AmberDim
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.math.FormulaCanvas
import app.omkar.lockedin.nativeui.ui.math.FormulaParser
import app.omkar.lockedin.nativeui.ui.math.TextOrFormulaSegment
import app.omkar.lockedin.nativeui.ui.theme.EmeraldDim
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.theme.SubjectVectorGlyph
import app.omkar.lockedin.nativeui.ui.theme.tabular
import app.omkar.lockedin.nativeui.adaptive.LocalWindowSize
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import androidx.compose.runtime.rememberCoroutineScope
import app.omkar.lockedin.nativeui.data.FlashcardItem
import app.omkar.lockedin.nativeui.data.MistakeErrorClass
import app.omkar.lockedin.nativeui.data.RevisionDeck
import app.omkar.lockedin.nativeui.data.RevisionDeckStore
import app.omkar.lockedin.nativeui.data.StudyHistoryStore
import app.omkar.lockedin.nativeui.ui.ai.lesson.LessonMode
import app.omkar.lockedin.nativeui.ui.ai.lesson.LessonScreen
import app.omkar.lockedin.nativeui.ui.ai.mastery.DiagnosticTag
import app.omkar.lockedin.nativeui.ui.ai.mastery.DiagnosticTagChips
import app.omkar.lockedin.nativeui.ui.ai.mastery.FlashcardDraft
import app.omkar.lockedin.nativeui.ui.ai.mastery.MasteryRepository
import app.omkar.lockedin.nativeui.ui.ai.mastery.PracticeQuestion
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiDoubtScreen(
    uiState: AiDoubtUiState,
    onRefresh: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectMode: (TutorMode) -> Unit,
    onQuestionChange: (String) -> Unit,
    onSubmitDoubt: () -> Unit,
    onExplainThisMoment: () -> Unit = {},
    onAttachImage: (String) -> Unit = {},
    onClearAttachment: () -> Unit = {},
    onCancelDoubt: () -> Unit = {},
    onSaveToRevision: (DoubtHistoryEntry) -> Unit = {},
    onOpenHistoryEntry: (DoubtHistoryEntry) -> Unit,
    onOpenSampleDoubt: (SampleSolvedDoubt) -> Unit = {},
    onClearHistory: () -> Unit,
    onOpenByokSettings: () -> Unit,
    onToggleSearchAllNotesOffline: (Boolean) -> Unit = {},
    onOpenCitation: (String) -> Unit = {},
    focusInputTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefresh()
    }

    val context = LocalContext.current
    var showDocumentImporter by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Screenshot"
            onAttachImage(name)
        }
    }
    var isSpeaking by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.Builder().setLanguage("en").setRegion("IN").build()
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { isSpeaking = true }
                    override fun onDone(utteranceId: String?) { isSpeaking = false }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { isSpeaking = false }
                })
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            runCatching { tts.stop() }
            runCatching { tts.shutdown() }
        }
    }

    // R2 Mastery Loop: guided lesson (deterministic whiteboard) + doubt practice.
    var showGuidedLesson by remember { mutableStateOf(false) }
    var doubtPractice by remember { mutableStateOf<List<PracticeQuestion>>(emptyList()) }
    var doubtPracticeFor by remember { mutableStateOf("") }
    val masteryScope = rememberCoroutineScope()

    fun saveDraftsToMasteryDeck(drafts: List<FlashcardDraft>) {
        val byId = LinkedHashMap<String, FlashcardItem>()
        RevisionDeckStore.loadDeck(context, "mastery")?.cards?.forEach { byId[it.id] = it }
        drafts.forEach { draft ->
            byId[draft.id] = FlashcardItem(
                id = draft.id,
                deckId = "mastery",
                subject = draft.topic.ifBlank { uiState.selectedSubject },
                front = draft.front,
                back = draft.back,
                sourceTag = "Mastery" + if (draft.sourceNoteId.isNullOrBlank()) "" else " • note ${draft.sourceNoteId}"
            )
        }
        val masteryDeck = RevisionDeck(deckId = "mastery", title = "Mastery Practice", subject = "All", cards = byId.values.toList())
        val appCtx = context.applicationContext
        masteryScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            RevisionDeckStore.saveDeck(appCtx, masteryDeck)
        }
    }

    if (showGuidedLesson) {
        LessonScreen(
            question = uiState.questionInput,
            subject = uiState.selectedSubject,
            mode = LessonMode.CONCEPT,
            onBack = { showGuidedLesson = false },
            onOpenDeck = { drafts ->
                saveDraftsToMasteryDeck(drafts)
                Toast.makeText(context, "Saved ${drafts.size} card(s) to Mastery Practice", Toast.LENGTH_SHORT).show()
            }
        )
        return
    }

    // In landscape the app hides LockedInTopBar, so the system status bar sits directly on top
    // of this pane. Inset the header so "AI Doubt Solver" and the BYOK chip stay clear of it.
    val windowSize = LocalWindowSize.current
    val screenWidthDp = windowSize.widthDp
    val isLandscapeDeck = windowSize.useNavRail || windowWidthTier(screenWidthDp) == WindowWidthTier.STUDY_DECK_720
    val metrics = adaptiveLayoutMetrics(screenWidthDp)
    val uriHandler = LocalUriHandler.current
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(focusInputTrigger) {
        if (focusInputTrigger > 0) {
            runCatching { inputFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (isLandscapeDeck) Modifier.statusBarsPadding() else Modifier),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = metrics.maxContentWidthDp.dp),
        contentPadding = PaddingValues(horizontal = metrics.horizontalPaddingDp.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(metrics.gutterDp.dp)
    ) {
        // Header + Quick BYOK Key Status Badge
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isNarrowPane = maxWidth < 340.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = Dimens.space2),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrowPane) 8.dp else 10.dp)
                    ) {
                        GeometricFocusOrb(size = if (isNarrowPane) 24.dp else 28.dp, active = uiState.isLoading)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Doubt Solver",
                                style = if (isNarrowPane) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = uiState.streamName,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val isReady = uiState.byokConfig.isConfigured
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isReady) EmeraldDim.copy(alpha = 0.35f)
                                else AmberDim.copy(alpha = 0.32f)
                            )
                            .border(
                                1.dp,
                                if (isReady) EmeraldFocus.copy(alpha = 0.55f)
                                else AmberStreak.copy(alpha = 0.55f),
                                RoundedCornerShape(50)
                            )
                            .clickable(onClick = onOpenByokSettings)
                            .padding(horizontal = if (isNarrowPane) 8.dp else 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isReady) EmeraldFocus else AmberStreak)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = "BYOK Key",
                            tint = if (isReady) EmeraldFocus else AmberStreak,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = when {
                                isNarrowPane && isReady -> "Ready"
                                isNarrowPane -> "Add Key"
                                isReady -> "${uiState.byokConfig.provider.shortName} Ready"
                                else -> "Add BYOK Key"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isReady) EmeraldFocus else AmberStreak,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
    }

    item {
        StudyCoachCard()
    }

    item(key = "invalid_byok_banner") {
        val showInvalidKeyBanner by app.omkar.lockedin.nativeui.ai.AiDiagnostics.invalidKeyBannerVisible.collectAsState()
        if (showInvalidKeyBanner) {
            InvalidByokKeyBanner(
                onOpenSettings = onOpenByokSettings,
                onDismiss = { app.omkar.lockedin.nativeui.ai.AiDiagnostics.dismissInvalidKey() }
            )
        }
    }

    // Milestone H9: Doubt Threads (F9)
    item {
        DoubtThreadsPanel(
            defaultSubject = uiState.selectedSubject.ifBlank { "General" },
            defaultChapter = "General"
        )
    }

    if (!uiState.byokConfig.isConfigured) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(AmberDim.copy(alpha = 0.22f))
                    .border(1.dp, AmberStreak.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusMd))
                    .padding(Dimens.space3),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberStreak) // decorative
                    Text(
                        text = "3-Step Free Gemini Key Setup (BYOK)",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberStreak,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "1. Open Google AI Studio (free tier, no card needed).",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TextPrimary
                    )
                    Text(
                        text = "2. Tap \"Create API key\" and copy your AIza... key.",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TextSecondary
                    )
                    Text(
                        text = "3. Paste below — keys stay encrypted on-device in ByokVault.",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = TextSecondary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri("https://aistudio.google.com/apikey") } },
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = AmberStreak) // decorative
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(stringResource(R.string.ai_get_free_key), color = TextPrimary, maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = onOpenByokSettings,
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = LocalLockedInPalette.current.primary, contentColor = TextPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(14.dp), tint = TextPrimary) // decorative
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(stringResource(R.string.ai_setup_key), maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Try 1-Tap Sample Solved Doubts (Zero Key Needed)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiDoubtViewModel.SAMPLE_SOLVED_DOUBTS.forEach { sample ->
                        Column(
                            modifier = Modifier
                                .width(196.dp)
                                .clip(RoundedCornerShape(Dimens.radiusMd))
                                .background(LocalLockedInPalette.current.surface1)
                                .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusMd))
                                .hapticClickable { onOpenSampleDoubt(sample) }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                SubjectVectorGlyph(subject = sample.subject, tint = AmberStreak, size = 12.dp)
                                Text(
                                    text = sample.subject,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberStreak,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = sample.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sample.question,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

        // Stream Subject Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Subject",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    uiState.subjects.forEach { subject ->
                        val selected = subject == uiState.selectedSubject
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) LocalLockedInPalette.current.primaryDim.copy(alpha = 0.65f) else LocalLockedInPalette.current.surface1)
                                .border(
                                    1.dp,
                                    if (selected) LocalLockedInPalette.current.primaryBright else SlateBorder,
                                    RoundedCornerShape(50)
                                )
                                .hapticClickable { onSelectSubject(subject) }
                                .padding(horizontal = Dimens.space3, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SubjectVectorGlyph(
                                subject = subject,
                                tint = if (selected) LocalLockedInPalette.current.primaryBright else AmberStreak,
                                size = 12.dp
                            )
                            Text(
                                text = subject,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) TextPrimary else TextSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Tutor Mode Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Explanation Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    TutorMode.entries.forEach { mode ->
                        val selected = mode == uiState.selectedMode
                        val modeAccent = app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.accentFor(mode)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (selected) modeAccent.copy(alpha = 0.22f) else LocalLockedInPalette.current.surface1)
                                .border(
                                    1.dp,
                                    if (selected) modeAccent else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .hapticClickable { onSelectMode(mode) }
                                .padding(horizontal = Dimens.space3, vertical = 8.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) modeAccent else TextSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // Question Input Card
        item {
            val activeAccent = app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.accentFor(uiState.selectedMode)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.headerGradient(0.10f))
                    .border(1.dp, activeAccent.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusMd))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.questionInput,
                    onValueChange = onQuestionChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester),
                    minLines = 3,
                    maxLines = 6,
                    placeholder = {
                        Text(
                            text = "Paste a ${uiState.selectedSubject} problem, equation, or concept doubt...",
                            color = TextMuted
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LocalLockedInPalette.current.primaryBright,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = LocalLockedInPalette.current.primaryBright
                    ),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                )

                if (uiState.videoContext != null || uiState.attachedImageLabel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.videoContext != null) {
                            OutlinedButton(
                                onClick = onExplainThisMoment,
                                enabled = !uiState.isLoading,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "Explain This Moment (${TheaterLayoutLogic.formatTimestamp(uiState.videoContext.timestampSec)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (uiState.attachedImageLabel != null) {
                            OutlinedButton(
                                onClick = onClearAttachment,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${uiState.attachedImageLabel} ✕",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = { imagePicker.launch("image/*") },
                                enabled = !uiState.isLoading,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Attach Photo",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showDocumentImporter = true },
                        enabled = !uiState.isLoading,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Scan Photo / PDF",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = "OCR + auto-extract DPPs & notes",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!uiState.byokConfig.isConfigured) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allNotesOn = uiState.searchAllNotesOffline
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (allNotesOn) LocalLockedInPalette.current.primaryDim
                                    else LocalLockedInPalette.current.surface1
                                )
                                .border(
                                    1.dp,
                                    if (allNotesOn) LocalLockedInPalette.current.primaryBright else SlateBorder,
                                    RoundedCornerShape(50)
                                )
                                .hapticClickable { onToggleSearchAllNotesOffline(!allNotesOn) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (allNotesOn) "✓ Search all notes (offline)" else "Search all notes (offline)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allNotesOn) LocalLockedInPalette.current.primaryBright else TextSecondary,
                                fontWeight = if (allNotesOn) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = "Zero key needed",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonAlert,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onSubmitDoubt,
                            enabled = !uiState.isLoading
                        ) {
                            Text(
                                text = app.omkar.lockedin.nativeui.ai.AiOfflinePolicy.RETRY,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                } else if (!uiState.statusMessage.isNullOrBlank()) {
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldFocus
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.selectedMode.shortHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        modifier = Modifier.weight(1f).padding(end = Dimens.space2),
                        maxLines = 2
                    )
                    val micContext = LocalContext.current
                    val speechAvailable = remember {
                        app.omkar.lockedin.nativeui.ai.VoiceTutorHelper.isSpeechRecognitionAvailable(micContext)
                    }
                    val voiceLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
                    ) { result ->
                        val spoken = result.data
                            ?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                            ?.firstOrNull()
                            ?.trim()
                        if (!spoken.isNullOrEmpty()) {
                            val next = if (uiState.questionInput.isBlank()) spoken else "${uiState.questionInput.trim()} $spoken"
                            onQuestionChange(next)
                        }
                    }
                    if (speechAvailable) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    voiceLauncher.launch(app.omkar.lockedin.nativeui.ai.VoiceTutorHelper.buildRecognizerIntent())
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice input",
                                tint = app.omkar.lockedin.nativeui.ui.theme.AiTutorColors.StepByStepCyan
                            )
                        }
                    }
                    if (uiState.isLoading) {
                        OutlinedButton(
                            onClick = onCancelDoubt,
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            modifier = Modifier.padding(end = Dimens.space2)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(15.dp), tint = TextSecondary) // decorative
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.nb_cancel), color = TextSecondary, maxLines = 1, softWrap = false)
                        }
                    }
                    Button(
                        onClick = onSubmitDoubt,
                        enabled = uiState.questionInput.isNotBlank() && !uiState.isLoading,
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LocalLockedInPalette.current.primary,
                            contentColor = TextPrimary
                        )
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.ai_solving), maxLines = 1, softWrap = false)
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = null, // decorative
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.ai_solve), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Active Solution Card
        val active = uiState.activeEntry
        if (active != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusMd))
                        .background(SlateElevated)
                        .border(1.dp, LocalLockedInPalette.current.primaryBright.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusMd))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null, // decorative
                                tint = LocalLockedInPalette.current.primaryBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${active.subject} • ${active.mode.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = LocalLockedInPalette.current.primaryBright,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.ai_answer_label), active.answer))
                                Toast.makeText(context, "Answer copied", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy answer", tint = TextSecondary, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(stringResource(R.string.nb_copy), color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveToRevision(active)
                                Toast.makeText(context, "Saved to Revision Deck", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = EmeraldFocus, modifier = Modifier.size(15.dp)) // decorative
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(stringResource(R.string.nb_save), color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { showGuidedLesson = true },
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Guided Lesson", color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                masteryScope.launch {
                                    val source = "${active.question}\n\n${active.answer}"
                                    MasteryRepository.practiceQuestions(context, source)
                                        .onSuccess { qs -> doubtPractice = qs; doubtPracticeFor = active.id }
                                        .onFailure { Toast.makeText(context, it.message ?: "Practice failed", Toast.LENGTH_LONG).show() }
                                    MasteryRepository.makeFlashcards(context, source)
                                        .onSuccess { drafts -> saveDraftsToMasteryDeck(drafts) }
                                        .onFailure { /* practice questions already surfaced any setup problem */ }
                                }
                            },
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Practice + Remember", color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                if (isSpeaking) {
                                    runCatching { tts.stop() }
                                    isSpeaking = false
                                } else {
                                    val clean = MarkdownLatexParser.stripMarkdownForPreview(
                                        active.answer.replace(Regex("```[\\s\\S]*?```"), " code snippet ")
                                    ).take(2400)
                                    if (clean.isNotEmpty()) {
                                        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "ai_${active.id}")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                                contentDescription = null, // decorative
                                tint = LocalLockedInPalette.current.primaryBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(if (isSpeaking) "Stop" else "Listen", color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }

                    Text(
                        text = active.question,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        fontWeight = FontWeight.Medium
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(SlateBorder)
                    )

                    if (active.answer.isBlank() && uiState.isLoading) {
                        AiTypingIndicator()
                    } else {
                        SenseiMarkdownText(markdown = active.answer)
                    }

                    if (active.citations.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Sources from your notes",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                active.citations.forEach { citation ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(LocalLockedInPalette.current.surface2)
                                            .border(
                                                1.dp,
                                                LocalLockedInPalette.current.primaryBright.copy(alpha = 0.45f),
                                                RoundedCornerShape(50)
                                            )
                                            .hapticClickable { onOpenCitation(citation.noteId) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Source: ${citation.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = LocalLockedInPalette.current.primaryBright,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (doubtPracticeFor == active.id && doubtPractice.isNotEmpty()) {
                        doubtPractice.forEach { practiceQuestion ->
                            DoubtPracticeBlock(practiceQuestion) { tag ->
                                val errorClass = when (tag) {
                                    DiagnosticTag.CONCEPT_GAP -> MistakeErrorClass.CONCEPT
                                    DiagnosticTag.TRAP_MISREAD -> MistakeErrorClass.MISREAD
                                    DiagnosticTag.CALC_SLIP -> MistakeErrorClass.ALGEBRA
                                    DiagnosticTag.TIME_PRESSURE -> MistakeErrorClass.TIME_PRESSURE
                                    null -> MistakeErrorClass.CONCEPT
                                }
                                StudyHistoryStore.logNotebookMistake(
                                    context, active.subject, errorClass,
                                    "Doubt practice: ${practiceQuestion.prompt.take(100)}"
                                )
                                RevisionDeckStore.syncMistakeRevisionDeck(context)
                            }
                        }
                    }

                    Text(
                        text = if (active.fromCache) {
                            "Served from local cache · ${active.providerName} (${active.modelName})"
                        } else {
                            "Answered via ${active.providerName} (${active.modelName})"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        // Doubt History
        if (uiState.history.isEmpty()) {
            item {
                LockedInEmptyState(
                    icon = Icons.Rounded.History,
                    message = "No doubts yet. Ask your first question above and it will appear here."
                )
            }
        }
        if (uiState.history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null, // decorative
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Recent Doubts (${uiState.history.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null, // decorative
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.ai_clear), color = TextMuted)
                    }
                }
            }

            items(uiState.history, key = { it.id }) { entry ->
                val isSelected = entry.id == uiState.activeEntry?.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(if (isSelected) SlateElevated else LocalLockedInPalette.current.surface1)
                        .border(
                            1.dp,
                            if (isSelected) LocalLockedInPalette.current.primaryBright.copy(alpha = 0.55f) else SlateBorder,
                            RoundedCornerShape(Dimens.radiusSm)
                        )
                        .hapticClickable { onOpenHistoryEntry(entry) }
                        .padding(Dimens.space3),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space1)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${entry.subject} • ${entry.mode.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLockedInPalette.current.primaryBright,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatHistoryTime(entry.timestampMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = MarkdownLatexParser.stripMarkdownForPreview(entry.question),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
    if (showDocumentImporter) {
        app.omkar.lockedin.nativeui.ocr.DocumentImportSheet(
            purpose = app.omkar.lockedin.nativeui.ocr.DocumentImportPurpose.STUDENT_REFERENCE,
            defaultSubject = uiState.selectedSubject,
            onDismiss = { showDocumentImporter = false },
            onSendToAiTutor = { extractedQ, extractedSubject ->
                val matched = uiState.subjects.firstOrNull { it.equals(extractedSubject, ignoreCase = true) }
                if (matched != null) onSelectSubject(matched)
                onQuestionChange(extractedQ)
            }
        )
    }
    }
}

/**
 * v3.6.11 G3: Animated 3-dot typing indicator rendered while waiting for the first streamed token.
 * Uses GPU-composited `graphicsLayer { alpha }` transitions and respects [LocalReducedMotion].
 */
@Composable
fun AiTypingIndicator(
    modifier: Modifier = Modifier,
    label: String = "Sensei is thinking"
) {
    val reducedMotion = LocalReducedMotion.current
    val transition = if (reducedMotion) null else rememberInfiniteTransition(label = "ai_typing_dots")
    val dotColor = LocalLockedInPalette.current.primaryBright
    Row(
        modifier = modifier.semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { idx ->
                val alphaState = transition?.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 480, delayMillis = idx * 140, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "ai_typing_dot_$idx"
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer { alpha = alphaState?.value ?: 0.85f }
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
private fun DoubtPracticeBlock(
    question: PracticeQuestion,
    onWrong: (DiagnosticTag?) -> Unit
) {
    var picked by remember(question.id) { mutableStateOf<Int?>(null) }
    var tag by remember(question.id) { mutableStateOf<DiagnosticTag?>(null) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(question.prompt, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        question.options.forEachIndexed { index, option ->
            val isPicked = picked == index
            val isCorrect = index == question.answerIndex
            OutlinedButton(
                onClick = {
                    picked = index
                    if (!isCorrect) onWrong(tag)
                },
                shape = RoundedCornerShape(Dimens.radiusSm),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    (if (isPicked && isCorrect) "✓ " else if (isPicked) "✗ " else "") + option,
                    color = TextPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false
                )
            }
        }
        if (picked != null && picked != question.answerIndex) {
            DiagnosticTagChips(selected = tag, onSelect = { tag = it; onWrong(it) })
        }
        if (picked != null && question.explanation.isNotBlank()) {
            Text(question.explanation, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

private fun formatHistoryTime(ts: Long): String {
    if (ts <= 0L) return ""
    return try {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))
    } catch (_: Exception) {
        ""
    }
}
