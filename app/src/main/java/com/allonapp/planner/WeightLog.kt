package com.allonapp.planner

import android.content.Context
import org.json.JSONArray

/** Body-weight history stored in prefs (so it is included in backups). Pairs of (epochDay, kg). */
object WeightLog {
    private const val KEY = "weight_log"
    private fun prefs(context: Context) = context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun all(context: Context): List<Pair<Long, Double>> {
        val json = prefs(context).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { val o = arr.getJSONArray(it); o.getLong(0) to o.getDouble(1) }
        }.getOrDefault(emptyList()).sortedBy { it.first }
    }

    fun add(context: Context, kg: Double) {
        if (kg < 20.0 || kg > 300.0) return
        val today = todayEpochDay()
        val list = all(context).filter { it.first != today } + (today to kg)
        val arr = JSONArray()
        list.sortedBy { it.first }.takeLast(365).forEach { arr.put(JSONArray().put(it.first).put(it.second)) }
        prefs(context).edit().putString(KEY, arr.toString()).apply()
        UserProfile.setBodyWeightKg(context, kg)
    }
}
