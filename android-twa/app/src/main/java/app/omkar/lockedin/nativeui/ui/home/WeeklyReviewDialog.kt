package app.omkar.lockedin.nativeui.ui.home

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.nativeui.data.WeeklyReviewLogic
import app.omkar.lockedin.nativeui.data.WeeklyReviewRepository
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary

/**
 * T1: Weekly review prompt — 1-5 stars, optional 2-line comment (max 300 chars),
 * Skip, Submit (Firestore feedback collection), and optional WhatsApp share.
 */
@Composable
fun WeeklyReviewDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    var rating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    fun submitAndClose(shareWhatsApp: Boolean) {
        if (submitting || rating !in 1..5) return
        submitting = true
        WeeklyReviewRepository.submit(
            context = context,
            rating = rating,
            comment = comment,
            appVersion = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("")
        ) { sent ->
            submitting = false
            if (!sent) {
                Toast.makeText(context, "Saved — will send when online", Toast.LENGTH_SHORT).show()
            }
            if (shareWhatsApp) openWhatsAppShare(context, rating)
            onDismiss()
        }
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface1,
        title = {
            Text(
                text = "How was your week?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Rate your LockedIn Study experience this week.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (star in 1..5) {
                        Text(
                            text = if (star <= rating) "★" else "☆",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (star <= rating) EmeraldFocus else TextMuted,
                            modifier = Modifier
                                .clickable(enabled = !submitting) { rating = star }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { if (it.length <= WeeklyReviewLogic.MAX_COMMENT_CHARS) comment = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Comment (optional)", color = TextSecondary) },
                    placeholder = { Text("What worked, what should improve?", color = TextMuted) },
                    minLines = 2,
                    maxLines = 2,
                    enabled = !submitting
                )
                Text(
                    text = "${comment.length}/${WeeklyReviewLogic.MAX_COMMENT_CHARS}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.align(Alignment.End)
                )
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = { submitAndClose(shareWhatsApp = true) },
                    enabled = rating in 1..5 && !submitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Share via WhatsApp", color = TextPrimary)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { submitAndClose(shareWhatsApp = false) },
                enabled = rating in 1..5 && !submitting
            ) {
                Text("Submit", color = EmeraldFocus, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text("Skip", color = TextSecondary)
            }
        }
    )
}

private fun openWhatsAppShare(context: Context, rating: Int) {
    val msg = "I rated LockedIn Study $rating/5 — a focused study timer built for JEE/NEET prep."
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, msg)
    }
    val wa = Intent(intent).apply { setPackage("com.whatsapp") }
    runCatching { context.startActivity(wa) }.onFailure {
        runCatching { context.startActivity(Intent.createChooser(intent, "Share via WhatsApp")) }
            .onFailure { Toast.makeText(context, "Sharing unavailable", Toast.LENGTH_SHORT).show() }
    }
}
