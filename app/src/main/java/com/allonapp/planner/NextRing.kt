package com.allonapp.planner

import java.util.Calendar

/** Next ring after an alarm has fired. Skips a wake time less than 4 h ahead, because the weather check may have rung it early. */
fun nextRingAfterFiring(now: Calendar, hour: Int, minute: Int): Calendar {
    val next = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    while (next.timeInMillis - now.timeInMillis <= 4 * 3_600_000L) next.add(Calendar.DAY_OF_YEAR, 1)
    return next
}
