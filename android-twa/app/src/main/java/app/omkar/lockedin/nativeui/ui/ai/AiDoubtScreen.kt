package app.omkar.lockedin.nativeui.ui.ai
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.platform.LocalConfiguration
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
import app.omkar.lockedin.nativeui.ui.theme.IndigoBright
import app.omkar.lockedin.nativeui.ui.theme.IndigoDim
import app.omkar.lockedin.nativeui.ui.theme.IndigoPrimary
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.WindowWidthTier
import app.omkar.lockedin.nativeui.ui.theme.adaptiveLayoutMetrics
import app.omkar.lockedin.nativeui.ui.theme.GeometricFocusOrb
import app.omkar.lockedin.nativeui.ui.theme.SubjectVectorGlyph
import app.omkar.lockedin.nativeui.ui.theme.tabular
import app.omkar.lockedin.nativeui.ui.theme.windowWidthTier
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiDoubtScreen(
    uiState: AiDoubtUiState,
    onRefresh: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectMode: (TutorMode) -> Unit,
    onQuestionChange: (String) -> Unit,
    onSubmitDoubt: () -> Unit,
    onCancelDoubt: () -> Unit = {},
    onSaveToRevision: (DoubtHistoryEntry) -> Unit = {},
    onOpenHistoryEntry: (DoubtHistoryEntry) -> Unit,
    onOpenSampleDoubt: (SampleSolvedDoubt) -> Unit = {},
    onClearHistory: () -> Unit,
    onOpenByokSettings: () -> Unit,
    focusInputTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onRefresh()
    }

    val context = LocalContext.current
    var isSpeaking by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale("en", "IN")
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

    // In landscape the app hides LockedInTopBar, so the system status bar sits directly on top
    // of this pane. Inset the header so "AI Doubt Solver" and the BYOK chip stay clear of it.
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isLandscapeDeck = windowWidthTier(screenWidthDp) == WindowWidthTier.STUDY_DECK_720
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = Dimens.space2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GeometricFocusOrb(size = 28.dp, active = uiState.isLoading)
                    Column {
                        Text(
                            text = "AI Doubt Solver",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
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
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                    text = if (isReady) "${uiState.byokConfig.provider.shortName} Ready" else "Add BYOK Key",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isReady) EmeraldFocus else AmberStreak,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }

    item {
        StudyCoachCard()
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
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary, contentColor = TextPrimary),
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
                                .background(SlateSurface)
                                .border(1.dp, IndigoBright.copy(alpha = 0.35f), RoundedCornerShape(Dimens.radiusMd))
                                .clickable { onOpenSampleDoubt(sample) }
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
                                .background(if (selected) IndigoDim.copy(alpha = 0.65f) else SlateSurface)
                                .border(
                                    1.dp,
                                    if (selected) IndigoBright else SlateBorder,
                                    RoundedCornerShape(50)
                                )
                                .clickable { onSelectSubject(subject) }
                                .padding(horizontal = Dimens.space3, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SubjectVectorGlyph(
                                subject = subject,
                                tint = if (selected) IndigoBright else AmberStreak,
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
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (selected) IndigoPrimary.copy(alpha = 0.28f) else SlateSurface)
                                .border(
                                    1.dp,
                                    if (selected) IndigoBright else SlateBorder,
                                    RoundedCornerShape(Dimens.radiusSm)
                                )
                                .clickable { onSelectMode(mode) }
                                .padding(horizontal = Dimens.space3, vertical = 8.dp)
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) IndigoBright else TextSecondary,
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusMd))
                    .background(Brush.linearGradient(listOf(LockedInColors.TranslucentSlate9007, LockedInColors.TranslucentSlate9005)))
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusMd))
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
                        focusedBorderColor = IndigoBright,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = IndigoBright
                    ),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                )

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
                            containerColor = IndigoPrimary,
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
                        .border(1.dp, IndigoBright.copy(alpha = 0.4f), RoundedCornerShape(Dimens.radiusMd))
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
                                tint = IndigoBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${active.subject} • ${active.mode.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = IndigoBright,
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
                            onClick = {
                                if (isSpeaking) {
                                    runCatching { tts.stop() }
                                    isSpeaking = false
                                } else {
                                    val clean = active.answer
                                        .replace(Regex("```[\\s\\S]*?```"), " code snippet ")
                                        .replace(Regex("[*_`#>$\\\\]"), " ")
                                        .replace(Regex("\\s+"), " ")
                                        .trim()
                                        .take(2400)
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
                                tint = IndigoBright,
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

                    FormattedMarkdownAnswer(markdown = active.answer)

                    Text(
                        text = "Answered via ${active.providerName} (${active.modelName})",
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
                        .background(if (isSelected) SlateElevated else SlateSurface)
                        .border(
                            1.dp,
                            if (isSelected) IndigoBright.copy(alpha = 0.55f) else SlateBorder,
                            RoundedCornerShape(Dimens.radiusSm)
                        )
                        .clickable { onOpenHistoryEntry(entry) }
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
                            color = IndigoBright,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatHistoryTime(entry.timestampMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Text(
                        text = entry.question,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun FormattedMarkdownAnswer(markdown: String) {
    val lines = markdown.replace("\r\n", "\n").split("\n")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(ObsidianBg)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = codeLines.joinToString("\n"),
                        fontFamily = FontFamily.Monospace,
                        style = LockedInTypography.bodySmall,
                        lineHeight = 18.sp,
                        color = EmeraldFocus
                    )
                }
            } else if (trimmed.startsWith("$$") || trimmed.startsWith("\\[")) {
                val endMarker = if (trimmed.startsWith("$$")) "$$" else "\\]"
                val mathLines = mutableListOf<String>()
                val firstRemainder = trimmed.removePrefix("$$").removePrefix("\\[")
                if (firstRemainder.endsWith(endMarker) && firstRemainder.length > endMarker.length) {
                    mathLines.add(firstRemainder.removeSuffix(endMarker).trim())
                } else {
                    if (firstRemainder.isNotBlank()) mathLines.add(firstRemainder)
                    i++
                    while (i < lines.size) {
                        val cur = lines[i].trim()
                        if (cur.endsWith(endMarker)) {
                            val before = cur.removeSuffix(endMarker).trim()
                            if (before.isNotBlank()) mathLines.add(before)
                            break
                        }
                        mathLines.add(lines[i])
                        i++
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .background(ObsidianBg)
                        .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                        .padding(horizontal = Dimens.space3, vertical = 10.dp)
                ) {
                    FormulaCanvas(
                        latex = mathLines.joinToString(" "),
                        color = IndigoBright,
                        fontSizeSp = 17f
                    )
                }
            } else if (trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ")) {
                val heading = trimmed.dropWhile { it == '#' }.trim()
                Text(
                    text = parseInlineMarkdown(heading),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = IndigoBright
                )
            } else if (trimmed.isNotEmpty()) {
                val segments = FormulaParser.splitTextAndFormulas(trimmed)
                if (segments.any { it is TextOrFormulaSegment.Formula }) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space1),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space1)
                    ) {
                        segments.forEach { seg ->
                            when (seg) {
                                is TextOrFormulaSegment.Plain -> {
                                    if (seg.text.isNotEmpty()) {
                                        Text(
                                            text = parseInlineMarkdown(seg.text),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            lineHeight = 21.sp
                                        )
                                    }
                                }
                                is TextOrFormulaSegment.Formula -> {
                                    FormulaCanvas(
                                        latex = seg.latex,
                                        color = IndigoBright,
                                        fontSizeSp = if (seg.isDisplay) 17f else 15f
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = parseInlineMarkdown(trimmed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        lineHeight = 21.sp
                    )
                }
            }
            i++
        }
    }
}

private fun parseInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var idx = 0
    while (idx < text.length) {
        if (text.startsWith("**", idx)) {
            val end = text.indexOf("**", idx + 2)
            if (end > idx + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TextPrimary)) {
                    append(text.substring(idx + 2, end))
                }
                idx = end + 2
                continue
            }
        }
        if (text[idx] == '`') {
            val end = text.indexOf('`', idx + 1)
            if (end > idx + 1) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        color = EmeraldFocus,
                        background = ObsidianBg
                    )
                ) {
                    append(text.substring(idx + 1, end))
                }
                idx = end + 1
                continue
            }
        }
        append(text[idx])
        idx++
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
