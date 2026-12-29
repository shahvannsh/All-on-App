package com.allonapp.planner

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Daily repeating reminder for a habit. Uses inexact setRepeating (no
 * SCHEDULE_EXACT_ALARM needed) since being a few minutes late for a habit
 * nudge is fine, unlike the wake-up alarm.
 */
object HabitReminderScheduler {
    private fun pendingIntent(context: Context, habitId: Int, name: String): PendingIntent {
        val intent = Intent(context, HabitReminderReceiver::class.java)
            .putExtra("habit_id", habitId)
            .putExtra("name", name)
        return PendingIntent.getBroadcast(
            context, 20000 + habitId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context, habitId: Int, name: String, hour: Int, minute: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
        }
        am.setRepeating(
            AlarmManager.RTC_WAKEUP, cal.timeInMillis,
            AlarmManager.INTERVAL_DAY, pendingIntent(context, habitId, name)
        )
    }

    fun cancel(context: Context, habitId: Int, name: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, habitId, name))
    }
}
