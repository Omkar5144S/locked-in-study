package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Milestone G5: Peer Deck Sharing (MVP).
 * Exports a deck to JSON under filesDir/shared_decks/ for system share sheet,
 * and imports shared JSON decks back into RevisionDeckStore format.
 */
object PeerDeckShareLogic {

    data class SharedCard(val front: String, val back: String, val subject: String = "General")

    data class SharedDeck(
        val id: String,
        val title: String,
        val subject: String,
        val cards: List<SharedCard>
    )

    fun serialize(deck: SharedDeck): String {
        val root = JSONObject()
        root.put("schema", 1)
        root.put("id", deck.id)
        root.put("title", deck.title)
        root.put("subject", deck.subject)
        val arr = JSONArray()
        deck.cards.forEach { c ->
            arr.put(
                JSONObject()
                    .put("front", c.front)
                    .put("back", c.back)
                    .put("subject", c.subject)
            )
        }
        root.put("cards", arr)
        return root.toString(2)
    }

    fun deserialize(raw: String): SharedDeck? = runCatching {
        val root = JSONObject(raw)
        val title = root.optString("title").trim()
        if (title.isEmpty()) return null
        val subject = root.optString("subject", "General").ifBlank { "General" }
        val id = root.optString("id").ifBlank { "shared_${System.currentTimeMillis()}" }
        val arr = root.optJSONArray("cards") ?: JSONArray()
        val cards = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val front = o.optString("front").trim()
                val back = o.optString("back").trim()
                if (front.isNotEmpty() && back.isNotEmpty()) {
                    add(SharedCard(front, back, o.optString("subject", subject).ifBlank { subject }))
                }
            }
        }
        SharedDeck(id, title, subject, cards)
    }.getOrNull()

    fun exportToFile(context: Context, deck: SharedDeck): Result<File> = runCatching {
        val dir = File(context.filesDir, "shared_decks").apply { mkdirs() }
        val safeId = deck.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "${safeId}_${System.currentTimeMillis()}.json")
        file.writeText(serialize(deck))
        file
    }

    fun createShareIntent(context: Context, file: File, title: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "LockedIn Deck: $title")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
