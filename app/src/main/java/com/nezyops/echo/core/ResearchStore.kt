package com.nezyops.echo.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ResearchItem(val id: String, val query: String, val summary: String, val createdMs: Long = System.currentTimeMillis())
data class SavedSource(val id: String, val url: String, val note: String, val createdMs: Long = System.currentTimeMillis())

/** Local research history + saved sources (on-device only). */
class ResearchStore(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("echo_research", Context.MODE_PRIVATE)

    fun loadResearch(): List<ResearchItem> {
        val raw = prefs.getString("research", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<ResearchItem>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(ResearchItem(o.optString("id"), o.optString("query"), o.optString("summary"), o.optLong("created", 0L)))
            }
            out.sortedByDescending { it.createdMs }
        } catch (_: Exception) { emptyList() }
    }

    fun addResearch(query: String, summary: String) {
        val item = ResearchItem(java.util.UUID.randomUUID().toString(), query.trim(), summary.trim())
        val arr = JSONArray()
        val o = JSONObject()
        o.put("id", item.id); o.put("query", item.query); o.put("summary", item.summary); o.put("created", item.createdMs)
        arr.put(o)
        for (old in loadResearch()) {
            val oo = JSONObject()
            oo.put("id", old.id); oo.put("query", old.query); oo.put("summary", old.summary); oo.put("created", old.createdMs)
            arr.put(oo)
        }
        prefs.edit().putString("research", arr.toString()).apply()
    }

    fun deleteResearch(id: String) {
        val arr = JSONArray()
        for (old in loadResearch()) {
            if (old.id == id) continue
            val oo = JSONObject()
            oo.put("id", old.id); oo.put("query", old.query); oo.put("summary", old.summary); oo.put("created", old.createdMs)
            arr.put(oo)
        }
        prefs.edit().putString("research", arr.toString()).apply()
    }

    fun loadSources(): List<SavedSource> {
        val raw = prefs.getString("sources", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<SavedSource>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(SavedSource(o.optString("id"), o.optString("url"), o.optString("note"), o.optLong("created", 0L)))
            }
            out.sortedByDescending { it.createdMs }
        } catch (_: Exception) { emptyList() }
    }

    fun addSource(url: String, note: String) {
        val arr = JSONArray()
        val o = JSONObject()
        o.put("id", java.util.UUID.randomUUID().toString()); o.put("url", url.trim()); o.put("note", note.trim()); o.put("created", System.currentTimeMillis())
        arr.put(o)
        for (old in loadSources()) {
            val oo = JSONObject()
            oo.put("id", old.id); oo.put("url", old.url); oo.put("note", old.note); oo.put("created", old.createdMs)
            arr.put(oo)
        }
        prefs.edit().putString("sources", arr.toString()).apply()
    }

    fun deleteSource(id: String) {
        val arr = JSONArray()
        for (old in loadSources()) {
            if (old.id == id) continue
            val oo = JSONObject()
            oo.put("id", old.id); oo.put("url", old.url); oo.put("note", old.note); oo.put("created", old.createdMs)
            arr.put(oo)
        }
        prefs.edit().putString("sources", arr.toString()).apply()
    }
}
