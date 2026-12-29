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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

object PlanApplier {
    const val WORKOUT_PREFIX = "\uD83C\uDFCB Workout: "

    private fun habitFor(pf: PlanProfile, key: String): Pair<String, Int>? {
        val wake = pf.wakeHour * 60 + pf.wakeMinute
        val sleep = pf.sleepHour * 60 + pf.sleepMinute
        return when (key) {
            "water" -> "Drink enough water" to wake + 90
            "stretch" -> "Stretch 10 min" to wake + 20
            "meditate" -> "Meditate 10 min" to wake + 30
            "walk" -> "Walk 8,000 steps" to 17 * 60
            "nosugar" -> "No sugary drinks or snacks" to 15 * 60
            "read" -> "Read 20 min" to sleep - 60
            "journal" -> "Journal 5 min" to sleep - 45
            "sleep" -> "Sleep on time" to sleep - 30
            else -> null
        }
    }

    private fun targetFor(key: String): Pair<Int, String>? = when (key) {
        "stretch" -> 10 to "min"; "meditate" -> 10 to "min"; "read" -> 20 to "min"; "journal" -> 5 to "min"; "walk" -> 8000 to "steps"
        else -> null
    }

    suspend fun apply(context: Context, pf: PlanProfile, plan: List<PlanDay>) {
        val app = context.applicationContext
        val db = AppDatabase.get(app)
        val existing = db.habitDao().habits().first()
        for (key in pf.focus) {
            val (name, raw) = habitFor(pf, key) ?: continue
            val m = ((raw % 1440) + 1440) % 1440
            val h = m / 60
            val min = m % 60
            val found = existing.find { it.name.equals(name, ignoreCase = true) }
            val tg = targetFor(key)
            if (found == null) {
                val id = db.habitDao().insertHabit(
                    Habit(name = name, reminderHour = h, reminderMinute = min, targetAmount = tg?.first ?: 0, unit = tg?.second ?: "")
                ).toInt()
                HabitReminderScheduler.schedule(app, id, name, h, min)
            } else {
                var upd = found
                var changed = false
                if (found.reminderHour == null) {
                    upd = upd.copy(reminderHour = h, reminderMinute = min)
                    HabitReminderScheduler.schedule(app, found.id, found.name, h, min)
                    changed = true
                }
                if (found.targetAmount == 0 && tg != null) {
                    upd = upd.copy(targetAmount = tg.first, unit = tg.second)
                    changed = true
                }
                if (changed) db.habitDao().updateHabit(upd)
            }
        }
        syncWorkoutTodos(app, pf, plan, replace = true)
        DailyBriefScheduler.schedule(app, pf.briefHour, pf.briefMinute)
    }

    /** Keeps the next 14 days of workout to-dos (with reminders at the chosen time) in place. */
    suspend fun syncWorkoutTodos(context: Context, pf: PlanProfile, plan: List<PlanDay>, replace: Boolean) {
        val app = context.applicationContext
        val dao = AppDatabase.get(app).todoDao()
        val now = System.currentTimeMillis()
        var todos = dao.getAll().first()
        if (replace) {
            todos.filter { it.title.startsWith(WORKOUT_PREFIX) && !it.done && (it.reminderAt ?: 0L) > now }
                .forEach {
                    TodoReminderScheduler.cancel(app, it.id, it.title)
                    dao.delete(it)
                }
            todos = dao.getAll().first()
        }
        todos.filter { it.title.startsWith(WORKOUT_PREFIX) && !it.done && (it.reminderAt ?: now) < now - 7L * 86_400_000L }
            .forEach { dao.delete(it) }
        val byDow = plan.associateBy { it.dayOfWeek }
        for (i in 0 until 14) {
            val c = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, i)
                set(Calendar.HOUR_OF_DAY, pf.workoutHour)
                set(Calendar.MINUTE, pf.workoutMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val day = byDow[c.get(Calendar.DAY_OF_WEEK)] ?: continue
            if (c.timeInMillis <= now) continue
            val start = dayStart(c)
            val dup = todos.any {
                it.title.startsWith(WORKOUT_PREFIX) && (it.reminderAt ?: 0L) in start until start + 86_400_000L
            }
            if (dup) continue
            val title = "$WORKOUT_PREFIX${day.title} (${day.items.size} exercises, ~${day.approxMinutes} min)"
            val id = dao.insert(Todo(title = title, reminderAt = c.timeInMillis)).toInt()
            TodoReminderScheduler.schedule(app, id, title, c.timeInMillis)
        }
    }

    /** Moves a missed workout to the next free day (prefers a rest day) at the usual workout time. Returns a label or null. */
    suspend fun moveMissed(context: Context, todo: Todo): String? {
        val app = context.applicationContext
        val dao = AppDatabase.get(app).todoDao()
        val pf = UserProfile.load(app)
        val plan = planFromJson(UserProfile.getPlanJson(app))
        val dayTitle = todo.title.removePrefix(WORKOUT_PREFIX).substringBefore(" (")
        val others = dao.getAll().first().filter { it.title.startsWith(WORKOUT_PREFIX) && !it.done && it.id != todo.id && it.reminderAt != null }
        val busy = others.map { dayStart(Calendar.getInstance().apply { timeInMillis = it.reminderAt!! }) }.toSet()
        val planDows = plan.map { it.dayOfWeek }.toSet()
        val now = System.currentTimeMillis()

        fun candidate(requireRestDay: Boolean): Calendar? {
            for (i in 0..8) {
                val c = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, i)
                    set(Calendar.HOUR_OF_DAY, pf.workoutHour); set(Calendar.MINUTE, pf.workoutMinute)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                if (c.timeInMillis <= now) continue
                if (dayStart(c) in busy) continue
                if (requireRestDay && c.get(Calendar.DAY_OF_WEEK) in planDows) continue
                return c
            }
            return null
        }
        val target = candidate(true) ?: candidate(false) ?: return null

        TodoReminderScheduler.cancel(app, todo.id, todo.title)
        dao.update(todo.copy(reminderAt = target.timeInMillis))
        TodoReminderScheduler.schedule(app, todo.id, todo.title, target.timeInMillis)
        app.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).edit()
            .putString("moved_${epochDayOf(target.timeInMillis)}", dayTitle).apply()
        return java.text.SimpleDateFormat("EEE d MMM", java.util.Locale.getDefault()).format(target.time)
    }

    suspend fun skipMissed(context: Context, todo: Todo) {
        val app = context.applicationContext
        TodoReminderScheduler.cancel(app, todo.id, todo.title)
        AppDatabase.get(app).todoDao().delete(todo)
    }

    /** Logging any workout today ticks off today's planned workout to-do. */
    suspend fun completeTodayWorkoutTodo(context: Context) {
        val app = context.applicationContext
        val dao = AppDatabase.get(app).todoDao()
        val start = dayStart(Calendar.getInstance())
        dao.getAll().first()
            .filter { it.title.startsWith(WORKOUT_PREFIX) && !it.done && (it.reminderAt ?: 0L) in start until start + 86_400_000L }
            .forEach {
                dao.update(it.copy(done = true, doneAt = System.currentTimeMillis()))
                TodoReminderScheduler.cancel(app, it.id, it.title)
            }
    }

    private fun dayStart(c: Calendar): Long = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

object DailyBriefScheduler {
    private fun pi(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 31000, Intent(context, DailyBriefReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun schedule(context: Context, hour: Int, minute: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (before(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
        }
        am.setRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, AlarmManager.INTERVAL_DAY, pi(context))
    }

    fun cancel(context: Context) {
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(context))
    }

    fun scheduleFromProfile(context: Context) {
        if (!UserProfile.isSetupDone(context)) return
        val pf = UserProfile.load(context)
        schedule(context, pf.briefHour, pf.briefMinute)
    }
}

class DailyBriefReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.get(app)
                val tasksLeft = db.todoDao().getAll().first().count { !it.done && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && it.parentId == 0 }
                val habits = db.habitDao().habits().first()
                val logs = db.habitDao().logs().first()
                val today = todayEpochDay()
                val habitsDone = habits.count { h -> logs.any { it.habitId == h.id && it.day == today } }
                val pf = UserProfile.load(app)
                val plan = planFromJson(UserProfile.getPlanJson(app))
                val wk = todaysWorkout(app, plan)
                val t = computeTargets(pf)

                val lines = mutableListOf<String>()
                lines += if (wk != null) {
                    "Workout: ${wk.title} at %02d:%02d (~${wk.approxMinutes} min)".format(pf.workoutHour, pf.workoutMinute)
                } else "Rest day - recover well"
                lines += "$tasksLeft tasks left \u00b7 $habitsDone/${habits.count { isScheduled(it.scheduleMask, today) }} habits done"
                lines += "Aim: ${t.waterL} L water, ${t.proteinG} g protein"
                Exams.next(app)?.let { e ->
                    val d = e.daysLeft()
                    lines += e.subject + (if (d == 0L) " exam is today" else if (d == 1L) " exam is tomorrow" else " exam in $d days") +
                        (if (e.topics.isNotEmpty()) " (${e.doneCount}/${e.topics.size} topics)" else "")
                }
                val cardsDue = Flash.due(app).size
                if (cardsDue > 0) lines += "$cardsDue flashcards due"
                if (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) lines += "Your weekly review is ready in the app."
                if (wk != null && tasksLeft >= 6) lines += "Packed day: do just the first 3 exercises if short on time."

                val channelId = "autopilot_daily_brief"
                val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    nm.createNotificationChannel(NotificationChannel(channelId, "Daily briefing", NotificationManager.IMPORTANCE_DEFAULT))
                }
                val open = PendingIntent.getActivity(
                    app, 31000,
                    Intent(app, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val title = if (pf.name.isBlank()) "Your day" else "Good day, ${pf.name}"
                val brief =
                    NotificationCompat.Builder(app, channelId)
                        .setSmallIcon(android.R.drawable.ic_menu_today)
                        .setContentTitle(title)
                        .setContentText(lines.first())
                        .setStyle(NotificationCompat.BigTextStyle().bigText(lines.joinToString("\n")))
                        .setContentIntent(open)
                        .setAutoCancel(true)
                nm.notify(31000, Privacy.apply(app, brief, channelId, android.R.drawable.ic_menu_today, "Your day").build())
            } finally {
                pending.finish()
            }
        }
    }
}
