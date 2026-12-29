package com.allonapp.planner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Home-screen habit list: today's unfinished habits; tap to log (amount-based habits open the app). */
class HabitsWidget : AppWidgetProvider() {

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

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DONE && !Privacy.widgetsLocked(context)) {
            val app = context.applicationContext
            val id = intent.getIntExtra("id", -1)
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = AppDatabase.get(app).habitDao()
                    if (dao.habits().first().any { it.id == id }) dao.insertLog(HabitLog(habitId = id, day = todayEpochDay()))
                    refresh(app)
                    TodayWidget.refresh(app)
                } finally {
                    pending.finish()
                }
            }
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_DONE = "com.allonapp.planner.HABIT_DONE"
        private const val MAX_ROWS = 4

        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, HabitsWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val views = build(app)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private suspend fun build(context: Context): RemoteViews {
            val db = AppDatabase.get(context)
            val today = todayEpochDay()
            val doneIds = db.habitDao().logs().first().filter { it.day == today }.map { it.habitId }.toSet()
            val due = db.habitDao().habits().first().filter { isScheduled(it.scheduleMask, today) }
            val open = due.filter { it.id !in doneIds }
            val views = RemoteViews(context.packageName, R.layout.widget_habits)
            views.setTextViewText(R.id.habits_title, "Habits (" + (due.size - open.size) + "/" + due.size + ")")
            val rowIds = intArrayOf(R.id.habits_row1, R.id.habits_row2, R.id.habits_row3, R.id.habits_row4)
            val launch = PendingIntent.getActivity(
                context, 7201,
                Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (i in 0 until MAX_ROWS) {
                val h = open.getOrNull(i)
                if (h == null) {
                    views.setViewVisibility(rowIds[i], View.GONE)
                } else {
                    views.setViewVisibility(rowIds[i], View.VISIBLE)
                    views.setTextViewText(rowIds[i], "\u25CB  " + h.name)
                    val click = if (h.targetAmount > 0) launch else PendingIntent.getBroadcast(
                        context, 7210 + i,
                        Intent(context, HabitsWidget::class.java).setAction(ACTION_DONE).putExtra("id", h.id),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(rowIds[i], click)
                }
            }
            views.setTextViewText(
                R.id.habits_empty,
                if (due.isEmpty()) "No habits today" else if (open.isEmpty()) "All done \uD83C\uDF89" else if (open.size > MAX_ROWS) "+" + (open.size - MAX_ROWS) + " more in the app" else ""
            )
            views.setOnClickPendingIntent(R.id.habits_title, launch)
            if (Privacy.widgetsLocked(context)) {
                views.setTextViewText(R.id.habits_title, "Habits")
                for (row in rowIds) views.setViewVisibility(row, View.GONE)
                views.setTextViewText(R.id.habits_empty, "Locked. Tap the title to open.")
            }
            return views
        }
    }
}
