package com.nezyops.echo.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AiMessage(val role: String, val text: String)

interface AiProvider {
    suspend fun chat(messages: List<AiMessage>): Result<String>
    suspend fun testConnection(): Result<String>
}

/**
 * OpenAI-compatible chat completions client.
 * baseUrl example: https://api.openai.com/v1
 * The API key is sent as a Bearer token and never logged.
 */
class OpenAiCompatibleProvider(
    private val baseUrl: String,
    private val apiKey: String,
    private val model: String,
    private val fallbackModel: String? = null
) : AiProvider {

    override suspend fun chat(messages: List<AiMessage>): Result<String> {
        val first = runChat(model, messages)
        if (first.isSuccess) return first
        val fb = fallbackModel?.trim().orEmpty()
        if (fb.isNotEmpty() && fb != model) {
            return runChat(fb, messages)
        }
        return first
    }

    override suspend fun testConnection(): Result<String> {
        val msgs = listOf(AiMessage("user", "Reply with exactly: ok"))
        return withContext(Dispatchers.IO) {
            runChatSync(model, msgs).map { txt -> "Connected. Model replied: " + txt.trim().take(60) }
        }
    }

    private suspend fun runChat(modelName: String, messages: List<AiMessage>): Result<String> =
        withContext(Dispatchers.IO) { runChatSync(modelName, messages) }

    private fun runChatSync(modelName: String, messages: List<AiMessage>): Result<String> {
        return try {
            val root = JSONObject()
            root.put("model", modelName)
            val arr = JSONArray()
            for (m in messages) {
                val o = JSONObject()
                o.put("role", m.role)
                o.put("content", m.text)
                arr.put(o)
            }
            root.put("messages", arr)
            val body = root.toString()
            val url = URL(normalizedBase() + "/chat/completions")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer " + apiKey)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = try { conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty() } catch (_: Exception) { "" }
                conn.disconnect()
                return Result.failure(Exception(errorMessage(code, err)))
            }
            val resp = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            Result.success(parseContent(resp))
        } catch (e: Exception) {
            Result.failure(Exception("Network error: " + (e.message ?: "could not reach the provider. Check internet.")))
        }
    }

    private fun parseContent(json: String): String {
        val o = JSONObject(json)
        val choices = o.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val c = choices.getJSONObject(0)
            val msg = c.optJSONObject("message")
            if (msg != null) {
                val content = msg.optString("content", "")
                if (content.isNotBlank()) return content
            }
            val text = c.optString("text", "")
            if (text.isNotBlank()) return text
        }
        return "Provider returned an empty reply. Check the model name in Settings."
    }

    private fun errorMessage(code: Int, err: String): String {
        val short = try {
            JSONObject(err).optJSONObject("error")?.optString("message", "") ?: ""
        } catch (_: Exception) { "" }
        val detail = if (short.isNotEmpty()) short else "HTTP " + code
        return when (code) {
            401, 403 -> "Provider rejected the key (" + detail + "). Check the API key in Settings."
            404 -> "Model or endpoint not found (" + detail + "). Check Base URL and Model in Settings."
            429 -> "Provider is rate-limiting or out of quota (" + detail + "). Try again in a minute."
            else -> "Provider error " + code + ": " + detail
        }
    }

    private fun normalizedBase(): String {
        var b = baseUrl.trim()
        while (b.endsWith("/")) b = b.dropLast(1)
        return b
    }
}
