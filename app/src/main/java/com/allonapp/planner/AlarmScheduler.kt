package com.allonapp.planner

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object AlarmScheduler {

    private fun pendingIntent(context: Context, alarm: ReverseAlarm): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("alarm_id", alarm.id)
            putExtra("label", alarm.label)
            putExtra("sound_type", alarm.soundType)
            putExtra("custom_sound_path", alarm.customSoundPath)
            putExtra("require_math_dismiss", alarm.requireMathDismiss)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, alarm.id, intent, flags)
    }

    fun scheduleAt(context: Context, alarm: ReverseAlarm, hour: Int, minute: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
        }
        setAt(context, alarm, cal)
    }

    fun scheduleNext(context: Context, alarm: ReverseAlarm) {
        setAt(context, alarm, nextRingAfterFiring(Calendar.getInstance(), alarm.wakeHour, alarm.wakeMinute))
    }

    private fun setAt(context: Context, alarm: ReverseAlarm, cal: Calendar) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, alarm)
        val info = AlarmManager.AlarmClockInfo(cal.timeInMillis, pi)
        try {
            am.setAlarmClock(info, pi)
        } catch (e: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    fun cancel(context: Context, alarm: ReverseAlarm) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, alarm))
    }
}
