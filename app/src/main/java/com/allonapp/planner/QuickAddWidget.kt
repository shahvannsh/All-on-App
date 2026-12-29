package com.allonapp.planner

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.flow.MutableStateFlow

/** Bridge between launch intents (widget, shortcut) and the Compose UI: bump the counter to open the quick-add dialog. */
object QuickAddRequest {
    val flow = MutableStateFlow(0)
    val tab = MutableStateFlow(0)

    /** Opens the quick-add dialog on a given tab (0 task, 1 habit, 2 water, 3 weight, 4 workout). */
    fun open(t: Int) {
        tab.value = t
        flow.value = flow.value + 1
    }

    fun fromIntent(intent: Intent?) {
        if (intent == null) return
        val wanted = intent.getBooleanExtra("quick_add", false) || intent.getStringExtra("quick_add") == "true"
        if (wanted) {
            intent.removeExtra("quick_add")
            tab.value = 0
            flow.value = flow.value + 1
        }
    }
}

/** One-tap "Add task" button for the home screen. */
class QuickAddWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_quickadd)
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("quick_add", true)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        views.setOnClickPendingIntent(
            R.id.quickadd_root,
            PendingIntent.getActivity(context, 7301, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        )
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}
