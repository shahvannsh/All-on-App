package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.flow.first

/** Daily water (ml) and protein (g) totals, kept in prefs (one pair of keys per day, pruned after 60 days). */
object IntakeLog {
    private fun prefs(context: Context) = context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun water(context: Context, day: Long = todayEpochDay()): Int = prefs(context).getInt("water_$day", 0)
    fun protein(context: Context, day: Long = todayEpochDay()): Int = prefs(context).getInt("protein_$day", 0)

    fun addWater(context: Context, deltaMl: Int): Int = bump(context, "water_", deltaMl, 10_000)
    fun addProtein(context: Context, deltaG: Int): Int = bump(context, "protein_", deltaG, 1_000)

    private fun bump(context: Context, prefix: String, delta: Int, max: Int): Int {
        val p = prefs(context)
        val today = todayEpochDay()
        val next = (p.getInt("$prefix$today", 0) + delta).coerceIn(0, max)
        val ed = p.edit().putInt("$prefix$today", next)
        p.all.keys.filter { it.startsWith("water_") || it.startsWith("protein_") }.forEach { k ->
            val d = k.substringAfter('_').toLongOrNull()
            if (d != null && d < today - 60) ed.remove(k)
        }
        ed.apply()
        return next
    }

    /** Ticks the "Drink enough water" habit once today's water target is reached. */
    suspend fun syncWaterHabit(context: Context, targetMl: Int) {
        if (water(context) < targetMl) return
        val db = AppDatabase.get(context.applicationContext)
        val habit = db.habitDao().habits().first().find { it.name.equals("Drink enough water", ignoreCase = true) } ?: return
        db.habitDao().insertLog(HabitLog(habitId = habit.id, day = todayEpochDay()))
    }
}
