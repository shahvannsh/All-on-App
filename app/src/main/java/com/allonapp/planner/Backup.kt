package com.allonapp.planner

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

object Backup {
    private const val PREFS = "autopilot_prefs"
    private const val MAX_BYTES = 25_000_000
    private val ALLOWED_PREFIXES = listOf(
        "pf_", "plan_json", "setup_done", "body_weight_kg", "weekly_workout_goal", "rest_seconds",
        "speak_replies", "weight_log", "freeze_", "bonus_freezes", "moved_", "water_", "protein_", "routines_json", "study_", "gam_", "theme_mode", "fact_provider", "nvidia_model"
    )
    private fun allowed(key: String) = ALLOWED_PREFIXES.any { key.startsWith(it) }

    /** Reads a backup file, refusing anything unreasonably large. */
    fun readLimited(stream: java.io.InputStream): String {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = stream.read(buf)
            if (n < 0) break
            total += n
            require(total <= MAX_BYTES) { "Backup file is too large" }
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    suspend fun export(context: Context): String {
        val app = context.applicationContext
        val db = AppDatabase.get(app)
        val root = JSONObject().put("v", 1)
        root.put("todos", JSONArray().also { a ->
            db.todoDao().getAll().first().forEach {
                a.put(JSONObject().put("t", it.title).put("d", it.done).put("c", it.createdAt).put("r", it.reminderAt ?: JSONObject.NULL).put("p", it.priority).put("rm", it.repeatMode).put("id", it.id).put("pid", it.parentId).put("pj", it.project).put("da", it.doneAt))
            }
        })
        root.put("habits", JSONArray().also { a ->
            db.habitDao().habits().first().forEach {
                a.put(JSONObject().put("id", it.id).put("n", it.name).put("c", it.createdAt)
                    .put("h", it.reminderHour ?: JSONObject.NULL).put("m", it.reminderMinute ?: JSONObject.NULL).put("sm", it.scheduleMask).put("ta", it.targetAmount).put("u", it.unit))
            }
        })
        root.put("logs", JSONArray().also { a ->
            db.habitDao().logs().first().forEach { a.put(JSONObject().put("h", it.habitId).put("d", it.day)) }
        })
        root.put("workouts", JSONArray().also { a ->
            db.workoutDao().getAll().first().forEach {
                a.put(JSONObject().put("e", it.exercise).put("s", it.sets).put("r", it.reps).put("w", it.weightKg).put("c", it.createdAt).put("dm", it.durationMin).put("dk", it.distanceKm).put("nt", it.note))
            }
        })
        root.put("alarms", JSONArray().also { a ->
            db.reverseAlarmDao().getAll().first().forEach {
                a.put(JSONObject().put("label", it.label).put("on", it.enabled).put("city", it.cityName).put("lat", it.lat).put("lon", it.lon)
                    .put("h", it.wakeHour).put("m", it.wakeMinute).put("early", it.earlyShiftMinutes).put("rain", it.rainThresholdPercent)
                    .put("math", it.requireMathDismiss))
            }
        })
        val prefs = JSONObject()
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.forEach { (k, v) ->
            if (!allowed(k)) return@forEach
            when (v) {
                is String -> prefs.put(k, JSONObject().put("t", "s").put("v", v))
                is Int -> prefs.put(k, JSONObject().put("t", "i").put("v", v))
                is Float -> prefs.put(k, JSONObject().put("t", "f").put("v", v.toDouble()))
                is Boolean -> prefs.put(k, JSONObject().put("t", "b").put("v", v))
                is Set<*> -> prefs.put(k, JSONObject().put("t", "set").put("v", JSONArray(v.map { it.toString() })))
            }
        }
        root.put("prefs", prefs)
        // Leave room for encryption, so every backup made can also be restored.
        return root.toString().also {
            check(it.toByteArray().size <= MAX_BYTES / 2) { "Data is too large to back up" }
        }
    }

    /** Replaces todos, habits, workouts and profile with the backup's contents. */
    suspend fun import(context: Context, json: String): Result<String> = runCatching {
        val app = context.applicationContext
        val root = JSONObject(json)
        require(root.optInt("v", 0) == 1) { "Not an All on App backup file" }
        val db = AppDatabase.get(app)

        // Read everything first: a damaged file must fail before any existing data is touched.
        val todos = root.getJSONArray("todos")
        val habits = root.getJSONArray("habits")
        val logs = root.getJSONArray("logs")
        val ws = root.getJSONArray("workouts")
        val prefs = root.optJSONObject("prefs")
        var editor: android.content.SharedPreferences.Editor? = null
        if (prefs != null) {
            val ed = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            prefs.keys().forEach { k ->
                if (!allowed(k)) return@forEach
                val e = prefs.getJSONObject(k)
                when (e.getString("t")) {
                    "s" -> ed.putString(k, e.getString("v"))
                    "i" -> ed.putInt(k, e.getInt("v"))
                    "f" -> ed.putFloat(k, e.getDouble("v").toFloat())
                    "b" -> ed.putBoolean(k, e.getBoolean("v"))
                    "set" -> {
                        val arr = e.getJSONArray("v")
                        ed.putStringSet(k, (0 until arr.length()).map { arr.getString(it) }.toSet())
                    }
                }
            }
            editor = ed
        }
        val alarms = root.optJSONArray("alarms")?.let { a ->
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                ReverseAlarm(
                    label = o.getString("label"), enabled = o.getBoolean("on"), cityName = o.optString("city", ""),
                    lat = o.optDouble("lat", 0.0), lon = o.optDouble("lon", 0.0),
                    wakeHour = o.getInt("h").coerceIn(0, 23), wakeMinute = o.getInt("m").coerceIn(0, 59),
                    earlyShiftMinutes = o.optInt("early", 30), rainThresholdPercent = o.optInt("rain", 50),
                    requireMathDismiss = o.optBoolean("math", false)
                )
            }
        }
        val oldAlarms = db.reverseAlarmDao().getAll().first()
        val oldTodos = db.todoDao().getAll().first()
        val oldHabits = db.habitDao().habits().first()
        val reminders = mutableListOf<() -> Unit>()
        // A bad row throws inside the transaction, which rolls the clear back.
        db.withTransaction {
            db.todoDao().clear(); db.habitDao().clearHabits(); db.habitDao().clearLogs(); db.workoutDao().clear()

            // Older backups have no alarms: keep the current ones then.
            if (alarms != null) {
                oldAlarms.forEach { db.reverseAlarmDao().delete(it) }
                alarms.forEach { alarm ->
                    val id = db.reverseAlarmDao().insert(alarm).toInt()
                    if (alarm.enabled) reminders.add { AlarmScheduler.scheduleAt(app, alarm.copy(id = id), alarm.wakeHour, alarm.wakeMinute) }
                }
            }

            val now = System.currentTimeMillis()
            val todoIdMap = HashMap<Int, Int>()
            for (pass in 0..1) {                       // pass 0: top-level tasks, pass 1: subtasks (need their parent's new id)
                for (i in 0 until todos.length()) {
                    val o = todos.getJSONObject(i)
                    val pid = o.optInt("pid", 0)
                    if ((pass == 0) != (pid == 0)) continue
                    val r = if (o.isNull("r")) null else o.getLong("r")
                    val t = Todo(
                        title = o.getString("t"), done = o.getBoolean("d"), createdAt = o.getLong("c"), reminderAt = r,
                        priority = o.optInt("p", 0), repeatMode = o.optInt("rm", 0), parentId = todoIdMap[pid] ?: 0, project = o.optString("pj", ""), doneAt = o.optLong("da", 0L)
                    )
                    val id = db.todoDao().insert(t).toInt()
                    if (o.has("id")) todoIdMap[o.getInt("id")] = id
                    if (r != null && !t.done && r > now) reminders.add { TodoReminderScheduler.schedule(app, id, t.title, r) }
                }
            }

            val idMap = HashMap<Int, Int>()
            for (i in 0 until habits.length()) {
                val o = habits.getJSONObject(i)
                val h = if (o.isNull("h")) null else o.getInt("h")
                val m = if (o.isNull("m")) null else o.getInt("m")
                val newId = db.habitDao().insertHabit(Habit(name = o.getString("n"), createdAt = o.getLong("c"), reminderHour = h, reminderMinute = m, scheduleMask = o.optInt("sm", 127), targetAmount = o.optInt("ta", 0), unit = o.optString("u", ""))).toInt()
                idMap[o.getInt("id")] = newId
                val name = o.getString("n")
                if (h != null && m != null) reminders.add { HabitReminderScheduler.schedule(app, newId, name, h, m) }
            }
            for (i in 0 until logs.length()) {
                val o = logs.getJSONObject(i)
                val hid = idMap[o.getInt("h")] ?: continue
                db.habitDao().insertLog(HabitLog(habitId = hid, day = o.getLong("d")))
            }
            for (i in 0 until ws.length()) {
                val o = ws.getJSONObject(i)
                db.workoutDao().insert(WorkoutEntry(exercise = o.getString("e"), sets = o.getInt("s"), reps = o.getInt("r"), weightKg = o.getDouble("w"), createdAt = o.getLong("c"), durationMin = o.optInt("dm", 0), distanceKm = o.optDouble("dk", 0.0), note = o.optString("nt", "")))
            }
        }
        if (alarms != null) oldAlarms.forEach { AlarmScheduler.cancel(app, it) }
        oldTodos.forEach { if (it.reminderAt != null) TodoReminderScheduler.cancel(app, it.id, it.title) }
        oldHabits.forEach { if (it.reminderHour != null) HabitReminderScheduler.cancel(app, it.id, it.name) }
        reminders.forEach { it() }
        editor?.apply()
        DailyBriefScheduler.scheduleFromProfile(app)
        "Restored ${todos.length()} tasks, ${habits.length()} habits, ${ws.length()} workouts"
    }
}
