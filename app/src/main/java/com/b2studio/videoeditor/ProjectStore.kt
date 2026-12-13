package com.b2studio.videoeditor

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Small local draft store. Project data stays on-device in app-private preferences. */
data class ProjectRecord(
    val id: String,
    val name: String,
    val updatedAt: Long,
    val payload: String,
    val exported: Boolean = false
)

object ProjectStore {
    private const val PREFS = "b2studio_projects_v1"
    private const val ITEMS = "items"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(context: Context): List<ProjectRecord> {
        val array = try { JSONArray(prefs(context).getString(ITEMS, "[]")) } catch (_: Exception) { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                add(ProjectRecord(o.optString("id"), o.optString("name", "Untitled project"),
                    o.optLong("updatedAt"), o.optString("payload"), o.optBoolean("exported")))
            }
        }.sortedByDescending { it.updatedAt }
    }

    fun save(context: Context, id: String, name: String, payload: String) {
        val previous = get(context, id)
        val records = all(context).filterNot { it.id == id }.toMutableList()
        records.add(ProjectRecord(id, name.ifBlank { "Untitled project" }, System.currentTimeMillis(), payload, previous?.exported ?: false))
        write(context, records)
    }

    fun rename(context: Context, id: String, name: String) = write(context, all(context).map {
        if (it.id == id) it.copy(name = name.ifBlank { it.name }, updatedAt = System.currentTimeMillis()) else it
    })

    fun delete(context: Context, id: String) = write(context, all(context).filterNot { it.id == id })

    fun markExported(context: Context, id: String) = write(context, all(context).map {
        if (it.id == id) it.copy(exported = true, updatedAt = System.currentTimeMillis()) else it
    })

    fun get(context: Context, id: String) = all(context).firstOrNull { it.id == id }

    private fun write(context: Context, records: List<ProjectRecord>) {
        val array = JSONArray()
        records.forEach { r -> array.put(JSONObject().apply {
            put("id", r.id); put("name", r.name); put("updatedAt", r.updatedAt)
            put("payload", r.payload); put("exported", r.exported)
        }) }
        prefs(context).edit().putString(ITEMS, array.toString()).apply()
    }
}
