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
import java.util.Calendar

class TodayWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val views = build(context.applicationContext)
                ids.forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun refresh(context: Context) {
            val app = context.applicationContext
            WaterWidget.refresh(app)
            TasksWidget.refresh(app)
            HabitsWidget.refresh(app)
            WorkoutWidget.refresh(app)
            StreakWidget.refresh(app)
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, TodayWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val views = build(app)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private fun open(context: Context, code: Int, route: String?): PendingIntent {
            val i = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (route != null) putExtra("route", route)
            }
            return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private suspend fun build(context: Context): RemoteViews {
            val db = AppDatabase.get(context)
            val tasksLeft = db.todoDao().getAll().first().count { !it.done && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && it.parentId == 0 }
            val habits = db.habitDao().habits().first()
            val logs = db.habitDao().logs().first()
            val today = todayEpochDay()
            val habitsDone = habits.count { h -> logs.any { it.habitId == h.id && it.day == today } }
            val plan = planFromJson(UserProfile.getPlanJson(context))
            val wk = todaysWorkout(context, plan)
            val pf = UserProfile.load(context)

            val views = RemoteViews(context.packageName, R.layout.widget_today)
            views.setTextViewText(R.id.widget_title, if (pf.name.isBlank()) "Today" else "Today, ${pf.name}")
            views.setTextViewText(
                R.id.widget_workout,
                if (wk != null) "%s at %02d:%02d".format(wk.title, pf.workoutHour, pf.workoutMinute)
                else if (UserProfile.isSetupDone(context)) "Rest day" else "Tap to set up your plan"
            )
            views.setTextViewText(R.id.widget_stats, "$tasksLeft tasks left  \u00b7  $habitsDone/${habits.count { isScheduled(it.scheduleMask, today) }} habits")
            if (Privacy.widgetsLocked(context)) {
                views.setTextViewText(R.id.widget_title, "Today")
                views.setTextViewText(R.id.widget_workout, "Locked")
                views.setTextViewText(R.id.widget_stats, "Tap to open")
            }
            views.setOnClickPendingIntent(R.id.widget_root, open(context, 1, null))
            views.setOnClickPendingIntent(R.id.widget_btn_voice, open(context, 2, "voice"))
            views.setOnClickPendingIntent(R.id.widget_btn_workout, open(context, 3, if (wk != null) "session" else "workout"))
            return views
        }
    }
}
