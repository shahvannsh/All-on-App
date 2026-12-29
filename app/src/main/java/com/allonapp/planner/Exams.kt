package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

data class Topic(val name: String, val done: Boolean)
data class Exam(val id: Long, val subject: String, val epochDay: Long, val topics: List<Topic>) {
    fun daysLeft(today: Long = todayEpochDay()): Long = epochDay - today
    val doneCount: Int get() = topics.count { it.done }
    val fraction: Float get() = if (topics.isEmpty()) 0f else doneCount.toFloat() / topics.size
    fun topicsPerDay(today: Long = todayEpochDay()): Int {
        val left = topics.size - doneCount
        return if (left <= 0) 0 else Math.ceil(left.toDouble() / maxOf(1L, daysLeft(today)).toDouble()).toInt()
    }
}

/** Exams and syllabus topics, kept in prefs (included in backups through the "study_" prefix). */
object Exams {
    private const val KEY = "study_exams"
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun all(c: Context): List<Exam> {
        val json = prefs(c).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val t = o.getJSONArray("t")
                Exam(o.getLong("id"), o.getString("s"), o.getLong("d"),
                    (0 until t.length()).map { j -> t.getJSONObject(j).let { Topic(it.getString("n"), it.getBoolean("x")) } })
            }
        }.getOrDefault(emptyList()).sortedBy { it.epochDay }
    }

    fun save(c: Context, list: List<Exam>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().put("id", e.id).put("s", e.subject).put("d", e.epochDay).put("t", JSONArray().also { ta ->
                e.topics.forEach { ta.put(JSONObject().put("n", it.name).put("x", it.done)) }
            }))
        }
        prefs(c).edit().putString(KEY, arr.toString()).apply()
    }

    fun add(c: Context, subject: String, epochDay: Long) {
        save(c, all(c) + Exam(System.currentTimeMillis(), subject.trim(), epochDay, emptyList()))
    }

    fun update(c: Context, exam: Exam) { save(c, all(c).map { if (it.id == exam.id) exam else it }) }
    fun delete(c: Context, id: Long) { save(c, all(c).filter { it.id != id }) }

    fun addTopics(c: Context, exam: Exam, raw: String) {
        val names = raw.split('\n', ',', ';').map { it.trim() }.filter { it.isNotEmpty() }.take(200)
        if (names.isEmpty()) return
        val existing = exam.topics.map { it.name.lowercase() }.toSet()
        update(c, exam.copy(topics = exam.topics + names.filter { it.lowercase() !in existing }.map { Topic(it, false) }))
    }

    fun upcoming(c: Context): List<Exam> = all(c).filter { it.daysLeft() >= 0 }
    fun next(c: Context): Exam? = upcoming(c).firstOrNull()
}

/** Exam-week mode: shorter workouts, a bedtime reminder and one "Revise" to-do per day for the nearest exam. */
object ExamMode {
    const val REVISE_PREFIX = "\uD83D\uDCDA Revise: "
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun enabled(c: Context): Boolean = prefs(c).getBoolean("study_exam_mode", false)

    suspend fun set(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("study_exam_mode", on).apply()
        if (on) { ensureBedtimeHabit(c); syncRevision(c) }
    }

    /** Keeps today's revise to-do in place (and removes stale ones) while exam-week mode is on. */
    suspend fun syncRevision(c: Context) {
        val app = c.applicationContext
        val dao = AppDatabase.get(app).todoDao()
        val start = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todos = dao.getAll().first()
        todos.filter { it.title.startsWith(REVISE_PREFIX) && !it.done && it.createdAt < start }.forEach { dao.delete(it) }
        if (!enabled(app)) return
        val exam = Exams.next(app) ?: return
        if (exam.daysLeft() > 14) return
        if (todos.any { it.title.startsWith(REVISE_PREFIX) && it.createdAt >= start }) return
        val pending = exam.topics.filter { !it.done }
        val n = exam.topicsPerDay().coerceAtLeast(1)
        val today = pending.take(n).joinToString(", ") { it.name }
        val title = REVISE_PREFIX + exam.subject + (if (today.isNotBlank()) " - $today" else " (revision)")
        dao.insert(Todo(title = title, priority = 1))
    }

    /** Makes sure a "Sleep on time" habit exists with a reminder 30 minutes before bedtime. */
    private suspend fun ensureBedtimeHabit(c: Context) {
        val app = c.applicationContext
        val db = AppDatabase.get(app)
        if (db.habitDao().habits().first().any { it.name.equals("Sleep on time", ignoreCase = true) }) return
        val pf = UserProfile.load(app)
        val m = (((pf.sleepHour * 60 + pf.sleepMinute) - 30) % 1440 + 1440) % 1440
        val id = db.habitDao().insertHabit(Habit(name = "Sleep on time", reminderHour = m / 60, reminderMinute = m % 60)).toInt()
        HabitReminderScheduler.schedule(app, id, "Sleep on time", m / 60, m % 60)
    }
}
