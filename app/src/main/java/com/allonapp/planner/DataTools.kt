package com.allonapp.planner

import android.content.Context
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject

object DataWipe {
    /** Erases everything the app stores on this phone (database, settings, keys, schedules, auto-backup link). */
    suspend fun wipeAll(context: Context) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val db = AppDatabase.get(app)
        runCatching {
            db.todoDao().getAll().first().forEach { if (it.reminderAt != null) TodoReminderScheduler.cancel(app, it.id, it.title) }
            db.habitDao().habits().first().forEach { if (it.reminderHour != null) HabitReminderScheduler.cancel(app, it.id, it.name) }
            db.reverseAlarmDao().getAll().first().forEach { AlarmScheduler.cancel(app, it) }
        }
        runCatching { DailyBriefScheduler.cancel(app) }
        runCatching { Timetable.classes(app).forEach { Timetable.cancel(app, it) } }
        runCatching { WorkManager.getInstance(app).cancelAllWork() }
        db.clearAllTables()
        runCatching { WallpaperStore.clear(app) }
        runCatching { java.io.File(app.filesDir, "alarm_sounds").deleteRecursively() }
        runCatching { java.io.File(app.filesDir, "last_crash.txt").delete() }
        for (name in listOf("autopilot_prefs", "autopilot_secrets", "fact_provider")) {
            app.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().apply()
        }
        // Settings are now cleared, so this only cancels the bedtime reminder.
        runCatching { Sleep.reschedule(app) }
    }
}

/** Optional update check against GitHub Releases (only active when UPDATE_REPO is set in local.properties). */
object Updates {
    fun newer(latest: String, current: String): Boolean {
        fun parts(v: String) = v.trim().trimStart('v', 'V').split(".").map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        val a = parts(latest); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Returns (version, url) when a newer release exists, null when up to date, failure on network errors. */
    suspend fun check(): Result<Pair<String, String>?> = withContext(Dispatchers.IO) {
        runCatching {
            if (BuildConfig.UPDATE_REPO.isBlank()) return@runCatching null
            val j = JSONObject(httpGet("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest"))
            val tag = j.getString("tag_name")
            if (newer(tag, BuildConfig.VERSION_NAME)) tag.trimStart('v', 'V') to j.getString("html_url") else null
        }
    }
}
