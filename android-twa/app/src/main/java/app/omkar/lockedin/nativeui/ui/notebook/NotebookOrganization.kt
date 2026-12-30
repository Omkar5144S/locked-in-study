package app.omkar.lockedin.nativeui.ui.notebook

import androidx.annotation.Keep
import app.omkar.lockedin.nativeui.ui.rooms.NoteDeck
import app.omkar.lockedin.nativeui.ui.rooms.NotesStorage
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * v3.6.3 G1: Closure-table folder hierarchy (`category_tree_closure` pattern).
 * Supports unlimited folder nesting depth, cycle-free moves, subtree queries, and breadcrumbs.
 * Completely independent from Living Syllabus's `syllabus_closure` Room table.
 */
@Keep
data class CategoryFolderNode(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val parentId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Keep
data class CategoryClosureRow(
    val ancestorId: String,
    val descendantId: String,
    val depth: Int
)

@Keep
class CategoryTreeClosure(
    initialFolders: List<CategoryFolderNode> = emptyList()
) {
    private val folders = LinkedHashMap<String, CategoryFolderNode>()
    private var closureRows: List<CategoryClosureRow> = emptyList()

    init {
        initialFolders.forEach { folders[it.id] = it }
        rebuildClosure()
    }

    fun allFolders(): List<CategoryFolderNode> = folders.values.toList()

    fun getFolder(id: String): CategoryFolderNode? = folders[id]

    fun getClosureRows(): List<CategoryClosureRow> = closureRows

    fun createFolder(name: String, parentId: String? = null, id: String = UUID.randomUUID().toString()): CategoryFolderNode {
        val cleanName = name.trim().ifBlank { "Untitled Folder" }
        val validParent = parentId?.takeIf { it in folders }
        val node = CategoryFolderNode(id = id, name = cleanName, parentId = validParent)
        folders[node.id] = node
        rebuildClosure()
        return node
    }

    fun renameFolder(folderId: String, newName: String): Boolean {
        val existing = folders[folderId] ?: return false
        val clean = newName.trim()
        if (clean.isEmpty()) return false
        folders[folderId] = existing.copy(name = clean)
        return true
    }

    /** Moves [folderId] under [newParentId]. Rejects moving into itself or its own descendant. */
    fun moveFolder(folderId: String, newParentId: String?): Boolean {
        val node = folders[folderId] ?: return false
        if (newParentId == folderId) return false
        if (newParentId != null) {
            if (newParentId !in folders) return false
            val subtree = descendantsOf(folderId)
            if (newParentId in subtree) return false
        }
        folders[folderId] = node.copy(parentId = newParentId)
        rebuildClosure()
        return true
    }

    /**
     * Deletes [folderId] and all descendants (returning deleted IDs).
     * Callers must move contained notes to Trash rather than hard-deleting them.
     */
    fun deleteFolderSubtree(folderId: String): Set<String> {
        if (folderId !in folders) return emptySet()
        val toRemove = descendantsOf(folderId) + folderId
        toRemove.forEach { folders.remove(it) }
        rebuildClosure()
        return toRemove
    }

    fun childrenOf(parentId: String?): List<CategoryFolderNode> =
        folders.values.filter { it.parentId == parentId }

    fun ancestorsOf(folderId: String): List<String> =
        closureRows
            .filter { it.descendantId == folderId && it.depth > 0 }
            .sortedByDescending { it.depth }
            .map { it.ancestorId }

    fun descendantsOf(folderId: String): Set<String> =
        closureRows
            .filter { it.ancestorId == folderId && it.depth > 0 }
            .mapTo(LinkedHashSet()) { it.descendantId }

    fun breadcrumbsFor(folderId: String): List<CategoryFolderNode> {
        val self = folders[folderId] ?: return emptyList()
        val ancestors = ancestorsOf(folderId).mapNotNull { folders[it] }
        return ancestors + self
    }

    fun depthOf(folderId: String): Int =
        closureRows.filter { it.descendantId == folderId }.maxOfOrNull { it.depth } ?: 0

    private fun rebuildClosure() {
        val rows = ArrayList<CategoryClosureRow>()
        for (node in folders.values) {
            // Self-row (depth 0)
            rows.add(CategoryClosureRow(node.id, node.id, 0))
            val visited = HashSet<String>().apply { add(node.id) }
            var currentParent = node.parentId
            var depth = 1
            while (currentParent != null && currentParent in folders && visited.add(currentParent)) {
                rows.add(CategoryClosureRow(currentParent, node.id, depth))
                currentParent = folders[currentParent]?.parentId
                depth++
            }
        }
        closureRows = rows
    }

    fun toJson(): String {
        val arr = JSONArray()
        for (node in folders.values) {
            arr.put(
                JSONObject()
                    .put("id", node.id)
                    .put("name", node.name)
                    .put("parentId", node.parentId ?: JSONObject.NULL)
                    .put("createdAtMs", node.createdAtMs)
            )
        }
        return JSONObject().put("folders", arr).toString()
    }

    companion object {
        fun fromJson(raw: String?): CategoryTreeClosure {
            if (raw.isNullOrBlank()) return CategoryTreeClosure()
            return runCatching {
                val arr = JSONObject(raw).optJSONArray("folders") ?: return CategoryTreeClosure()
                val nodes = ArrayList<CategoryFolderNode>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val parentRaw = if (obj.isNull("parentId")) null else obj.optString("parentId").takeIf { it.isNotBlank() }
                    nodes.add(
                        CategoryFolderNode(
                            id = id,
                            name = name,
                            parentId = parentRaw,
                            createdAtMs = obj.optLong("createdAtMs", 0L)
                        )
                    )
                }
                CategoryTreeClosure(nodes)
            }.getOrElse { CategoryTreeClosure() }
        }
    }
}

/**
 * v3.6.3 G1: Unlimited multi-tag filtering and search utilities.
 */
@Keep
object TagFilterLogic {
    fun normalizeTag(raw: String): String =
        raw.trim().removePrefix("#").lowercase()

    fun normalizeTags(tags: List<String>): List<String> =
        tags.map { normalizeTag(it) }.filter { it.isNotEmpty() }.distinct()

    fun collectAllTags(decks: List<NoteDeck>): List<String> {
        val counts = LinkedHashMap<String, Int>()
        for (deck in decks) {
            for (tag in normalizeTags(deck.tags)) {
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
    }

    fun filterDecksByTags(
        decks: List<NoteDeck>,
        selectedTags: Set<String>,
        matchAll: Boolean = false
    ): List<NoteDeck> {
        val normalizedSelected = selectedTags.map { normalizeTag(it) }.filter { it.isNotEmpty() }.toSet()
        if (normalizedSelected.isEmpty()) return decks
        return decks.filter { deck ->
            val deckTags = normalizeTags(deck.tags).toSet()
            if (matchAll) deckTags.containsAll(normalizedSelected)
            else deckTags.any { it in normalizedSelected }
        }
    }

    fun searchTags(allTags: List<String>, query: String): List<String> {
        val q = normalizeTag(query)
        if (q.isEmpty()) return allTags
        return allTags.filter { normalizeTag(it).contains(q) }
    }
}

/**
 * v3.6.3 G1: Soft-delete Trash lifecycle (30-day auto-purge + two-click empty guard).
 */
@Keep
object TrashLifecycle {
    const val RETENTION_MS: Long = NotesStorage.TRASH_RETENTION_MS
    private const val MS_PER_DAY: Long = 24L * 60L * 60L * 1000L

    fun softDelete(deck: NoteDeck, nowMs: Long = System.currentTimeMillis()): NoteDeck =
        deck.copy(isTrashed = true, trashedAtMs = nowMs)

    fun restore(deck: NoteDeck): NoteDeck =
        deck.copy(isTrashed = false, trashedAtMs = 0L)

    fun isExpired(deck: NoteDeck, nowMs: Long): Boolean =
        NotesStorage.isTrashExpired(deck, nowMs)

    fun partitionPurgeable(decks: List<NoteDeck>, nowMs: Long): Pair<List<NoteDeck>, List<NoteDeck>> {
        val expired = ArrayList<NoteDeck>()
        val retained = ArrayList<NoteDeck>()
        for (deck in decks) {
            if (isExpired(deck, nowMs)) expired.add(deck) else retained.add(deck)
        }
        return expired to retained
    }

    fun daysRemaining(deck: NoteDeck, nowMs: Long): Int {
        if (!deck.isTrashed || deck.trashedAtMs <= 0L) return 30
        val elapsed = (nowMs - deck.trashedAtMs).coerceAtLeast(0L)
        val remainingMs = (RETENTION_MS - elapsed).coerceAtLeast(0L)
        return ((remainingMs + MS_PER_DAY - 1L) / MS_PER_DAY).toInt().coerceIn(0, 30)
    }
}
