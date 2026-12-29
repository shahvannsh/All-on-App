package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.json.JSONArray

data class StudyEntry(val at: Long, val minutes: Int, val subject: String)

/** Study minutes, kept in prefs (included in backups via the "study_" prefix). */
object StudyLog {
    private const val KEY = "study_log"
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun all(c: Context): List<StudyEntry> {
        val json = prefs(c).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { val o = arr.getJSONArray(it); StudyEntry(o.getLong(0), o.getInt(1), o.getString(2)) }
        }.getOrDefault(emptyList())
    }

    fun add(c: Context, minutes: Int, subject: String) {
        if (minutes <= 0) return
        val list = (all(c) + StudyEntry(System.currentTimeMillis(), minutes, subject.trim())).takeLast(2000)
        val arr = JSONArray()
        list.forEach { arr.put(JSONArray().put(it.at).put(it.minutes).put(it.subject)) }
        prefs(c).edit().putString(KEY, arr.toString()).apply()
    }

    fun minutesOn(list: List<StudyEntry>, epochDay: Long): Int = list.filter { epochOf(it.at) == epochDay }.sumOf { it.minutes }
    fun epochOf(millis: Long): Long = epochDayOf(millis)

    fun weekMinutes(list: List<StudyEntry>): Int {
        val today = todayEpochDay()
        return list.filter { epochOf(it.at) in (today - 6)..today }.sumOf { it.minutes }
    }

    fun streakDays(list: List<StudyEntry>): Int {
        val days = list.map { epochOf(it.at) }.toSet()
        val today = todayEpochDay()
        var d = if (today in days) today else today - 1
        var n = 0
        while (d in days) { n++; d-- }
        return n
    }

    fun recentSubjects(list: List<StudyEntry>): List<String> =
        list.reversed().map { it.subject }.filter { it.isNotBlank() }.distinct().take(8)
}

enum class FocusPhase { FOCUS, SHORT_BREAK, LONG_BREAK }

/** App-wide Pomodoro timer. Uses an end timestamp (like the rest timer) so it survives leaving the screen,
 * plus a scheduled notification for when a session ends in the background. */
object FocusTimer {
    const val NOTIF_ID = 999_997
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    val running = MutableStateFlow(false)
    val phase = MutableStateFlow(FocusPhase.FOCUS)
    val endAt = MutableStateFlow(0L)
    val remainingMs = MutableStateFlow(25 * 60_000L)
    val subject = MutableStateFlow("")
    private var cycles = 0

    /** (focus, short break, long break) minutes. */
    fun preset(c: Context): Triple<Int, Int, Int> =
        Triple(prefs(c).getInt("study_focus_min", 25), prefs(c).getInt("study_break_min", 5), prefs(c).getInt("study_long_min", 15))

    fun setPreset(c: Context, focus: Int, brk: Int, long: Int) {
        prefs(c).edit().putInt("study_focus_min", focus).putInt("study_break_min", brk).putInt("study_long_min", long).apply()
        if (!running.value) { phase.value = FocusPhase.FOCUS; remainingMs.value = focus * 60_000L }
    }

    fun lengthMs(c: Context, p: FocusPhase): Long {
        val (f, b, l) = preset(c)
        return (when (p) { FocusPhase.FOCUS -> f; FocusPhase.SHORT_BREAK -> b; FocusPhase.LONG_BREAK -> l }) * 60_000L
    }

    private fun notifyTitle(p: FocusPhase) = if (p == FocusPhase.FOCUS) "Focus session done. Take a break." else "Break over. Ready to focus?"

    fun start(c: Context, subj: String? = null, minutes: Int? = null) {
        val app = c.applicationContext
        if (subj != null && subj.isNotBlank()) subject.value = subj.trim()
        if (minutes != null && minutes > 0 && !running.value) { phase.value = FocusPhase.FOCUS; remainingMs.value = minutes * 60_000L }
        if (running.value) return
        endAt.value = System.currentTimeMillis() + remainingMs.value
        running.value = true
        TodoReminderScheduler.schedule(app, NOTIF_ID, notifyTitle(phase.value), endAt.value)
    }

    fun pause(c: Context) {
        if (!running.value) return
        remainingMs.value = (endAt.value - System.currentTimeMillis()).coerceAtLeast(1000L)
        running.value = false
        TodoReminderScheduler.cancel(c.applicationContext, NOTIF_ID, notifyTitle(phase.value))
    }

    fun reset(c: Context) {
        TodoReminderScheduler.cancel(c.applicationContext, NOTIF_ID, notifyTitle(phase.value))
        running.value = false
        phase.value = FocusPhase.FOCUS
        remainingMs.value = lengthMs(c, FocusPhase.FOCUS)
        cycles = 0
    }

    /** Called when the clock reaches zero (or the user skips). Records study time for finished focus sessions. */
    suspend fun complete(c: Context, skipped: Boolean = false) {
        val app = c.applicationContext
        val finished = phase.value
        TodoReminderScheduler.cancel(app, NOTIF_ID, notifyTitle(finished))
        running.value = false
        if (finished == FocusPhase.FOCUS && !skipped) {
            val minutes = (lengthMs(app, FocusPhase.FOCUS) / 60_000L).toInt()
            StudyLog.add(app, minutes, subject.value)
            bumpStudyHabit(app, minutes)
            cycles++
            Confetti.fire()
        }
        val next = when {
            finished != FocusPhase.FOCUS -> FocusPhase.FOCUS
            cycles > 0 && cycles % 4 == 0 -> FocusPhase.LONG_BREAK
            else -> FocusPhase.SHORT_BREAK
        }
        phase.value = next
        remainingMs.value = lengthMs(app, next)
    }

    /** Adds study minutes to the first habit that has a minute target and "study"/"revis" in its name. */
    private suspend fun bumpStudyHabit(app: Context, minutes: Int) {
        val db = AppDatabase.get(app)
        val habit = db.habitDao().habits().first().firstOrNull {
            it.targetAmount > 0 && it.unit == "min" && (it.name.contains("study", true) || it.name.contains("revis", true))
        } ?: return
        val now = HabitProgress.get(app, habit.id) + minutes
        HabitProgress.set(app, habit.id, now)
        if (now >= habit.targetAmount) db.habitDao().insertLog(HabitLog(habitId = habit.id, day = todayEpochDay()))
    }
}
