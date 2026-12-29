package com.allonapp.planner

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class ClassSlot(val id: Long, val subject: String, val dow: Int, val startMin: Int, val endMin: Int, val room: String)
data class AttendanceRecord(val subject: String, val epochDay: Long, val present: Boolean)
data class SubjectAttendance(val subject: String, val attended: Int, val total: Int) {
    val pct: Int get() = if (total == 0) 100 else (attended * 100) / total
}

fun fmtMin(m: Int) = "%02d:%02d".format(m / 60, m % 60)

/** Class timetable + attendance, kept in prefs (included in backups via the "study_" prefix). Class reminders repeat weekly. */
object Timetable {
    private const val CLASSES = "study_timetable"
    private const val ATTEND = "study_attendance"
    private const val TARGET = "study_att_target"
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun classes(c: Context): List<ClassSlot> {
        val json = prefs(c).getString(CLASSES, null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(json)
            (0 until a.length()).map { val o = a.getJSONObject(it); ClassSlot(o.getLong("i"), o.getString("s"), o.getInt("d"), o.getInt("a"), o.getInt("b"), o.optString("r")) }
        }.getOrDefault(emptyList())
    }

    private fun saveClasses(c: Context, list: List<ClassSlot>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("i", it.id).put("s", it.subject).put("d", it.dow).put("a", it.startMin).put("b", it.endMin).put("r", it.room)) }
        prefs(c).edit().putString(CLASSES, a.toString()).apply()
    }

    fun classesOn(c: Context, dow: Int): List<ClassSlot> = classes(c).filter { it.dow == dow }.sortedBy { it.startMin }

    fun add(c: Context, subject: String, dows: Set<Int>, startMin: Int, endMin: Int, room: String) {
        var id = System.currentTimeMillis()
        val added = dows.sorted().map { ClassSlot(id++, subject.trim().take(40), it, startMin, maxOf(endMin, startMin + 5), room.trim().take(30)) }
        saveClasses(c, classes(c) + added)
        added.forEach { schedule(c, it) }
    }

    fun delete(c: Context, id: Long) {
        classes(c).firstOrNull { it.id == id }?.let { cancel(c, it) }
        saveClasses(c, classes(c).filter { it.id != id })
    }

    // ---- attendance ----
    fun attendance(c: Context): List<AttendanceRecord> {
        val json = prefs(c).getString(ATTEND, null) ?: return emptyList()
        return runCatching {
            val a = JSONArray(json)
            (0 until a.length()).map { val o = a.getJSONObject(it); AttendanceRecord(o.getString("s"), o.getLong("d"), o.getBoolean("p")) }
        }.getOrDefault(emptyList())
    }

    fun mark(c: Context, subject: String, epochDay: Long, present: Boolean) {
        val list = attendance(c).filterNot { it.subject.equals(subject, true) && it.epochDay == epochDay } + AttendanceRecord(subject, epochDay, present)
        val a = JSONArray()
        list.takeLast(3000).forEach { a.put(JSONObject().put("s", it.subject).put("d", it.epochDay).put("p", it.present)) }
        prefs(c).edit().putString(ATTEND, a.toString()).apply()
    }

    fun statusOn(list: List<AttendanceRecord>, subject: String, epochDay: Long): Boolean? =
        list.firstOrNull { it.subject.equals(subject, true) && it.epochDay == epochDay }?.present

    fun summary(c: Context): List<SubjectAttendance> =
        attendance(c).groupBy { it.subject.lowercase() }.map { (_, l) ->
            SubjectAttendance(l.first().subject, l.count { it.present }, l.size)
        }.sortedBy { it.subject }

    fun target(c: Context): Int = prefs(c).getInt(TARGET, 75)
    fun setTarget(c: Context, pct: Int) { prefs(c).edit().putInt(TARGET, pct.coerceIn(50, 95)).apply() }

    /** Classes you can still miss while staying at or above the target (0 if already below). */
    fun canSkip(att: SubjectAttendance, targetPct: Int): Int {
        val t = targetPct / 100.0
        return Math.floor(att.attended / t - att.total).toInt().coerceAtLeast(0)
    }

    /** Classes in a row you must attend to get back to the target. */
    fun mustAttend(att: SubjectAttendance, targetPct: Int): Int {
        val t = targetPct / 100.0
        if (att.attended.toDouble() / maxOf(1, att.total) >= t) return 0
        return Math.ceil((t * att.total - att.attended) / (1 - t)).toInt()
    }

    // ---- reminders: one repeating weekly alarm per class, 15 minutes before ----
    private fun reminderId(slot: ClassSlot) = 800_000 + (slot.id % 90_000).toInt()
    private fun reminderTitle(slot: ClassSlot) = "Class in 15 min: ${slot.subject}" + if (slot.room.isNotBlank()) " (${slot.room})" else ""

    private fun pi(c: Context, slot: ClassSlot): PendingIntent = PendingIntent.getBroadcast(
        c, reminderId(slot),
        Intent(c, ClassReminderReceiver::class.java).putExtra("id", reminderId(slot)).putExtra("title", reminderTitle(slot)),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun nextTrigger(slot: ClassSlot): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, slot.dow)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, maxOf(0, slot.startMin - 15))
        }
        while (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 7)
        return cal.timeInMillis
    }

    fun schedule(c: Context, slot: ClassSlot) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setRepeating(AlarmManager.RTC_WAKEUP, nextTrigger(slot), 7 * AlarmManager.INTERVAL_DAY, pi(c, slot))
    }

    fun cancel(c: Context, slot: ClassSlot) {
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c, slot))
    }

    fun rescheduleAll(c: Context) { classes(c).forEach { schedule(c, it) } }
}

class ClassReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("id", 0)
        val title = intent.getStringExtra("title") ?: "Class soon"
        val channelId = "autopilot_class_reminders"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(channelId, "Class reminders", NotificationManager.IMPORTANCE_HIGH))
        }
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("route", "timetable"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle(title)
            .setContentText("Tap to mark attendance afterwards")
            .setContentIntent(open)
            .setAutoCancel(true)
        nm.notify(8000 + id % 1000, Privacy.apply(context, builder, channelId, android.R.drawable.ic_menu_agenda, "Class reminder").build())
    }
}
