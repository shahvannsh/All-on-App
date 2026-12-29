package com.allonapp.planner

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Flashcard(
    val id: Long,
    val deck: String,
    val front: String,
    val back: String,
    val ease: Double = 2.5,
    val intervalDays: Int = 0,
    val due: Long = 0,
    val reps: Int = 0,
    val lapses: Int = 0
)

enum class Rating { AGAIN, HARD, GOOD, EASY }

/** A simplified SM-2 spaced-repetition scheduler. Pure functions so it can be tested on its own. */
object Sm2 {
    fun next(card: Flashcard, rating: Rating, today: Long): Flashcard {
        var ease = card.ease
        var interval = card.intervalDays
        var reps = card.reps
        var lapses = card.lapses
        when (rating) {
            Rating.AGAIN -> { reps = 0; lapses++; interval = 0; ease = maxOf(1.3, ease - 0.2) }
            Rating.HARD -> { interval = maxOf(1, Math.round(maxOf(1, interval) * 1.2).toInt()); ease = maxOf(1.3, ease - 0.15); reps++ }
            Rating.GOOD -> { interval = when (reps) { 0 -> 1; 1 -> 3; else -> Math.round(interval * ease).toInt().coerceAtLeast(interval + 1) }; reps++ }
            Rating.EASY -> { interval = when (reps) { 0 -> 3; 1 -> 6; else -> Math.round(interval * ease * 1.3).toInt().coerceAtLeast(interval + 2) }; ease += 0.15; reps++ }
        }
        return card.copy(ease = ease, intervalDays = interval, due = today + interval, reps = reps, lapses = lapses)
    }

    /** Days until the card would come back for each rating (for the button hints). */
    fun preview(card: Flashcard, rating: Rating): Int = next(card, rating, 0).intervalDays
}

/** Flashcard decks and cards, kept in prefs (included in backups via the "study_" prefix). */
object Flash {
    private const val CARDS = "study_cards"
    private const val DECKS = "study_decks"
    private const val REVIEWS = "study_reviews"
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun all(c: Context): List<Flashcard> {
        val json = prefs(c).getString(CARDS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Flashcard(o.getLong("i"), o.getString("d"), o.getString("f"), o.getString("b"), o.optDouble("e", 2.5),
                    o.optInt("v", 0), o.optLong("u", 0), o.optInt("r", 0), o.optInt("l", 0))
            }
        }.getOrDefault(emptyList())
    }

    private fun save(c: Context, list: List<Flashcard>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("i", it.id).put("d", it.deck).put("f", it.front).put("b", it.back)
                .put("e", it.ease).put("v", it.intervalDays).put("u", it.due).put("r", it.reps).put("l", it.lapses))
        }
        prefs(c).edit().putString(CARDS, arr.toString()).apply()
    }

    fun decks(c: Context): List<String> {
        val extra = runCatching {
            val a = JSONArray(prefs(c).getString(DECKS, "[]")); (0 until a.length()).map { a.getString(it) }
        }.getOrDefault(emptyList())
        return (extra + all(c).map { it.deck }).distinct().sorted()
    }

    fun createDeck(c: Context, name: String) {
        val n = name.trim().take(40)
        if (n.isEmpty()) return
        val a = JSONArray(); (decks(c) + n).distinct().forEach { a.put(it) }
        prefs(c).edit().putString(DECKS, a.toString()).apply()
    }

    fun deleteDeck(c: Context, name: String) {
        save(c, all(c).filter { it.deck != name })
        val a = JSONArray(); decks(c).filter { it != name }.forEach { a.put(it) }
        prefs(c).edit().putString(DECKS, a.toString()).apply()
    }

    /** Parses lines like "question :: answer" (also "|" or a tab). Returns (added, skipped). */
    fun addFromText(c: Context, deck: String, raw: String): Pair<Int, Int> {
        val pairs = mutableListOf<Pair<String, String>>()
        var skipped = 0
        raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val parts = when {
                "::" in line -> line.split("::", limit = 2)
                "\t" in line -> line.split("\t", limit = 2)
                "|" in line -> line.split("|", limit = 2)
                else -> emptyList()
            }
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) pairs += parts[0].trim() to parts[1].trim() else skipped++
        }
        return addCards(c, deck, pairs) to skipped
    }

    fun addCards(c: Context, deck: String, cards: List<Pair<String, String>>): Int {
        val name = deck.trim().ifBlank { "General" }.take(40)
        createDeck(c, name)
        val existing = all(c)
        val seen = existing.filter { it.deck == name }.map { it.front.lowercase() }.toMutableSet()
        var id = System.currentTimeMillis()
        val added = cards.filter { seen.add(it.first.lowercase()) }.map { Flashcard(id++, name, it.first.take(400), it.second.take(800)) }
        save(c, existing + added)
        return added.size
    }

    fun due(c: Context, deck: String? = null, today: Long = todayEpochDay()): List<Flashcard> =
        all(c).filter { (deck == null || it.deck == deck) && it.due <= today }

    fun rate(c: Context, id: Long, rating: Rating): Flashcard? {
        val list = all(c)
        val card = list.firstOrNull { it.id == id } ?: return null
        val updated = Sm2.next(card, rating, todayEpochDay())
        save(c, list.map { if (it.id == id) updated else it })
        prefs(c).edit().putInt(REVIEWS, totalReviews(c) + 1).apply()
        return updated
    }

    fun totalReviews(c: Context): Int = prefs(c).getInt(REVIEWS, 0)
}

/** Lets Jarvis (or Today) open the review screen straight on a deck. */
object FlashRequest { var deck: String? = null; var autoStart = false }
