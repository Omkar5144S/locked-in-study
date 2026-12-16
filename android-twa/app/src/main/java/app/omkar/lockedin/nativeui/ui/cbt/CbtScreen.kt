package app.omkar.lockedin.nativeui.ui.cbt
import androidx.compose.ui.res.stringResource
import app.omkar.lockedin.R
import app.omkar.lockedin.nativeui.ui.theme.LockedInTypography
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.omkar.lockedin.nativeui.data.CbtQuestionStatus
import app.omkar.lockedin.nativeui.data.CbtSessionState
import app.omkar.lockedin.nativeui.data.CbtSessionStore
import app.omkar.lockedin.nativeui.data.CbtSubject
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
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
import kotlinx.coroutines.delay

@Composable
fun CbtScreen(
    onDismiss: () -> Unit,
    onSessionLogged: () -> Unit = {}
) {
    val context = LocalContext.current
    var session by remember { mutableStateOf(CbtSessionStore.startNewSession()) }
    var remainingSeconds by remember { mutableIntStateOf(session.remainingSeconds()) }
    var showSubmitConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(session.sessionId, session.isSubmitted) {
        while (!session.isSubmitted) {
            delay(1000L)
            val now = SystemClock.elapsedRealtime()
            val rem = session.remainingSeconds(now)
            remainingSeconds = rem
            if (rem <= 0) {
                val (submitted, _) = CbtSessionStore.submitSessionIdempotent(context, session, now)
                session = submitted
                onSessionLogged()
                break
            } else {
                session = CbtSessionStore.tickActiveQuestion(session, 1)
            }
        }
    }

    val activeQ = session.questions.getOrElse(session.currentQuestion - 1) { session.questions.first() }
    val doSubmit: () -> Unit = {
        val wasSubmitted = session.isSubmitted
        val (submitted, _) = CbtSessionStore.submitSessionIdempotent(context, session)
        session = submitted
        if (!wasSubmitted) onSessionLogged()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = ObsidianBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 14.dp, end = 14.dp, top = Dimens.space2, bottom = Dimens.space3)
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Quiz, contentDescription = null, tint = IndigoBright) // decorative
                    Column {
                        Text(
                            text = "JEE CBT Mock",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (session.isSubmitted) "Completed & Logged" else "NTA 75Q • 180m Simulator",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (session.isSubmitted) EmeraldFocus else TextSecondary
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    val hrs = remainingSeconds / 3600
                    val mins = (remainingSeconds % 3600) / 60
                    val secs = remainingSeconds % 60
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(if (remainingSeconds < 600) CrimsonAlert.copy(alpha = 0.2f) else SlateElevated)
                            .border(
                                1.dp,
                                if (remainingSeconds < 600) CrimsonAlert else SlateBorder,
                                RoundedCornerShape(Dimens.radiusSm)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
                    ) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = null, // decorative
                            tint = if (remainingSeconds < 600) CrimsonAlert else AmberStreak,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "%02d:%02d:%02d".format(hrs, mins, secs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (remainingSeconds < 600) CrimsonAlert else TextPrimary
                        )
                    }
                    if (!session.isSubmitted) {
                        Button(
                            onClick = { showSubmitConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus),
                            shape = RoundedCornerShape(Dimens.radiusSm)
                        ) {
                            Text(stringResource(R.string.pyq_submit), color = ObsidianBg, fontWeight = FontWeight.Bold, style = LockedInTypography.bodySmall)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close CBT", tint = TextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (session.isSubmitted) {
                CbtSummaryView(
                    session = session,
                    onSelfGrade = { qNum, correct ->
                        session = CbtSessionStore.setSelfGrade(session, qNum, correct)
                    },
                    onDone = onDismiss
                )
            } else {
                // Subject section tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                ) {
                    CbtSubject.entries.forEach { subj ->
                        val isActive = activeQ.subject == subj
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(Dimens.radiusSm))
                                .background(if (isActive) IndigoDim else SlateElevated)
                                .border(1.dp, if (isActive) IndigoBright else SlateBorder, RoundedCornerShape(Dimens.radiusSm))
                                .clickable { session = CbtSessionStore.selectQuestion(session, subj.startQ) }
                                .padding(vertical = Dimens.space2),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${subj.label} (${subj.startQ}-${subj.endQ})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) IndigoBright else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.space3)
                ) {
                    // Active Question Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusLg))
                            .background(SlateSurface)
                            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                            .padding(Dimens.space4),
                        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Question ${activeQ.number} of ${CbtSessionStore.TOTAL_QUESTIONS}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "${activeQ.subject.label} · ${activeQ.activeSeconds}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = IndigoBright
                            )
                        }
                        Text(
                            text = "Select your OMR response for Q${activeQ.number} from your DPP / question paper:",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf("A", "B", "C", "D").forEach { opt ->
                                val selected = activeQ.selectedOption == opt
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(Dimens.radiusSm))
                                        .background(if (selected) EmeraldFocus.copy(alpha = 0.22f) else SlateElevated)
                                        .border(
                                            1.5.dp,
                                            if (selected) EmeraldFocus else SlateBorder,
                                            RoundedCornerShape(Dimens.radiusSm)
                                        )
                                        .clickable {
                                            val next = if (selected) null else opt
                                            session = CbtSessionStore.selectOption(session, activeQ.number, next)
                                        }
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = opt,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) EmeraldFocus else TextPrimary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    session = CbtSessionStore.selectOption(session, activeQ.number, null)
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(Dimens.radiusSm)
                            ) {
                                Text(stringResource(R.string.ai_clear), color = TextSecondary, style = LockedInTypography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    val toggled = CbtSessionStore.toggleMarkForReview(session, activeQ.number)
                                    val nextQ = if (activeQ.number < CbtSessionStore.TOTAL_QUESTIONS) activeQ.number + 1 else 1
                                    session = CbtSessionStore.selectQuestion(toggled, nextQ)
                                },
                                modifier = Modifier.weight(1.3f),
                                shape = RoundedCornerShape(Dimens.radiusSm)
                            ) {
                                Icon(
                                    Icons.Rounded.Bookmark,
                                    contentDescription = null, // decorative
                                    tint = AmberStreak,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (activeQ.markedForReview) "Unmark" else "Mark & Next",
                                    color = AmberStreak,
                                    style = LockedInTypography.bodySmall)
                            }
                            Button(
                                onClick = {
                                    val nextQ = if (activeQ.number < CbtSessionStore.TOTAL_QUESTIONS) activeQ.number + 1 else 1
                                    session = CbtSessionStore.selectQuestion(session, nextQ)
                                },
                                modifier = Modifier.weight(1.2f),
                                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                shape = RoundedCornerShape(Dimens.radiusSm)
                            ) {
                                Text(stringResource(R.string.cbt_save_and_next), style = LockedInTypography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // 1-75 Question Palette
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusLg))
                            .background(SlateSurface)
                            .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Question Palette (1–75)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(Dimens.space1)
                        ) {
                            CbtQuestionStatus.entries.forEach { st ->
                                val c = statusColor(st)
                                val count = session.questions.count { it.status == st }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.space1)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(RoundedCornerShape(Dimens.radiusXs))
                                            .background(c)
                                    )
                                    Text("${st.label}: $count", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            session.questions.forEach { q ->
                                val bg = statusColor(q.status)
                                val isCur = q.number == session.currentQuestion
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(Dimens.radiusXs))
                                        .background(bg.copy(alpha = if (q.status == CbtQuestionStatus.NOT_VISITED) 0.45f else 0.85f))
                                        .border(
                                            width = if (isCur) 2.dp else 1.dp,
                                            color = if (isCur) Color.White else SlateBorder,
                                            shape = RoundedCornerShape(Dimens.radiusXs)
                                        )
                                        .clickable { session = CbtSessionStore.selectQuestion(session, q.number) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${q.number}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        val summary = CbtSessionStore.computeSummary(session)
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text(stringResource(R.string.cbt_submit_mock_q)) },
            text = {
                Text(
                    "Attempted: ${summary.attempted} / ${summary.totalQuestions}\n" +
                        "Marked for Review: ${summary.marked}\n" +
                        "This will log your session to Study History."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        doSubmit()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                ) {
                    Text(stringResource(R.string.cbt_submit_test), color = ObsidianBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text(stringResource(R.string.cbt_continue_test))
                }
            }
        )
    }
}

@Composable
private fun CbtSummaryView(
    session: CbtSessionState,
    onSelfGrade: (questionNumber: Int, isCorrect: Boolean?) -> Unit,
    onDone: () -> Unit
) {
    val summary = remember(session) { CbtSessionStore.computeSummary(session) }
    val attemptedList = remember(session) { session.questions.filter { it.selectedOption != null } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Dimens.space3)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Dimens.radiusLg))
                .background(SlateSurface)
                .border(1.dp, EmeraldFocus.copy(alpha = 0.45f), RoundedCornerShape(Dimens.radiusLg))
                .padding(Dimens.space4),
            verticalArrangement = Arrangement.spacedBy(Dimens.space2)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldFocus) // decorative
                Text(
                    text = "Post-Test Accuracy & Pace Summary",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
            Text(
                text = "Attempted: ${summary.attempted} / ${summary.totalQuestions}  •  " +
                    "Elapsed: ${summary.elapsedMinutes}m  •  " +
                    "Avg Pace: ${summary.avgSecondsPerQuestion}s/Q",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Text(
                text = "Physics: ${summary.physicsAttempted}/25  •  Chemistry: ${summary.chemistryAttempted}/25  •  Maths: ${summary.mathsAttempted}/25",
                style = MaterialTheme.typography.bodySmall,
                color = IndigoBright
            )
            if (summary.estimatedScore != null && summary.accuracyPercent != null) {
                Text(
                    text = "Self-Graded Score: ${summary.estimatedScore} (+4/-1)  •  Accuracy: ${summary.accuracyPercent}%",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldFocus
                )
            }
        }

        if (attemptedList.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusLg))
                    .background(SlateSurface)
                    .border(1.dp, SlateBorder, RoundedCornerShape(Dimens.radiusLg))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.space2)
            ) {
                Text(
                    text = "Optional Quick Self-Check (+4 / -1)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                attemptedList.forEach { q ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Q${q.number} (${q.subject.label}) · Ans: ${q.selectedOption} · ${q.activeSeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (q.isCorrect == true) EmeraldFocus.copy(alpha = 0.25f) else SlateElevated)
                                    .clickable { onSelfGrade(q.number, if (q.isCorrect == true) null else true) }
                                    .padding(horizontal = Dimens.space2, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = "Correct", tint = EmeraldFocus, modifier = Modifier.size(15.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Dimens.radiusXs))
                                    .background(if (q.isCorrect == false) CrimsonAlert.copy(alpha = 0.25f) else SlateElevated)
                                    .clickable { onSelfGrade(q.number, if (q.isCorrect == false) null else false) }
                                    .padding(horizontal = Dimens.space2, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Incorrect", tint = CrimsonAlert, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
            shape = RoundedCornerShape(Dimens.radiusMd)
        ) {
            Text(stringResource(R.string.nb_done), fontWeight = FontWeight.Bold)
        }
    }
}

private fun statusColor(status: CbtQuestionStatus): Color = when (status) {
    CbtQuestionStatus.NOT_VISITED -> SlateElevated
    CbtQuestionStatus.NOT_ANSWERED -> CrimsonAlert
    CbtQuestionStatus.ANSWERED -> EmeraldFocus
    CbtQuestionStatus.MARKED_FOR_REVIEW -> AmberStreak
    CbtQuestionStatus.ANSWERED_AND_MARKED -> IndigoPrimary
}
