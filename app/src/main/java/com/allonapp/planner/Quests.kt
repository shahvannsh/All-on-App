package com.allonapp.planner

import android.content.Context

enum class QuestType { TASKS, HABITS, WORKOUT, FOCUS }

data class QuestDef(val id: String, val type: QuestType, val target: Int, val label: String, val xp: Int)

/** What the user has done today. */
data class QuestStats(val tasks: Int, val habits: Int, val workouts: Int, val focusMin: Int)

data class QuestLine(val def: QuestDef, val done: Int, val claimed: Boolean) {
    val complete: Boolean get() = done >= def.target
    val shown: Int get() = minOf(done, def.target)
}

/** Three small goals per day. Pure logic: the same day always gives the same quests. */
object Quests {
    const val ALL_BONUS = 25

    private val easy = mapOf(
        QuestType.TASKS to QuestDef("t2", QuestType.TASKS, 2, "Finish 2 tasks", 10),
        QuestType.HABITS to QuestDef("h2", QuestType.HABITS, 2, "Check off 2 habits", 10),
        QuestType.WORKOUT to QuestDef("w1", QuestType.WORKOUT, 1, "Log a workout", 20),
        QuestType.FOCUS to QuestDef("f25", QuestType.FOCUS, 25, "Focus or study for 25 minutes", 15)
    )
    private val hard = mapOf(
        QuestType.TASKS to QuestDef("t4", QuestType.TASKS, 4, "Finish 4 tasks", 20),
        QuestType.HABITS to QuestDef("h4", QuestType.HABITS, 4, "Check off 4 habits", 20),
        QuestType.WORKOUT to QuestDef("w1", QuestType.WORKOUT, 1, "Log a workout", 20),
        QuestType.FOCUS to QuestDef("f50", QuestType.FOCUS, 50, "Focus or study for 50 minutes", 25)
    )

    fun pick(epochDay: Long, goal: String): List<QuestDef> {
        val order = listOf(QuestType.TASKS, QuestType.HABITS, QuestType.FOCUS, QuestType.WORKOUT)
        val start = Math.floorMod(epochDay, 4L).toInt()
        val rotated = (0 until 4).map { order[(start + it) % 4] }
        var types = rotated.take(3)
        val fitnessGoal = goal in setOf("muscle", "strength", "fat_loss", "endurance")
        if (fitnessGoal && QuestType.WORKOUT !in types) types = types.take(2) + QuestType.WORKOUT
        val harder = Math.floorMod(epochDay / 4, 2L) == 1L
        return types.map { (if (harder) hard else easy).getValue(it) }
    }

    fun progress(def: QuestDef, s: QuestStats): Int = when (def.type) {
        QuestType.TASKS -> s.tasks
        QuestType.HABITS -> s.habits
        QuestType.WORKOUT -> s.workouts
        QuestType.FOCUS -> s.focusMin
    }

    fun lines(defs: List<QuestDef>, s: QuestStats, claimedMask: Int): List<QuestLine> =
        defs.mapIndexed { i, d -> QuestLine(d, progress(d, s), (claimedMask shr i) and 1 == 1) }

    /** Stored as "epochDay:mask"; a different day means nothing is claimed yet. */
    fun parseMask(stored: String?, epochDay: Long): Int {
        val parts = (stored ?: return 0).split(":")
        if (parts.size != 2 || parts[0].toLongOrNull() != epochDay) return 0
        return parts[1].toIntOrNull() ?: 0
    }

    fun encodeMask(epochDay: Long, mask: Int): String = "$epochDay:$mask"

    /** XP for claiming quest [index]: its own reward, plus the bonus when it is the last of the three. */
    fun payout(lines: List<QuestLine>, index: Int): Int {
        val l = lines.getOrNull(index) ?: return 0
        if (l.claimed || !l.complete) return 0
        val othersClaimed = lines.filterIndexed { i, x -> i != index && x.claimed }.size
        return l.def.xp + if (othersClaimed == lines.size - 1) ALL_BONUS else 0
    }
}

/** Reads today's real activity and keeps the claimed state. */
object QuestsStore {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun stats(app: Context, today: Long, todos: List<Todo>, logs: List<HabitLog>, workouts: List<WorkoutEntry>): QuestStats {
        val tasks = todos.count { it.done && it.doneAt > 0 && it.parentId == 0 && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && epochDayOf(it.doneAt) == today }
        val habits = logs.filter { it.day == today }.map { it.habitId }.distinct().size
        val work = workouts.count { epochDayOf(it.createdAt) == today }
        return QuestStats(tasks, habits, work, StudyLog.minutesOn(StudyLog.all(app), today))
    }

    fun mask(c: Context, today: Long): Int = Quests.parseMask(prefs(c).getString("quest_claimed", null), today)

    /** Gives the XP once and remembers it. Returns the XP gained (0 if not claimable). */
    fun claim(c: Context, today: Long, lines: List<QuestLine>, index: Int): Int {
        val xp = Quests.payout(lines, index)
        if (xp <= 0) return 0
        val p = prefs(c)
        val newMask = mask(c, today) or (1 shl index)
        p.edit().putString("quest_claimed", Quests.encodeMask(today, newMask)).putInt("gam_total", p.getInt("gam_total", 0) + xp).apply()
        return xp
    }
}
