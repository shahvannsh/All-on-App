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

/** Home-screen card: longest current habit streak, level and title, habits done today. Tap to open Habits. */
class StreakWidget : AppWidgetProvider() {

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
            val ids = manager.getAppWidgetIds(ComponentName(app, StreakWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val views = build(app)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private suspend fun build(context: Context): RemoteViews {
            val db = AppDatabase.get(context)
            val today = todayEpochDay()
            val habits = db.habitDao().habits().first()
            val logs = db.habitDao().logs().first()
            val doneIds = logs.filter { it.day == today }.map { it.habitId }.toSet()
            var best = 0
            var due = 0
            var done = 0
            for (h in habits) {
                val days = logs.filter { it.habitId == h.id }.map { it.day }.toSet()
                best = maxOf(best, currentStreakScheduled(days, today, h.scheduleMask))
                if (isScheduled(h.scheduleMask, today)) {
                    due++
                    if (h.id in doneIds) done++
                }
            }
            val total = context.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE).getInt("gam_total", 0)
            val level = Gamification.levelFor(total)
            val title = LevelRewards.personalTitle(level, Gamification.focusArea(context))
            val lines = WidgetText.streak(level, title, best, done, due)

            val views = RemoteViews(context.packageName, R.layout.widget_streak)
            views.setTextViewText(R.id.streak_headline, lines.headline)
            views.setTextViewText(R.id.streak_sub, lines.sub)
            val open = PendingIntent.getActivity(
                context, 7402,
                Intent(context, MainActivity::class.java).apply {
                    putExtra("route", "habits")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.streak_root, open)
            return views
        }
    }
}
