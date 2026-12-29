package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Locale

/** Reads CSV text (RFC 4180: quotes, doubled quotes, commas and line breaks inside quotes, CRLF, BOM). */
object CsvParser {
    fun parse(input: String): List<List<String>> {
        val text = input.removePrefix("\uFEFF")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        fun endField() { row.add(sb.toString()); sb.setLength(0) }
        fun endRow() {
            endField()
            if (row.any { it.isNotBlank() }) rows.add(row)
            row = mutableListOf()
        }
        while (i < text.length) {
            val c = text[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { sb.append('"'); i++ } else inQuotes = false
                } else sb.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                ',' -> endField()
                '\r' -> { endRow(); if (i + 1 < text.length && text[i + 1] == '\n') i++ }
                '\n' -> endRow()
                else -> sb.append(c)
            }
            i++
        }
        if (sb.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}

data class ImportedTask(
    val title: String, val project: String, val done: Boolean, val dueMs: Long?, val high: Boolean,
    val repeat: Int, val createdMs: Long?, val doneMs: Long?, val parentTitle: String
)

data class CsvMapping(
    val tasks: List<ImportedTask>, val skippedNoTitle: Int, val badDates: Int, val tooMany: Boolean, val missingTitleColumn: Boolean
)

/** Turns parsed rows into tasks. Untrusted input: sizes are capped, control characters removed, nothing is executed. */
object TaskCsv {
    const val MAX_ROWS = 5000
    const val MAX_TITLE = 200

    private val DONE = setOf("done", "completed", "complete", "yes", "true", "x", "1")
    private val HIGH = setOf("high", "urgent", "!", "1", "2")

    /** Export adds a leading apostrophe to cells that start with = + - @ so spreadsheets do not run them; take it off again. */
    fun unguard(s: String): String = if (s.length >= 2 && s[0] == '\'' && s[1] in "=+-@\t") s.substring(1) else s

    fun clean(s: String, max: Int = MAX_TITLE): String =
        unguard(s.map { if (it.code < 32 || it.code == 127) ' ' else it }.joinToString("")).trim().replace(Regex("\\s+"), " ").take(max)

    fun cleanProject(s: String): String =
        s.trim().removePrefix("#").lowercase().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(20)

    fun parseDate(s: String): Long? {
        val t = s.trim()
        if (t.isEmpty()) return null
        for (p in listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd")) {
            val f = SimpleDateFormat(p, Locale.US).apply { isLenient = false }
            val d = runCatching { f.parse(t) }.getOrNull()
            if (d != null && f.format(d) == (if (p.length > 10) t else t)) return d.time
        }
        return null
    }

    fun map(rows: List<List<String>>): CsvMapping {
        if (rows.isEmpty()) return CsvMapping(emptyList(), 0, 0, false, true)
        val header = rows[0].map { it.trim().lowercase() }
        fun col(vararg names: String) = header.indexOfFirst { it in names }
        val cTitle = col("title", "task", "name")
        if (cTitle < 0) return CsvMapping(emptyList(), 0, 0, false, true)
        val cProject = col("project"); val cStatus = col("status"); val cDue = col("due"); val cPrio = col("priority")
        val cRepeat = col("repeat"); val cCreated = col("created"); val cDoneAt = col("completed"); val cParent = col("subtask_of")
        fun cell(r: List<String>, i: Int) = if (i >= 0 && i < r.size) r[i] else ""

        val data = rows.drop(1)
        val tooMany = data.size > MAX_ROWS
        var skipped = 0
        var bad = 0
        val out = mutableListOf<ImportedTask>()
        for (r in data.take(MAX_ROWS)) {
            val title = clean(cell(r, cTitle))
            if (title.isEmpty()) { skipped++; continue }
            fun date(i: Int): Long? {
                val raw = cell(r, i)
                val d = parseDate(raw)
                if (d == null && raw.isNotBlank()) bad++
                return d
            }
            val due = date(cDue)
            val repeatText = cell(r, cRepeat).trim().lowercase()
            val repeat = when (repeatText) { "daily", "1" -> 1; "weekly", "2" -> 2; else -> 0 }
            out += ImportedTask(
                title = title,
                project = cleanProject(cell(r, cProject)),
                done = cell(r, cStatus).trim().lowercase() in DONE,
                dueMs = due,
                high = cell(r, cPrio).trim().lowercase() in HIGH,
                repeat = if (due != null) repeat else 0,
                createdMs = date(cCreated),
                doneMs = date(cDoneAt),
                parentTitle = clean(cell(r, cParent))
            )
        }
        return CsvMapping(out, skipped, bad, tooMany, false)
    }
}

/** Writes the imported tasks into the database, skipping ones that already exist. */
object TaskCsvImport {
    const val MAX_BYTES = 2_000_000

    data class Result(val added: Int, val duplicates: Int, val skippedNoTitle: Int, val badDates: Int, val tooMany: Boolean, val error: String?) {
        fun message(): String {
            if (error != null) return error
            val parts = mutableListOf("Imported $added task${if (added == 1) "" else "s"}")
            if (duplicates > 0) parts += "$duplicates already existed"
            if (skippedNoTitle > 0) parts += "$skippedNoTitle rows without a title skipped"
            if (badDates > 0) parts += "$badDates dates could not be read"
            if (tooMany) parts += "only the first ${TaskCsv.MAX_ROWS} rows were used"
            return parts.joinToString(", ")
        }
    }

    /** Reads at most MAX_BYTES; returns null if the file is bigger (a file this size is not a task list). */
    fun readCapped(input: java.io.InputStream): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_BYTES) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun key(title: String, due: Long?) = title.lowercase() + "|" + (due ?: 0L)

    suspend fun import(context: Context, text: String): Result {
        val app = context.applicationContext
        val m = TaskCsv.map(CsvParser.parse(text))
        if (m.missingTitleColumn) return Result(0, 0, 0, 0, false, "This file has no \"title\" column. Use a file exported from this app, or add a header row with title.")
        val dao = AppDatabase.get(app).todoDao()
        val existing = dao.getAll().first()
        val seen = existing.map { key(it.title, it.reminderAt) }.toMutableSet()
        val idByTitle = existing.filter { it.parentId == 0 }.associate { it.title.lowercase() to it.id }.toMutableMap()
        val now = System.currentTimeMillis()
        var added = 0
        var dup = 0

        suspend fun insert(t: ImportedTask, parentId: Int) {
            val id = dao.insert(
                Todo(
                    title = t.title, done = t.done, createdAt = t.createdMs ?: now, reminderAt = t.dueMs, priority = if (t.high) 1 else 0,
                    repeatMode = t.repeat, parentId = parentId, project = t.project,
                    doneAt = if (t.done) (t.doneMs ?: t.dueMs ?: now) else 0L
                )
            ).toInt()
            if (parentId == 0) idByTitle[t.title.lowercase()] = id
            if (!t.done && t.dueMs != null && t.dueMs > now) TodoReminderScheduler.schedule(app, id, t.title, t.dueMs)
            added++
        }

        val (subs, tops) = m.tasks.partition { it.parentTitle.isNotEmpty() }
        for (t in tops) { if (!seen.add(key(t.title, t.dueMs))) dup++ else insert(t, 0) }
        for (t in subs) {
            if (!seen.add(key(t.title, t.dueMs))) { dup++; continue }
            insert(t, idByTitle[t.parentTitle.lowercase()] ?: 0)
        }
        return Result(added, dup, m.skippedNoTitle, m.badDates, m.tooMany, null)
    }
}
