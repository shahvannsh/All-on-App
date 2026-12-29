package com.allonapp.planner

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

/** Bedtime wind-down reminder + sleep goal. Prefs use the "study_sleep_" prefix so backups include them. */
object Sleep {
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)
    private const val REQ = 9100

    fun enabled(c: Context) = prefs(c).getBoolean("study_sleep_on", false)
    fun bedMin(c: Context) = prefs(c).getInt("study_sleep_bed", 23 * 60)
    fun wakeMin(c: Context) = prefs(c).getInt("study_sleep_wake", 7 * 60)
    fun windMin(c: Context) = prefs(c).getInt("study_sleep_wind", 30)

    /** Planned sleep in minutes between bedtime and wake time (wraps past midnight). */
    fun goalMin(c: Context): Int = ((wakeMin(c) - bedMin(c)) % 1440 + 1440) % 1440

    fun save(c: Context, on: Boolean, bed: Int, wake: Int, wind: Int) {
        prefs(c).edit().putBoolean("study_sleep_on", on).putInt("study_sleep_bed", bed)
            .putInt("study_sleep_wake", wake).putInt("study_sleep_wind", wind).apply()
        reschedule(c)
    }

    private fun pi(c: Context) = PendingIntent.getBroadcast(
        c, REQ, Intent(c, SleepReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun reschedule(c: Context) {
        val app = c.applicationContext
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi(app))
        if (!enabled(app)) return
        val at = ((bedMin(app) - windMin(app)) % 1440 + 1440) % 1440
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, at / 60); set(Calendar.MINUTE, at % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        am.setRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi(app))
    }
}

class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val channelId = "autopilot_sleep"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(channelId, "Bedtime", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, 9101,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("route", "sleep"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("Wind down")
            .setContentText("Bedtime is at " + fmtMin(Sleep.bedMin(context)) + ". Put the phone down soon.")
            .setContentIntent(open)
            .setAutoCancel(true)
        nm.notify(9102, Privacy.apply(context, builder, channelId, android.R.drawable.ic_menu_recent_history, "Bedtime").build())
    }
}
