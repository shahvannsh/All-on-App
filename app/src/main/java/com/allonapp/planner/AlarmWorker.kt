package com.allonapp.planner

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class AlarmWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val dao = AppDatabase.get(applicationContext).reverseAlarmDao()
        val alarms = dao.getEnabled()
        if (alarms.isEmpty()) return Result.success()

        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)
        var anyRetry = false

        for (alarm in alarms) {
            if (alarm.lat == 0.0 && alarm.lon == 0.0) continue
            if (alarm.lastCheckDate == todayKey) continue

            val now = Calendar.getInstance()
            val wakeCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, alarm.wakeHour)
                set(Calendar.MINUTE, alarm.wakeMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (before(now)) add(Calendar.DAY_OF_YEAR, 1)
            }
            val diffMinutes = (wakeCal.timeInMillis - now.timeInMillis) / 60000
            if (diffMinutes !in 0..240) continue // only check 0-4h before this alarm's wake time

            val forecast = WeatherApi.forecastForHour(alarm.lat, alarm.lon, alarm.wakeHour).getOrNull()
            if (forecast == null) {
                anyRetry = true
                continue
            }

            val (hour, minute) = decideWakeTime(alarm, forecast)
            AlarmScheduler.scheduleAt(applicationContext, alarm, hour, minute)

            val summary = if (hour != alarm.wakeHour || minute != alarm.wakeMinute) {
                "Moved earlier to %02d:%02d - %s (%d%% rain)".format(hour, minute, forecast.description, forecast.precipProbPercent)
            } else {
                "Kept at %02d:%02d - %s (%d%% rain)".format(hour, minute, forecast.description, forecast.precipProbPercent)
            }
            dao.update(alarm.copy(lastCheckDate = todayKey, lastCheckSummary = summary))
        }

        return if (anyRetry) Result.retry() else Result.success()
    }

    companion object {
        private const val WORK_NAME = "autopilot_alarm_check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<AlarmWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
