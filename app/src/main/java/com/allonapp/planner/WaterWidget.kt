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
import kotlinx.coroutines.launch

/** Home-screen water tracker: shows today's total and adds 250 / 500 ml with one tap, without opening the app. */
class WaterWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = build(context.applicationContext)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_ADD) {
            val app = context.applicationContext
            val ml = intent.getIntExtra("ml", 250).coerceIn(10, 2000)
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    IntakeLog.addWater(app, ml)
                    IntakeLog.syncWaterHabit(app, targetMl(app))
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
        const val ACTION_ADD = "com.allonapp.planner.WATER_ADD"

        private fun targetMl(context: Context): Int = (computeTargets(UserProfile.load(context)).waterL * 1000).toInt().coerceAtLeast(1)

        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, WaterWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(app)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun addIntent(context: Context, ml: Int): PendingIntent = PendingIntent.getBroadcast(
            context, 7000 + ml,
            Intent(context, WaterWidget::class.java).setAction(ACTION_ADD).putExtra("ml", ml),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun build(context: Context): RemoteViews {
            val water = IntakeLog.water(context)
            val target = targetMl(context)
            val views = RemoteViews(context.packageName, R.layout.widget_water)
            views.setTextViewText(R.id.water_value, "%.2f of %.1f L today".format(water / 1000f, target / 1000f))
            views.setProgressBar(R.id.water_bar, 100, ((water * 100L) / target).toInt().coerceIn(0, 100), false)
            views.setOnClickPendingIntent(R.id.water_add_250, addIntent(context, 250))
            views.setOnClickPendingIntent(R.id.water_add_500, addIntent(context, 500))
            val open = PendingIntent.getActivity(
                context, 7001,
                Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.water_title, open)
            return views
        }
    }
}
