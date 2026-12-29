package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

/** Plain CSV export of tasks and habit check-ins, for spreadsheets. */
object Csv {
    /** Quotes when needed and defuses spreadsheet formulas (cells starting with = + - @). */
    fun cell(raw: String): String {
        var v = raw.replace("\r", " ").replace("\n", " ")
        if (v.isNotEmpty() && v[0] in "=+-@\t") v = "'$v"
        return if (v.any { it == ',' || it == '"' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    fun row(vararg cells: String): String = cells.joinToString(",") { cell(it) }

    suspend fun tasks(context: Context): String {
        val all = AppDatabase.get(context.applicationContext).todoDao().getAll().first()
        val titles = all.associate { it.id to it.title }
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        fun ts(t: Long?) = if (t == null || t <= 0L) "" else fmt.format(Date(t))
        val sb = StringBuilder(row("title", "project", "status", "due", "priority", "repeat", "created", "completed", "subtask_of")).append("\r\n")
        all.sortedBy { it.createdAt }.forEach {
            sb.append(
                row(
                    it.title, it.project, if (it.done) "done" else "open", ts(it.reminderAt),
                    if (it.priority == 1) "high" else "normal",
                    when (it.repeatMode) { 1 -> "daily"; 2 -> "weekly"; else -> "" },
                    ts(it.createdAt), ts(it.doneAt), if (it.parentId != 0) titles[it.parentId].orEmpty() else ""
                )
            ).append("\r\n")
        }
        return sb.toString()
    }

    suspend fun habits(context: Context): String {
        val db = AppDatabase.get(context.applicationContext)
        val names = db.habitDao().habits().first().associate { it.id to it.name }
        val sb = StringBuilder(row("habit", "date")).append("\r\n")
        db.habitDao().logs().first().filter { it.habitId in names }.sortedBy { it.day }.forEach {
            sb.append(row(names[it.habitId].orEmpty(), LocalDate.ofEpochDay(it.day).toString())).append("\r\n")
        }
        return sb.toString()
    }
}
