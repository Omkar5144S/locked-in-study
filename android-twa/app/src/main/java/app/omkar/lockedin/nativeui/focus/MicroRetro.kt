package app.omkar.lockedin.nativeui.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Post-Session Micro-Retro (v3.3.0.8 G4).
 * Direct Firestore write to users/{uid}/session_retros/{sessionId} — no Room entity.
 * Skip never writes and never blocks session end.
 */
enum class MicroRetroRating(val wireValue: String, val label: String) {
    SOLID("SOLID", "✓ Solid"),
    PARTIAL("PARTIAL", "~ Partial"),
    STUCK("STUCK", "✗ Stuck")
}

data class MicroRetroRecord(
    val sessionId: String,
    val rating: MicroRetroRating,
    val note: String,
    val timestampMs: Long
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "sessionId" to sessionId,
        "rating" to rating.wireValue,
        "note" to note.trim().take(MAX_NOTE_CHARS),
        "timestamp" to timestampMs
    )

    companion object {
        const val COLLECTION = "session_retros"
        const val MAX_NOTE_CHARS = 200
    }
}

fun interface MicroRetroWriter {
    fun write(path: String, fields: Map<String, Any>)
}

class MicroRetroController(
    private val writer: MicroRetroWriter,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private val dismissedSessionIds = mutableSetOf<String>()

    fun shouldShowFor(sessionId: String): Boolean {
        if (sessionId.isBlank()) return false
        return sessionId !in dismissedSessionIds
    }

    fun submit(
        uid: String,
        sessionId: String,
        rating: MicroRetroRating,
        note: String
    ): MicroRetroRecord? {
        if (uid.isBlank() || sessionId.isBlank()) return null
        val sanitizedNote = note.trim().take(MicroRetroRecord.MAX_NOTE_CHARS)
        val record = MicroRetroRecord(
            sessionId = sessionId,
            rating = rating,
            note = sanitizedNote,
            timestampMs = nowMs()
        )
        writer.write(
            path = "users/$uid/${MicroRetroRecord.COLLECTION}/$sessionId",
            fields = record.toFirestoreMap()
        )
        dismissedSessionIds.add(sessionId)
        return record
    }

    fun skip(sessionId: String) {
        if (sessionId.isNotBlank()) {
            dismissedSessionIds.add(sessionId)
        }
    }
}

@Composable
fun PostSessionMicroRetroCard(
    onSubmit: (MicroRetroRating, String) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    var note by remember { mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "How did that session go?",
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MicroRetroRating.entries.forEach { rating ->
                if (rating == MicroRetroRating.SOLID) {
                    Button(
                        onClick = { onSubmit(rating, note) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(rating.label, maxLines = 1, softWrap = false)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSubmit(rating, note) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(rating.label, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(MicroRetroRecord.MAX_NOTE_CHARS) },
            label = { Text("Optional 1-line note (${note.length}/${MicroRetroRecord.MAX_NOTE_CHARS})") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onSkip) {
                Text("Skip")
            }
        }
    }
}
