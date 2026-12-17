/*
 * Pure-JVM ranking for the global search / command palette. Index building and
 * UI stay in the app layer; this object only scores and orders already-loaded
 * items. No Android imports, no I/O, no clock — deterministic and testable.
 */
package app.omkar.lockedin.nativeui.data

object GlobalSearchEngine {

    enum class ResultType { COMMAND, NOTE, PYQ, DECK, DOUBT, VIDEO }

    data class Item(
        val id: String,
        val type: ResultType,
        val title: String,
        val subtitle: String = "",
        val keywords: String = "",
        val recencyDays: Int = 30,
        val payload: String = ""
    )

    data class Result(
        val item: Item,
        val score: Int
    )

    const val DEFAULT_LIMIT = 20
    const val RECENT_BOOST = 25
    const val EXACT_TITLE = 100
    const val PREFIX_TITLE = 70
    const val CONTAINS_TITLE = 50
    const val TITLE_TOKEN = 12
    const val KEYWORD_TOKEN = 6
    const val SUBTITLE_TOKEN = 3
    const val MAX_RECENCY_BONUS = 10

    fun normalize(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    /** Rank an in-memory index against a query; recents fill an empty query. */
    fun rank(
        query: String,
        items: List<Item>,
        recentIds: List<String> = emptyList(),
        limit: Int = DEFAULT_LIMIT
    ): List<Result> {
        if (limit <= 0 || items.isEmpty()) return emptyList()
        val q = normalize(query)
        if (q.isEmpty()) {
            val byId = items.associateBy { it.id }
            return recentIds.mapNotNull { byId[it] }
                .take(limit)
                .map { Result(it, 0) }
        }

        val tokens = q.split(' ').filter { it.isNotBlank() }.distinct()
        return items.map { item ->
            val title = normalize(item.title)
            val subtitle = normalize(item.subtitle)
            val keywords = normalize(item.keywords)
            var score = when {
                title == q -> EXACT_TITLE
                title.startsWith(q) -> PREFIX_TITLE
                title.contains(q) -> CONTAINS_TITLE
                else -> 0
            }
            for (token in tokens) {
                if (title.contains(token)) score += TITLE_TOKEN
                if (keywords.contains(token)) score += KEYWORD_TOKEN
                if (subtitle.contains(token)) score += SUBTITLE_TOKEN
            }
            val recency = (MAX_RECENCY_BONUS - item.recencyDays.coerceIn(0, MAX_RECENCY_BONUS) / 3)
                .coerceAtLeast(0)
            score += recency
            if (item.id in recentIds) score += RECENT_BOOST
            Result(item, score)
        }
            .sortedWith(
                compareByDescending<Result> { it.score }
                    .thenBy { it.item.type.ordinal }
                    .thenBy { it.item.id }
            )
            .take(limit)
    }
}
