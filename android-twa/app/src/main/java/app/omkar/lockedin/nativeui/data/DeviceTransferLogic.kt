package app.omkar.lockedin.nativeui.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Milestone G12: Manual Device Transfer.
 * Serializes all core study data into a single versioned JSON envelope for manual export/import.
 */
object DeviceTransferLogic {

    const val SCHEMA_VERSION = 1

    data class BackupEnvelope(
        val schemaVersion: Int,
        val exportedAtMs: Long,
        val tables: Map<String, JSONArray>,
        val prefs: Map<String, String>
    )

    fun buildJson(
        tables: Map<String, JSONArray>,
        prefs: Map<String, String> = emptyMap(),
        exportedAtMs: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAtMs", exportedAtMs)
        val tablesObj = JSONObject()
        tables.forEach { (k, v) -> tablesObj.put(k, v) }
        root.put("tables", tablesObj)
        val prefsObj = JSONObject()
        prefs.forEach { (k, v) -> prefsObj.put(k, v) }
        root.put("prefs", prefsObj)
        return root.toString()
    }

    fun parseJson(raw: String): Result<BackupEnvelope> = runCatching {
        val root = JSONObject(raw)
        val schema = root.optInt("schemaVersion", -1)
        require(schema == SCHEMA_VERSION) { "Unsupported backup schema version: $schema" }
        val exportedAt = root.optLong("exportedAtMs", 0L)
        val tablesObj = root.optJSONObject("tables") ?: JSONObject()
        val tables = buildMap {
            val keys = tablesObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, tablesObj.optJSONArray(k) ?: JSONArray())
            }
        }
        val prefsObj = root.optJSONObject("prefs") ?: JSONObject()
        val prefs = buildMap {
            val keys = prefsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                put(k, prefsObj.optString(k))
            }
        }
        BackupEnvelope(schema, exportedAt, tables, prefs)
    }
}
