package com.allonapp.planner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Wikipedia-backed fact lookup. Free, no API key, no rate-limit worries.
 * Strips common question phrasing ("what is", "tell me about"...) so a
 * natural question still resolves to a good Wikipedia search term.
 */
object FactCheckerClient {

    private val leadingPhrases = listOf(
        "what is ", "what are ", "who is ", "who are ", "who was ",
        "tell me about ", "explain ", "define ", "describe ",
        "give me facts about ", "facts about ", "info about ", "information about "
    )

    private fun extractTopic(raw: String): String {
        var t = raw.trim()
        val lower = t.lowercase()
        for (p in leadingPhrases) {
            if (lower.startsWith(p)) {
                t = t.substring(p.length)
                break
            }
        }
        return t.trim().trimEnd('?', '.', '!')
    }

    suspend fun lookup(query: String, withSource: Boolean = true): Result<String> = withContext(Dispatchers.IO) {
        try {
            val topic = extractTopic(query).ifBlank { query }
            val q = URLEncoder.encode(topic, "UTF-8")
            val pages = JSONObject(
                httpGet("https://en.wikipedia.org/w/rest.php/v1/search/title?q=$q&limit=1")
            ).getJSONArray("pages")
            if (pages.length() == 0) {
                return@withContext Result.success("No Wikipedia article found for \"$topic\".")
            }
            val key = URLEncoder.encode(pages.getJSONObject(0).getString("key"), "UTF-8")
            val summary = JSONObject(
                httpGet("https://en.wikipedia.org/api/rest_v1/page/summary/$key")
            )
            val title = summary.getString("title")
            val extract = summary.getString("extract")
            val source = if (withSource) "\n\nSource: Wikipedia, CC BY-SA 4.0\nhttps://en.wikipedia.org/wiki/$key" else ""
            Result.success("$title\n\n$extract$source")
        } catch (e: Exception) {
            Result.failure(Exception("Could not reach Wikipedia. Check your internet connection. (${e.message})"))
        }
    }
}
