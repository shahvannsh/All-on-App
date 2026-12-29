package com.allonapp.planner

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.flow.first
import androidx.core.app.NotificationCompat

class HabitReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra("name") ?: "Habit reminder"
        val habitId = intent.getIntExtra("habit_id", 0)
        val channelId = "autopilot_habit_reminders"
        val mask = runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                AppDatabase.get(context.applicationContext).habitDao().habits().first().find { it.id == habitId }?.scheduleMask
            }
        }.getOrNull() ?: 127
        if (!isScheduled(mask, todayEpochDay())) return
        val doneToday = runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                AppDatabase.get(context.applicationContext).habitDao().logs().first().any { it.habitId == habitId && it.day == todayEpochDay() }
            }
        }.getOrDefault(false)
        if (doneToday) return

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Habit reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context, 20000 + habitId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_today)
            .setContentTitle("Habit reminder")
            .setContentText("Time for: $name")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .addAction(0, "Done", actionPendingIntent(context, ACTION_HABIT_DONE, habitId, name, 20000 + habitId, 70000 + habitId))
            .addAction(0, "Snooze 30m", actionPendingIntent(context, ACTION_HABIT_SNOOZE, habitId, name, 20000 + habitId, 80000 + habitId))
        val notification = Privacy.apply(context, builder, channelId, android.R.drawable.ic_menu_today, "Habit reminder").build()

        nm.notify(20000 + habitId, notification)
    }
}
