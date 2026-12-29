package com.allonapp.planner

import android.content.Context

/** Today's progress for numeric/timed habits (e.g. "Read 30 min"). Completing the target logs the habit as done. */
object HabitProgress {
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun get(c: Context, habitId: Int, day: Long = todayEpochDay()): Int = prefs(c).getInt("hp_${habitId}_$day", 0)

    fun set(c: Context, habitId: Int, value: Int, day: Long = todayEpochDay()) {
        val p = prefs(c)
        val ed = p.edit().putInt("hp_${habitId}_$day", value.coerceAtLeast(0))
        p.all.keys.filter { it.startsWith("hp_") }.forEach { k ->
            val d = k.substringAfterLast('_').toLongOrNull()
            if (d != null && d < day - 60) ed.remove(k)
        }
        ed.apply()
    }

    fun stepFor(unit: String): Int = when (unit) {
        "min" -> 5; "glasses" -> 1; "pages" -> 5; "reps" -> 5; "steps" -> 1000; "ml" -> 250; else -> 1
    }
}

object HabitTarget {
    data class T(val target: Int, val unit: String)

    private val rx = Regex("""\b(\d[\d,]{0,6})\s*(min(?:ute)?s?|glass(?:es)?|pages?|reps?|steps?|ml|km|times)\b""", RegexOption.IGNORE_CASE)

    /** "Read 30 min" -> 30 min, "Walk 8,000 steps" -> 8000 steps, "Drink 8 glasses of water" -> 8 glasses. */
    fun parse(name: String): T? {
        val m = rx.find(name) ?: return null
        val n = m.groupValues[1].replace(",", "").toIntOrNull() ?: return null
        if (n <= 0 || n > 100_000) return null
        val u = m.groupValues[2].lowercase()
        val unit = when {
            u.startsWith("min") -> "min"
            u.startsWith("glass") -> "glasses"
            u.startsWith("page") -> "pages"
            u.startsWith("rep") -> "reps"
            u.startsWith("step") -> "steps"
            else -> u
        }
        return T(n, unit)
    }
}
