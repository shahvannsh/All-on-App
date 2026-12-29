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

/** Home-screen task list: shows the top 4 open tasks; tap one to mark it done without opening the app. */
class TasksWidget : AppWidgetProvider() {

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
                    val todo = AppDatabase.get(app).todoDao().getAll().first().firstOrNull { it.id == id && !it.done }
                    if (todo != null) TodoActions.complete(app, todo)
                    refresh(app)
                } finally {
                    pending.finish()
                }
            }
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_DONE = "com.allonapp.planner.TASK_DONE"
        private const val MAX_ROWS = 4

        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, TasksWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val views = build(app)
                ids.forEach { manager.updateAppWidget(it, views) }
            }
        }

        private suspend fun build(context: Context): RemoteViews {
            val open = AppDatabase.get(context).todoDao().getAll().first()
                .filter { !it.done && it.parentId == 0 && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) }
                .sortedWith(compareByDescending<Todo> { it.priority }.thenBy { it.reminderAt ?: Long.MAX_VALUE })
            val views = RemoteViews(context.packageName, R.layout.widget_tasks)
            views.setTextViewText(R.id.tasks_title, "Tasks (" + open.size + " left)")
            val rowIds = intArrayOf(R.id.tasks_row1, R.id.tasks_row2, R.id.tasks_row3, R.id.tasks_row4)
            for (i in 0 until MAX_ROWS) {
                val t = open.getOrNull(i)
                if (t == null) {
                    views.setViewVisibility(rowIds[i], View.GONE)
                } else {
                    views.setViewVisibility(rowIds[i], View.VISIBLE)
                    views.setTextViewText(rowIds[i], "\u25CB  " + (if (t.priority == 1) "\u2757 " else "") + t.title)
                    views.setOnClickPendingIntent(
                        rowIds[i],
                        PendingIntent.getBroadcast(
                            context, 7100 + i,
                            Intent(context, TasksWidget::class.java).setAction(ACTION_DONE).putExtra("id", t.id),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    )
                }
            }
            views.setTextViewText(R.id.tasks_empty, if (open.isEmpty()) "All done \uD83C\uDF89" else if (open.size > MAX_ROWS) "+" + (open.size - MAX_ROWS) + " more in the app" else "")
            val launch = PendingIntent.getActivity(
                context, 7101,
                Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.tasks_title, launch)
            if (Privacy.widgetsLocked(context)) {
                views.setTextViewText(R.id.tasks_title, "Tasks")
                for (row in rowIds) views.setViewVisibility(row, View.GONE)
                views.setTextViewText(R.id.tasks_empty, "Locked. Tap the title to open.")
            }
            return views
        }
    }
}
