package com.allonapp.planner

import android.content.Context

data class PlanProfile(
    val name: String = "",
    val age: Int = 25,
    val sex: String = "other",
    val heightCm: Int = 170,
    val weightKg: Double = 70.0,
    val goal: String = "general",
    val level: String = "beginner",
    val equipment: String = "none",
    val limits: Set<String> = emptySet(),
    val days: Set<Int> = setOf(2, 4, 6),
    val sessionMin: Int = 40,
    val workoutHour: Int = 18,
    val workoutMinute: Int = 0,
    val wakeHour: Int = 7,
    val wakeMinute: Int = 0,
    val sleepHour: Int = 23,
    val sleepMinute: Int = 0,
    val briefHour: Int = 8,
    val briefMinute: Int = 0,
    val busy: String = "normal",
    val focus: Set<String> = setOf("water", "stretch")
)

object UserProfile {
    private const val NAME = "autopilot_prefs"
    private fun p(context: Context) = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun getBodyWeightKg(context: Context): Double =
        p(context).getFloat("body_weight_kg", 70f).toDouble()

    fun setBodyWeightKg(context: Context, kg: Double) {
        p(context).edit().putFloat("body_weight_kg", kg.toFloat()).apply()
    }

    fun getWeeklyWorkoutGoal(context: Context): Int =
        p(context).getInt("weekly_workout_goal", 4)

    fun setWeeklyWorkoutGoal(context: Context, goal: Int) {
        p(context).edit().putInt("weekly_workout_goal", goal).apply()
    }

    fun getSpeakReplies(context: Context): Boolean = p(context).getBoolean("speak_replies", false)

    fun setSpeakReplies(context: Context, on: Boolean) {
        p(context).edit().putBoolean("speak_replies", on).apply()
    }

    private fun monthKey(): String {
        val c = java.util.Calendar.getInstance()
        return "${c.get(java.util.Calendar.YEAR)}-${c.get(java.util.Calendar.MONTH)}"
    }

    /** 2 streak freezes per calendar month. */
    private fun monthlyLeft(context: Context): Int {
        val s = p(context)
        if (s.getString("freeze_month", "") != monthKey()) return 2
        return (2 - s.getInt("freeze_used", 0)).coerceAtLeast(0)
    }

    /** Level rewards add bonus freezes that never expire; the 2 monthly ones are used first. */
    fun bonusFreezes(context: Context): Int = p(context).getInt("bonus_freezes", 0)

    fun addBonusFreezes(context: Context, n: Int) {
        p(context).edit().putInt("bonus_freezes", bonusFreezes(context) + n).apply()
    }

    fun freezesLeft(context: Context): Int = monthlyLeft(context) + bonusFreezes(context)

    fun useFreeze(context: Context) {
        val s = p(context)
        if (monthlyLeft(context) > 0) {
            val used = if (s.getString("freeze_month", "") == monthKey()) s.getInt("freeze_used", 0) else 0
            s.edit().putString("freeze_month", monthKey()).putInt("freeze_used", used + 1).apply()
        } else if (bonusFreezes(context) > 0) {
            s.edit().putInt("bonus_freezes", bonusFreezes(context) - 1).apply()
        }
    }

    fun isSetupDone(context: Context): Boolean = p(context).getBoolean("setup_done", false)

    fun getPlanJson(context: Context): String? = p(context).getString("plan_json", null)

    fun setPlanJson(context: Context, json: String) {
        p(context).edit().putString("plan_json", json).apply()
    }

    fun getRestSeconds(context: Context): Int = p(context).getInt("rest_seconds", 90)

    fun load(context: Context): PlanProfile {
        val s = p(context)
        val d = PlanProfile()
        return PlanProfile(
            name = s.getString("pf_name", d.name) ?: d.name,
            age = s.getInt("pf_age", d.age),
            sex = s.getString("pf_sex", d.sex) ?: d.sex,
            heightCm = s.getInt("pf_height", d.heightCm),
            weightKg = getBodyWeightKg(context),
            goal = s.getString("pf_goal", d.goal) ?: d.goal,
            level = s.getString("pf_level", d.level) ?: d.level,
            equipment = s.getString("pf_equip", d.equipment) ?: d.equipment,
            limits = s.getStringSet("pf_limits", d.limits) ?: d.limits,
            days = (s.getStringSet("pf_days", null)?.mapNotNull { it.toIntOrNull() }?.toSet()) ?: d.days,
            sessionMin = s.getInt("pf_session", d.sessionMin),
            workoutHour = s.getInt("pf_wk_h", d.workoutHour),
            workoutMinute = s.getInt("pf_wk_m", d.workoutMinute),
            wakeHour = s.getInt("pf_wake_h", d.wakeHour),
            wakeMinute = s.getInt("pf_wake_m", d.wakeMinute),
            sleepHour = s.getInt("pf_sleep_h", d.sleepHour),
            sleepMinute = s.getInt("pf_sleep_m", d.sleepMinute),
            briefHour = s.getInt("pf_brief_h", d.briefHour),
            briefMinute = s.getInt("pf_brief_m", d.briefMinute),
            busy = s.getString("pf_busy", d.busy) ?: d.busy,
            focus = s.getStringSet("pf_focus", d.focus) ?: d.focus
        )
    }

    /** Uses the Google account's first name when the user has not typed a name yet. */
    fun fillNameIfBlank(context: Context, name: String) {
        val pf = load(context)
        if (pf.name.isBlank() && name.isNotBlank()) save(context, pf.copy(name = name.trim()))
    }

    fun save(context: Context, pf: PlanProfile) {
        setBodyWeightKg(context, pf.weightKg)
        setWeeklyWorkoutGoal(context, pf.days.size.coerceIn(1, 7))
        p(context).edit()
            .putString("pf_name", pf.name)
            .putInt("pf_age", pf.age)
            .putString("pf_sex", pf.sex)
            .putInt("pf_height", pf.heightCm)
            .putString("pf_goal", pf.goal)
            .putString("pf_level", pf.level)
            .putString("pf_equip", pf.equipment)
            .putStringSet("pf_limits", pf.limits)
            .putStringSet("pf_days", pf.days.map { it.toString() }.toSet())
            .putInt("pf_session", pf.sessionMin)
            .putInt("pf_wk_h", pf.workoutHour).putInt("pf_wk_m", pf.workoutMinute)
            .putInt("pf_wake_h", pf.wakeHour).putInt("pf_wake_m", pf.wakeMinute)
            .putInt("pf_sleep_h", pf.sleepHour).putInt("pf_sleep_m", pf.sleepMinute)
            .putInt("pf_brief_h", pf.briefHour).putInt("pf_brief_m", pf.briefMinute)
            .putString("pf_busy", pf.busy)
            .putStringSet("pf_focus", pf.focus)
            .putBoolean("setup_done", true)
            .apply()
    }

    fun lastRestOrDefault(): Int = RestTimer.lastSeconds

    fun setRestSeconds(context: Context, sec: Int) {
        p(context).edit().putInt("rest_seconds", sec).apply()
    }
}
