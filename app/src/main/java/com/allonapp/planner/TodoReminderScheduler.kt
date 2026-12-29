package com.allonapp.planner

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object TodoReminderScheduler {
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_ID = "todo_id"

    private fun pendingIntent(context: Context, todoId: Int, title: String): PendingIntent {
        val intent = Intent(context, TodoReminderReceiver::class.java)
            .putExtra(EXTRA_ID, todoId)
            .putExtra(EXTRA_TITLE, title)
        return PendingIntent.getBroadcast(
            context, todoId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(context: Context, todoId: Int, title: String, atMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, todoId, title)
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        } catch (e: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    fun cancel(context: Context, todoId: Int, title: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, todoId, title))
    }
}
