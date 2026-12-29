package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.flow.first
import java.util.Calendar

enum class BlockKind { EVENT, TASK, HABIT, WORKOUT, WIND_DOWN }

/** Times are minutes since midnight. */
data class PlanBlock(val startMin: Int, val endMin: Int, val title: String, val kind: BlockKind, val fixed: Boolean)

data class FlexItem(val title: String, val minutes: Int, val priority: Int = 0, val overdue: Boolean = false)

data class PlanInput(
    val nowMin: Int, val wakeMin: Int, val bedMin: Int, val windDownMin: Int = 30,
    val fixed: List<PlanBlock> = emptyList(), val tasks: List<FlexItem> = emptyList(), val habits: List<FlexItem> = emptyList()
)

data class DayPlan(val blocks: List<PlanBlock>, val unscheduled: List<String>)

/** Puts flexible tasks and habits into the free time between fixed blocks (events, timed items, workout). Pure and deterministic. */
object DayPlanner {
    private const val STEP = 15
    private const val GAP = 5

    fun roundUp(m: Int): Int = ((m + STEP - 1) / STEP) * STEP

    fun plan(i: PlanInput): DayPlan {
        val bed = if (i.bedMin <= i.wakeMin) i.bedMin + 1440 else i.bedMin
        val end = minOf(bed - i.windDownMin, 1440)
        val start = maxOf(roundUp(i.nowMin), i.wakeMin)
        val fixed = i.fixed.filter { it.endMin > i.nowMin }.sortedBy { it.startMin }
        var free: List<Pair<Int, Int>> = if (end > start) listOf(start to end) else emptyList()
        for (f in fixed) free = subtract(free, f.startMin, f.endMin)

        val blocks = fixed.toMutableList()
        val unscheduled = mutableListOf<String>()
        val order = i.tasks.sortedWith(compareByDescending<FlexItem> { it.priority }.thenByDescending { it.overdue }.thenBy { it.minutes }).map { it to BlockKind.TASK } +
            i.habits.sortedBy { it.minutes }.map { it to BlockKind.HABIT }
        for ((item, kind) in order) {
            val slot = free.firstOrNull { it.second - it.first >= item.minutes }
            if (slot == null) { unscheduled += item.title; continue }
            blocks += PlanBlock(slot.first, slot.first + item.minutes, item.title, kind, false)
            free = subtract(free, slot.first, slot.first + item.minutes + GAP)
        }
        if (bed - i.windDownMin < 1440) blocks += PlanBlock(bed - i.windDownMin, minOf(bed, 1440), "Wind down", BlockKind.WIND_DOWN, true)
        return DayPlan(blocks.sortedWith(compareBy({ it.startMin }, { it.endMin })), unscheduled)
    }

    private fun subtract(free: List<Pair<Int, Int>>, s: Int, e: Int): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        for ((a, b) in free) {
            if (e <= a || s >= b) { out += a to b; continue }
            if (s > a) out += a to s
            if (e < b) out += e to b
        }
        return out.filter { it.second > it.first }
    }

    private fun clock(m: Int): String = "%02d:%02d".format((m / 60) % 24, m % 60)

    /** Short spoken/written summary of what comes next. */
    fun summary(plan: DayPlan, limit: Int = 3): String {
        val next = plan.blocks.filter { it.kind != BlockKind.WIND_DOWN }.take(limit)
        if (next.isEmpty()) return "Nothing planned yet."
        return next.joinToString(", then ") { "${clock(it.startMin)} ${it.title}" } + "."
    }
}

data class DayPlanResult(val plan: DayPlan, val anytime: List<String>, val needsCalendar: Boolean)

/** Reads the real data (profile, calendar, tasks, habits) and feeds the planner. */
object DayPlanBuilder {
    private fun minuteOfDay(ms: Long, dayStart: Long): Int = ((ms - dayStart) / 60_000L).toInt().coerceIn(0, 1439)

    suspend fun build(context: Context): DayPlanResult {
        val app = context.applicationContext
        val pf = UserProfile.load(app)
        val now = Calendar.getInstance()
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val dayStart = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dayEnd = dayStart + 24L * 60 * 60 * 1000
        val sleepOn = Sleep.enabled(app)
        val wake = if (sleepOn) Sleep.wakeMin(app) else pf.wakeHour * 60 + pf.wakeMinute
        val bed = if (sleepOn) Sleep.bedMin(app) else pf.sleepHour * 60 + pf.sleepMinute
        val windDown = if (sleepOn) Sleep.windMin(app) else 30

        val fixed = mutableListOf<PlanBlock>()
        val tasks = mutableListOf<FlexItem>()
        val habits = mutableListOf<FlexItem>()
        val anytime = mutableListOf<String>()

        val hasCal = CalendarEvents.granted(app)
        if (hasCal) {
            CalendarEvents.today(app).filter { !it.allDay }.forEach {
                val s = minuteOfDay(it.begin, dayStart)
                val e = maxOf(s + 15, minuteOfDay(it.end, dayStart))
                fixed += PlanBlock(s, e, it.title, BlockKind.EVENT, true)
            }
        }

        val db = AppDatabase.get(app)
        db.todoDao().getAll().first().filter { !it.done && it.parentId == 0 }.forEach { t ->
            val at = t.reminderAt
            val prio = if (t.priority == 1) 2 else 0
            when {
                t.title.startsWith(PlanApplier.WORKOUT_PREFIX) -> {
                    if (at != null && at in dayStart until dayEnd) {
                        val s = minuteOfDay(at, dayStart)
                        fixed += PlanBlock(s, s + pf.sessionMin.coerceIn(20, 120), t.title.removePrefix(PlanApplier.WORKOUT_PREFIX).ifBlank { "Workout" }, BlockKind.WORKOUT, true)
                    }
                }
                at == null -> tasks += FlexItem(t.title, 30, prio)
                at < dayStart -> tasks += FlexItem(t.title, 30, prio, overdue = true)
                at < dayEnd -> {
                    val s = minuteOfDay(at, dayStart)
                    if (s >= nowMin) fixed += PlanBlock(s, s + 15, t.title, BlockKind.TASK, true)
                    else tasks += FlexItem(t.title, 30, prio, overdue = true)
                }
            }
        }

        val today = todayEpochDay()
        val doneIds = db.habitDao().logs().first().filter { it.day == today }.map { it.habitId }.toSet()
        db.habitDao().habits().first().filter { isScheduled(it.scheduleMask, today) && it.id !in doneIds }.forEach { h ->
            val rh = h.reminderHour
            val rm = h.reminderMinute
            if (rh != null && rm != null && rh * 60 + rm >= nowMin) {
                fixed += PlanBlock(rh * 60 + rm, rh * 60 + rm + 10, h.name, BlockKind.HABIT, true)
            } else {
                val minutes = Regex("""(\d+)\s*min""", RegexOption.IGNORE_CASE).find(h.name)?.groupValues?.get(1)?.toIntOrNull()
                if (minutes != null) habits += FlexItem(h.name, minutes.coerceIn(5, 90)) else anytime += h.name
            }
        }

        val plan = DayPlanner.plan(PlanInput(nowMin, wake, bed, windDown, fixed, tasks, habits))
        return DayPlanResult(plan, anytime, !hasCal)
    }
}
