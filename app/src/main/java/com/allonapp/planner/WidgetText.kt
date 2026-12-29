package com.allonapp.planner

/** Wording for the Workout and Streak widgets. Pure, so it can be tested. */
object WidgetText {
    data class Lines(val headline: String, val sub: String)

    private fun clock(m: Int): String = "%02d:%02d".format((m / 60) % 24, m % 60)

    private fun week(days: Int): String = if (days == 1) "1 workout day this week" else "$days workout days this week"

    /** [name] is null on a rest day; [timeMin] is minutes since midnight when the workout has a set time. */
    fun workout(name: String?, timeMin: Int?, done: Boolean, weekDays: Int): Lines = when {
        name == null -> Lines("Rest day", week(weekDays))
        done -> Lines("Workout done", "$name. ${week(weekDays)}")
        timeMin != null -> Lines(name, "Today at ${clock(timeMin)}. ${week(weekDays)}")
        else -> Lines(name, "Today. ${week(weekDays)}")
    }

    fun streak(level: Int, title: String, best: Int, doneToday: Int, dueToday: Int): Lines {
        val head = when {
            best <= 0 -> "No streak yet"
            best == 1 -> "1 day streak"
            else -> "$best day streak"
        }
        val habits = if (dueToday <= 0) "No habits today" else "$doneToday of $dueToday habits done today"
        return Lines(head, "Level $level $title. $habits")
    }
}
