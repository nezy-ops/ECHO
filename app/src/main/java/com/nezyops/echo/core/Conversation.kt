package com.nezyops.echo.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(val id: String, val role: String, val text: String, val timestampMs: Long = System.currentTimeMillis())
data class Conversation(val id: String, val title: String, val createdMs: Long, val messages: List<ChatMessage>)

/** Persisted local conversation store (SharedPreferences JSON, on-device only). */
class ConversationStore(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("echo_conversations", Context.MODE_PRIVATE)

    fun load(): List<Conversation> {
        val raw = prefs.getString("all", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<Conversation>()
            for (i in 0 until arr.length()) {
                val c = arr.getJSONObject(i)
                val msgs = mutableListOf<ChatMessage>()
                val mArr = c.optJSONArray("messages") ?: JSONArray()
                for (j in 0 until mArr.length()) {
                    val m = mArr.getJSONObject(j)
                    msgs.add(ChatMessage(m.optString("id"), m.optString("role"), m.optString("text"), m.optLong("ts", 0L)))
                }
                out.add(Conversation(c.optString("id"), c.optString("title"), c.optLong("created", 0L), msgs))
            }
            out.sortedByDescending { it.createdMs }
        } catch (_: Exception) { emptyList() }
    }

    fun save(list: List<Conversation>) {
        val arr = JSONArray()
        for (c in list) {
            val o = JSONObject()
            o.put("id", c.id)
            o.put("title", c.title)
            o.put("created", c.createdMs)
            val mArr = JSONArray()
            for (m in c.messages) {
                val mo = JSONObject()
                mo.put("id", m.id)
                mo.put("role", m.role)
                mo.put("text", m.text)
                mo.put("ts", m.timestampMs)
                mArr.put(mo)
            }
            o.put("messages", mArr)
            arr.put(o)
        }
        prefs.edit().putString("all", arr.toString()).apply()
    }

    fun clearAll() {
        prefs.edit().remove("all").apply()
    }
}
