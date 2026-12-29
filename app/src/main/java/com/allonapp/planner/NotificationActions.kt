package com.allonapp.planner

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

const val ACTION_TODO_DONE = "com.allonapp.planner.TODO_DONE"
const val ACTION_TODO_SNOOZE = "com.allonapp.planner.TODO_SNOOZE"
const val ACTION_HABIT_DONE = "com.allonapp.planner.HABIT_DONE"
const val ACTION_HABIT_SNOOZE = "com.allonapp.planner.HABIT_SNOOZE"

fun actionPendingIntent(context: Context, action: String, id: Int, title: String, notifId: Int, code: Int): PendingIntent {
    val i = Intent(context, NotificationActionReceiver::class.java).setAction(action)
        .putExtra("id", id).putExtra("title", title).putExtra("notif_id", notifId)
    return PendingIntent.getBroadcast(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

object TodoActions {
    /** Marks done, cancels its reminder, and creates the next occurrence for repeating tasks. */
    suspend fun complete(context: Context, todo: Todo) {
        val app = context.applicationContext
        val dao = AppDatabase.get(app).todoDao()
        dao.update(todo.copy(done = true, doneAt = System.currentTimeMillis()))
        if (todo.reminderAt != null) TodoReminderScheduler.cancel(app, todo.id, todo.title)
        val step = when (todo.repeatMode) { 1 -> 86_400_000L; 2 -> 7 * 86_400_000L; else -> 0L }
        if (step > 0 && todo.reminderAt != null) {
            var next = todo.reminderAt + step
            val now = System.currentTimeMillis()
            while (next <= now) next += step
            val id = dao.insert(Todo(title = todo.title, reminderAt = next, priority = todo.priority, repeatMode = todo.repeatMode, project = todo.project)).toInt()
            TodoReminderScheduler.schedule(app, id, todo.title, next)
        }
    }
}

object SnoozeScheduler {
    fun habit(context: Context, habitId: Int, name: String, atMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 40000 + habitId,
            Intent(context, HabitReminderReceiver::class.java).putExtra("habit_id", habitId).putExtra("name", name),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi) }
        catch (e: SecurityException) { am.set(AlarmManager.RTC_WAKEUP, atMillis, pi) }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val id = intent.getIntExtra("id", 0)
        val title = intent.getStringExtra("title") ?: ""
        val notifId = intent.getIntExtra("notif_id", 0)
        val action = intent.action ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(app)
                val now = System.currentTimeMillis()
                when (action) {
                    ACTION_TODO_DONE -> {
                        val all = db.todoDao().getAll().first()
                        val todo = all.find { it.id == id } ?: all.firstOrNull { !it.done && it.title == title }
                        if (todo != null && !todo.done) TodoActions.complete(app, todo)
                    }
                    ACTION_TODO_SNOOZE -> TodoReminderScheduler.schedule(app, id, title, now + 10 * 60_000L)
                    ACTION_HABIT_DONE -> {
                        val already = db.habitDao().logs().first().any { it.habitId == id && it.day == todayEpochDay() }
                        if (!already) db.habitDao().insertLog(HabitLog(habitId = id, day = todayEpochDay()))
                    }
                    ACTION_HABIT_SNOOZE -> SnoozeScheduler.habit(app, id, title, now + 30 * 60_000L)
                }
                (app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(notifId)
                // make sure open screens and home-screen widgets pick up the change right away
                runCatching { db.invalidationTracker.refreshVersionsAsync() }
                runCatching { TodayWidget.refresh(app) }
            } finally {
                pending.finish()
            }
        }
    }
}
