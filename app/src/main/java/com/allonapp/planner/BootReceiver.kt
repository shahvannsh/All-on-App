package com.allonapp.planner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * AlarmManager alarms are cleared on reboot. Re-arm every enabled reverse
 * alarm, and restart the hourly weather-check worker if any are enabled.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
          try {
            val dao = AppDatabase.get(appContext).reverseAlarmDao()
            val enabled = dao.getEnabled()
            enabled.forEach { alarm ->
                AlarmScheduler.scheduleAt(appContext, alarm, alarm.wakeHour, alarm.wakeMinute)
            }
            if (enabled.isNotEmpty()) {
                AlarmWorker.schedule(appContext)
            }
            AppDatabase.get(appContext).habitDao().habits().first().forEach { h ->
                if (h.reminderHour != null && h.reminderMinute != null) {
                    HabitReminderScheduler.schedule(appContext, h.id, h.name, h.reminderHour, h.reminderMinute)
                }
            }
            val now = System.currentTimeMillis()
            AppDatabase.get(appContext).todoDao().getAll().first().forEach { t ->
                val at = t.reminderAt
                if (!t.done && at != null && at > now) TodoReminderScheduler.schedule(appContext, t.id, t.title, at)
            }
            runCatching { Timetable.rescheduleAll(appContext) }
            runCatching { Sleep.reschedule(appContext) }
            DailyBriefScheduler.scheduleFromProfile(appContext)
          } finally {
            pending.finish()
          }
        }
    }
}
