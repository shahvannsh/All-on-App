package com.allonapp.planner

import kotlin.math.roundToInt

data class Suggestion(val weightKg: Double, val note: String)

private fun round25(x: Double) = (x / 2.5).roundToInt() * 2.5

/** Simple progressive-overload rules from past logs (newest first internally). */
fun suggestNext(entries: List<WorkoutEntry>, item: PlanItem): Suggestion? {
    val hist = entries.filter { it.exercise.equals(item.name, ignoreCase = true) }.sortedByDescending { it.createdAt }
    val last = hist.firstOrNull() ?: return null
    val bump = if (item.anim == "SQUAT" || item.anim == "HINGE") 5.0 else 2.5

    val stalled = hist.size >= 3 && hist.take(3).all { it.weightKg == last.weightKg && it.reps <= last.reps }
    return when {
        last.weightKg > 0 && stalled && last.reps < item.reps ->
            Suggestion(round25(last.weightKg * 0.9), "Stalled 3 sessions - deload to ${round25(last.weightKg * 0.9)} kg")
        last.weightKg > 0 && last.reps >= item.reps ->
            Suggestion(last.weightKg + bump, "Hit all reps - try ${last.weightKg + bump} kg")
        last.weightKg > 0 && last.reps < (item.reps * 0.8).toInt() ->
            Suggestion(last.weightKg, "Struggled last time - repeat ${last.weightKg} kg")
        last.weightKg > 0 -> Suggestion(last.weightKg, "Keep ${last.weightKg} kg and beat ${last.reps} reps")
        last.reps >= item.reps -> Suggestion(0.0, "Easy last time - aim for ${item.reps + 2} reps")
        else -> Suggestion(0.0, "Beat last time: ${last.reps} reps")
    }
}
