package com.nezyops.echo.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class MemoryItem(val id: String, val text: String, val category: String, val createdMs: Long = System.currentTimeMillis())

object MemoryGuard {
    private val credentialPattern = Regex(
        """(?i)(api[_-]?key|access[_-]?token|auth[_-]?token|password|passwd|secret|bearer\s+[A-Za-z0-9\-_.]+|-----BEGIN|sk-[A-Za-z0-9]{8,}|ghp_[A-Za-z0-9]{8,}|xox[baprs]-[A-Za-z0-9\-]+)"""
    )
    fun looksLikeCredential(text: String): Boolean = credentialPattern.containsMatchIn(text)
    const val BLOCKED_MESSAGE = "That looks like a password or key. ECHO never stores secrets as memory - save it in a password manager instead."
}

/** Real persistent local memory (on-device only). Only saves on explicit user action. */
class MemoryStore(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("echo_memory", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(v) { prefs.edit().putBoolean("enabled", v).apply() }

    fun load(): List<MemoryItem> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<MemoryItem>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(MemoryItem(o.optString("id"), o.optString("text"), o.optString("category", "custom"), o.optLong("created", 0L)))
            }
            out.sortedByDescending { it.createdMs }
        } catch (_: Exception) { emptyList() }
    }

    fun save(list: List<MemoryItem>) {
        val arr = JSONArray()
        for (m in list) {
            val o = JSONObject()
            o.put("id", m.id)
            o.put("text", m.text)
            o.put("category", m.category)
            o.put("created", m.createdMs)
            arr.put(o)
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    fun add(text: String, category: String): Result<MemoryItem> {
        val t = text.trim()
        if (t.isEmpty()) return Result.failure(Exception("Memory is empty - type something first."))
        if (MemoryGuard.looksLikeCredential(t)) return Result.failure(Exception(MemoryGuard.BLOCKED_MESSAGE))
        val item = MemoryItem(UUID.randomUUID().toString(), t, category.ifBlank { "custom" })
        save(listOf(item) + load())
        return Result.success(item)
    }

    fun search(query: String): List<MemoryItem> {
        val all = load()
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        return all.filter { it.text.lowercase().contains(q) || it.category.lowercase().contains(q) }
    }

    fun update(id: String, text: String, category: String): Result<Unit> {
        val t = text.trim()
        if (t.isEmpty()) return Result.failure(Exception("Memory is empty."))
        if (MemoryGuard.looksLikeCredential(t)) return Result.failure(Exception(MemoryGuard.BLOCKED_MESSAGE))
        save(load().map { if (it.id == id) it.copy(text = t, category = category) else it })
        return Result.success(Unit)
    }

    fun delete(id: String) {
        save(load().filter { it.id != id })
    }

    fun clearAll() {
        prefs.edit().remove("items").apply()
    }

    fun exportJson(): String {
        val arr = JSONArray()
        for (m in load()) {
            val o = JSONObject()
            o.put("text", m.text)
            o.put("category", m.category)
            o.put("created", m.createdMs)
            arr.put(o)
        }
        val root = JSONObject()
        root.put("app", "ECHO")
        root.put("kind", "memory-export")
        root.put("items", arr)
        return root.toString()
    }

    /** Imports items, skipping anything that looks like a credential. Returns count added. */
    fun importJson(json: String): Result<Int> {
        return try {
            val root = JSONObject(json)
            val arr = root.optJSONArray("items") ?: JSONArray()
            var added = 0
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val text = o.optString("text", "")
                val cat = o.optString("category", "custom")
                if (text.isNotBlank() && !MemoryGuard.looksLikeCredential(text)) {
                    save(listOf(MemoryItem(UUID.randomUUID().toString(), text.trim(), cat.ifBlank { "custom" })) + load())
                    added++
                }
            }
            Result.success(added)
        } catch (e: Exception) {
            Result.failure(Exception("Import failed: file is not an ECHO memory export."))
        }
    }
}
