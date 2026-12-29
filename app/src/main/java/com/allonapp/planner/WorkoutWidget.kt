package com.allonapp.planner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Home-screen card: today's workout (name and time), or a rest day, plus workout days this week. Tap to open the Workout tab. */
class WorkoutWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val views = build(app)
                ids.forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, WorkoutWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val views = build(app)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private suspend fun build(context: Context): RemoteViews {
            val db = AppDatabase.get(context)
            val now = java.util.Calendar.getInstance()
            val dayStart = (now.clone() as java.util.Calendar).apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
            val dayEnd = dayStart + 24L * 60 * 60 * 1000
            val todays = db.todoDao().getAll().first()
                .filter { it.parentId == 0 && it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && (it.reminderAt ?: -1L) in dayStart until dayEnd }
                .sortedBy { it.reminderAt }
            val shown = todays.firstOrNull { !it.done } ?: todays.firstOrNull()
            val allDone = todays.isNotEmpty() && todays.all { it.done }
            val timeMin = shown?.reminderAt?.let {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = it }
                c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE)
            }
            val today = todayEpochDay()
            val weekDays = db.workoutDao().getAll().first().map { epochDayOf(it.createdAt) }.filter { it in (today - 6)..today }.distinct().size
            val name = shown?.title?.removePrefix(PlanApplier.WORKOUT_PREFIX)?.trim()?.ifBlank { "Workout" }
            val lines = WidgetText.workout(name, timeMin, allDone, weekDays)

            val views = RemoteViews(context.packageName, R.layout.widget_workout)
            views.setTextViewText(R.id.workout_headline, lines.headline)
            views.setTextViewText(R.id.workout_sub, lines.sub)
            if (Privacy.widgetsLocked(context)) {
                views.setTextViewText(R.id.workout_headline, "Locked")
                views.setTextViewText(R.id.workout_sub, "Tap to open")
            }
            val open = PendingIntent.getActivity(
                context, 7401,
                Intent(context, MainActivity::class.java).apply {
                    putExtra("route", "workout")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.workout_root, open)
            return views
        }
    }
}
