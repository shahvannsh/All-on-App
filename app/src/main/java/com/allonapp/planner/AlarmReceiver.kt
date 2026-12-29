package com.allonapp.planner

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ring(app, intent)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun ring(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra("alarm_id", 0)
        val saved = runCatching {
            AppDatabase.get(context).reverseAlarmDao().getEnabled().firstOrNull { it.id == alarmId }
        }.getOrNull()
        val label = saved?.label ?: intent.getStringExtra("label") ?: "All on App alarm"
        val soundType = saved?.soundType ?: intent.getStringExtra("sound_type") ?: AlarmSoundType.DEFAULT.name
        val customSoundPath = if (saved != null) saved.customSoundPath else intent.getStringExtra("custom_sound_path")
        val requireMathDismiss = saved?.requireMathDismiss ?: intent.getBooleanExtra("require_math_dismiss", false)

        L.init(context)
        AlarmService.start(context, Intent().apply {
            putExtra("alarm_id", alarmId)
            putExtra("label", label)
            putExtra("sound_type", soundType)
            putExtra("custom_sound_path", customSoundPath)
            putExtra("require_math_dismiss", requireMathDismiss)
        })

        // AlarmManager alarms fire once, so arm the next day.
        saved?.let { AlarmScheduler.scheduleNext(context, it) }
    }
}
