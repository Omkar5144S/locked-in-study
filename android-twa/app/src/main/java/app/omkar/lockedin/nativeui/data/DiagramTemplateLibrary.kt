package app.omkar.lockedin.nativeui.data

import android.content.Context
import org.json.JSONObject

/** Milestone G4: Pre-built diagram template library for notebook sketching. */
object DiagramTemplateLibrary {

    data class Point(val x: Float, val y: Float)

    data class Template(
        val id: String,
        val name: String,
        val description: String,
        val strokes: List<List<Point>>
    )

    fun parseJson(raw: String): List<Template> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONObject(raw).optJSONArray("templates") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val strokesArr = obj.optJSONArray("strokes")
                    val strokes = buildList {
                        if (strokesArr != null) {
                            for (si in 0 until strokesArr.length()) {
                                val ptsArr = strokesArr.optJSONArray(si) ?: continue
                                val pts = buildList {
                                    for (pi in 0 until ptsArr.length()) {
                                        val pair = ptsArr.optJSONArray(pi) ?: continue
                                        if (pair.length() >= 2) {
                                            add(Point(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat()))
                                        }
                                    }
                                }
                                if (pts.isNotEmpty()) add(pts)
                            }
                        }
                    }
                    add(Template(id, name, obj.optString("description"), strokes))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun load(context: Context): List<Template> = runCatching {
        context.assets.open("diagram_templates/templates.json").bufferedReader().use { parseJson(it.readText()) }
    }.getOrDefault(emptyList())
}
