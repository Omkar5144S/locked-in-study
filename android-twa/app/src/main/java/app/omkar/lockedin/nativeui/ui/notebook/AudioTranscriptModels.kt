package app.omkar.lockedin.nativeui.ui.notebook

import androidx.annotation.Keep
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * v3.6.3 G4: Timestamped audio transcript anchor segment `{t0, t1, text}`.
 * Zero artificial 3-hour cutoff (Samsung SN-05 flaw avoidance):
 * warns at 3h while continuing recording, transcribing, and paging cleanly.
 */
@Keep
data class TranscriptSegment(
    val t0Ms: Long,
    val t1Ms: Long,
    val text: String
)

@Keep
object AudioTranscriptPolicy {
    /** 3-hour warning threshold (NOT a hard limit — recording always continues!). */
    const val LONG_RECORDING_WARNING_MS: Long = 3L * 60L * 60L * 1000L
    const val DEFAULT_CHUNK_SIZE: Int = 50

    fun shouldWarnLongRecording(durationMs: Long): Boolean =
        durationMs >= LONG_RECORDING_WARNING_MS

    /** Explicitly never refuses or drops audio beyond 3 hours. */
    fun canContinueRecording(durationMs: Long): Boolean = durationMs >= 0L

    /** Exact seek position when tapping a transcript segment. */
    fun seekPositionForSegment(segment: TranscriptSegment): Long =
        segment.t0Ms.coerceAtLeast(0L)

    fun findActiveSegmentIndex(segments: List<TranscriptSegment>, positionMs: Long): Int {
        if (segments.isEmpty()) return -1
        val pos = positionMs.coerceAtLeast(0L)
        for (i in segments.indices) {
            val seg = segments[i]
            if (pos >= seg.t0Ms && pos < seg.t1Ms) return i
        }
        return if (pos >= segments.last().t1Ms) segments.lastIndex else 0
    }

    /** Segments long transcripts into UI chunks without truncating or discarding any item. */
    fun chunkCount(totalSegments: Int, chunkSize: Int = DEFAULT_CHUNK_SIZE): Int {
        if (totalSegments <= 0) return 0
        val safeChunk = chunkSize.coerceAtLeast(1)
        return (totalSegments + safeChunk - 1) / safeChunk
    }

    fun paginateSegments(
        segments: List<TranscriptSegment>,
        chunkIndex: Int,
        chunkSize: Int = DEFAULT_CHUNK_SIZE
    ): List<TranscriptSegment> {
        if (segments.isEmpty()) return emptyList()
        val safeChunk = chunkSize.coerceAtLeast(1)
        val from = (chunkIndex.coerceAtLeast(0) * safeChunk).coerceAtMost(segments.size)
        val to = (from + safeChunk).coerceAtMost(segments.size)
        return segments.subList(from, to)
    }

    fun formatTimestamp(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun toJsonArray(segments: List<TranscriptSegment>): JSONArray {
        val arr = JSONArray()
        for (seg in segments) {
            arr.put(
                JSONObject()
                    .put("t0", seg.t0Ms)
                    .put("t1", seg.t1Ms)
                    .put("text", seg.text)
            )
        }
        return arr
    }

    fun fromJsonArray(arr: JSONArray?): List<TranscriptSegment> {
        if (arr == null || arr.length() == 0) return emptyList()
        val out = ArrayList<TranscriptSegment>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val t0 = obj.optLong("t0", 0L).coerceAtLeast(0L)
            val t1 = obj.optLong("t1", t0).coerceAtLeast(t0)
            val text = obj.optString("text", "")
            out.add(TranscriptSegment(t0Ms = t0, t1Ms = t1, text = text))
        }
        return out
    }
}

@Composable
fun TranscriptAnchorsView(
    segments: List<TranscriptSegment>,
    currentPositionMs: Long,
    totalDurationMs: Long,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    var chunkIndex by remember(segments.size) { mutableIntStateOf(0) }
    val totalChunks = AudioTranscriptPolicy.chunkCount(segments.size)
    val safeChunk = chunkIndex.coerceIn(0, (totalChunks - 1).coerceAtLeast(0))
    val visible = AudioTranscriptPolicy.paginateSegments(segments, safeChunk)
    val activeGlobalIndex = AudioTranscriptPolicy.findActiveSegmentIndex(segments, currentPositionMs)
    val showWarning = AudioTranscriptPolicy.shouldWarnLongRecording(totalDurationMs)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(12.dp)
            .semantics { contentDescription = "Audio Transcript Anchors" },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Transcript (${segments.size} segments)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )

        if (showWarning) {
            Text(
                text = "Over 3 hours recorded — recording & transcription continue without cutoff.",
                style = MaterialTheme.typography.labelSmall,
                color = AmberStreak,
                fontWeight = FontWeight.SemiBold
            )
        }

        visible.forEachIndexed { localIdx, seg ->
            val globalIdx = safeChunk * AudioTranscriptPolicy.DEFAULT_CHUNK_SIZE + localIdx
            val isActive = globalIdx == activeGlobalIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Dimens.radiusSm))
                    .background(if (isActive) palette.primary.copy(alpha = 0.14f) else palette.surface2.copy(alpha = 0.35f))
                    .clickable { onSeekToMs(AudioTranscriptPolicy.seekPositionForSegment(seg)) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = AudioTranscriptPolicy.formatTimestamp(seg.t0Ms),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = seg.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (totalChunks > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(enabled = safeChunk > 0, onClick = { chunkIndex = (safeChunk - 1).coerceAtLeast(0) }) {
                    Text("Prev")
                }
                Text(
                    text = "Chunk ${safeChunk + 1} / $totalChunks",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                TextButton(enabled = safeChunk + 1 < totalChunks, onClick = { chunkIndex = safeChunk + 1 }) {
                    Text("Next")
                }
            }
        }
    }
}
