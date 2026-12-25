package app.omkar.lockedin.nativeui.focus

import android.content.Context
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
import org.json.JSONArray
import org.json.JSONObject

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

/**
 * Lightweight local ring buffer for the latest 3 [MicroRetroRecord]s (v3.4.0).
 * Backed by SharedPreferences JSON — no Room migration, works offline.
 */
object MicroRetroRingBuffer {
    const val PREFS_NAME = "locked_in_micro_retros"
    const val KEY_RETROS_JSON = "recent_retros_json"
    const val MAX_ENTRIES = 3

    fun append(
        existing: List<MicroRetroRecord>,
        record: MicroRetroRecord,
        maxEntries: Int = MAX_ENTRIES
    ): List<MicroRetroRecord> {
        if (maxEntries <= 0) return emptyList()
        return (existing.filterNot { it.sessionId == record.sessionId } + record)
            .sortedByDescending { it.timestampMs }
            .take(maxEntries)
    }

    fun serialize(records: List<MicroRetroRecord>): String {
        val arr = JSONArray()
        records
            .sortedByDescending { it.timestampMs }
            .take(MAX_ENTRIES)
            .forEach { rec ->
                arr.put(
                    JSONObject()
                        .put("sessionId", rec.sessionId)
                        .put("rating", rec.rating.wireValue)
                        .put("note", rec.note.trim().take(MicroRetroRecord.MAX_NOTE_CHARS))
                        .put("timestamp", rec.timestampMs)
                )
            }
        return arr.toString()
    }

    fun deserialize(rawJson: String?): List<MicroRetroRecord> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            val result = mutableListOf<MicroRetroRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sessionId = obj.optString("sessionId", "").trim()
                if (sessionId.isEmpty()) continue
                val ratingWire = obj.optString("rating", "")
                val rating = MicroRetroRating.entries.firstOrNull {
                    it.wireValue.equals(ratingWire, ignoreCase = true)
                } ?: continue
                val note = obj.optString("note", "").trim().take(MicroRetroRecord.MAX_NOTE_CHARS)
                val ts = obj.optLong("timestamp", 0L)
                result.add(MicroRetroRecord(sessionId, rating, note, ts))
            }
            result.sortedByDescending { it.timestampMs }.take(MAX_ENTRIES)
        }.getOrDefault(emptyList())
    }
}

object MicroRetroRingBufferStore {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(MicroRetroRingBuffer.PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): List<MicroRetroRecord> =
        MicroRetroRingBuffer.deserialize(prefs(context).getString(MicroRetroRingBuffer.KEY_RETROS_JSON, null))

    @Synchronized
    fun record(context: Context, record: MicroRetroRecord) {
        val updated = MicroRetroRingBuffer.append(load(context), record)
        prefs(context).edit()
            .putString(MicroRetroRingBuffer.KEY_RETROS_JSON, MicroRetroRingBuffer.serialize(updated))
            .apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(MicroRetroRingBuffer.KEY_RETROS_JSON).apply()
    }
}

class MicroRetroController(
    private val writer: MicroRetroWriter,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val onRecorded: (MicroRetroRecord) -> Unit = {},
    private val onLocalOnly: () -> Unit = {}
) {
    private val dismissedSessionIds = mutableSetOf<String>()

    fun shouldShowFor(sessionId: String): Boolean {
        if (sessionId.isBlank()) return false
        return sessionId !in dismissedSessionIds
    }

    fun submit(
        uid: String?,
        sessionId: String,
        rating: MicroRetroRating,
        note: String
    ): MicroRetroRecord? {
        if (sessionId.isBlank()) return null
        val sanitizedNote = note.trim().take(MicroRetroRecord.MAX_NOTE_CHARS)
        val record = MicroRetroRecord(
            sessionId = sessionId,
            rating = rating,
            note = sanitizedNote,
            timestampMs = nowMs()
        )
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isNotEmpty() && !cleanUid.equals("local", ignoreCase = true)) {
            writer.write(
                path = "users/$cleanUid/${MicroRetroRecord.COLLECTION}/$sessionId",
                fields = record.toFirestoreMap()
            )
        } else {
            onLocalOnly()
        }
        onRecorded(record)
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
