package com.allonapp.planner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Client for NVIDIA's NIM API (integrate.api.nvidia.com) - OpenAI-compatible
 * chat completions endpoint. Requires the user's own NVIDIA API key.
 */
object NvidiaClient {
    const val MAX_HISTORY_MESSAGES = 10
    const val MAX_RESPONSE_TOKENS = 1024
    private const val ENDPOINT = "https://integrate.api.nvidia.com/v1/chat/completions"

    data class ChatResult(val text: String)

    suspend fun send(
        apiKey: String,
        model: String,
        history: List<ChatMessage>,
        newUserText: String
    ): Result<ChatResult> = withContext(Dispatchers.IO) {
        try {
            val messages = JSONArray()
            history.takeLast(MAX_HISTORY_MESSAGES).forEach { m ->
                messages.put(JSONObject().put("role", m.role).put("content", m.content))
            }
            messages.put(JSONObject().put("role", "user").put("content", newUserText))

            val body = JSONObject()
                .put("model", model)
                .put("messages", messages)
                .put("max_tokens", MAX_RESPONSE_TOKENS)
                .put("temperature", 0.7)

            val conn = URL(ENDPOINT).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer $apiKey")
            conn.doOutput = true
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.outputStream.use { it.write(body.toString().toByteArray()) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream.bufferedReader().readText()
            conn.disconnect()

            if (code !in 200..299) {
                val err = runCatching {
                    JSONObject(responseText).getJSONObject("error").getString("message")
                }.getOrDefault(responseText)
                return@withContext Result.failure(Exception("NVIDIA API error ($code): $err"))
            }

            val json = JSONObject(responseText)
            val text = json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
            Result.success(ChatResult(text.ifBlank { "(empty response)" }))
        } catch (e: Exception) {
            Result.failure(Exception("Could not reach NVIDIA API. Check your internet connection."))
        }
    }
}
