package com.allonapp.planner

import android.content.Context
import kotlinx.coroutines.flow.first

data class Badge(val id: String, val emoji: String, val title: String, val hint: String, val unlocked: Boolean)

data class XpState(
    val xp: Int,
    val level: Int,
    val xpInLevel: Int,
    val levelSpan: Int,
    val title: String,
    val badges: List<Badge>,
    val newBadges: List<Badge>,
    val bestStreak: Int
)

/**
 * XP, levels and badges are derived from your real data (tasks done, habit check-ins, workouts, study time, exam topics).
 * The total only ever goes up: each refresh adds the positive change since the last refresh, so deleting old items never costs XP.
 */
object Gamification {
    private fun prefs(c: Context) = c.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)

    fun levelFor(xp: Int): Int {
        var n = 0
        while (50 * (n + 1) * (n + 2) <= xp) n++
        return n + 1
    }

    /** Called when the user closes the level-up celebration. */
    fun markCelebrated(context: Context, level: Int) {
        prefs(context.applicationContext).edit().putInt("gam_celebrated", level).apply()
    }

    fun focusArea(context: Context): String = prefs(context.applicationContext).getString("gam_focus", "") ?: ""

    suspend fun refresh(context: Context): XpState {
        val app = context.applicationContext
        val db = AppDatabase.get(app)
        val p = prefs(app)
        val today = todayEpochDay()

        val todos = db.todoDao().getAll().first()
        val tasksDone = todos.count { it.done && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && it.parentId == 0 }
        val habits = db.habitDao().habits().first()
        val logs = db.habitDao().logs().first()
        val workouts = db.workoutDao().getAll().first()
        val workoutDays = workouts.map { epochDayOf(it.createdAt) }.distinct()
        val study = StudyLog.all(app)
        val studyMin = study.sumOf { it.minutes }
        val exams = Exams.all(app)
        val topicsDone = exams.sumOf { it.doneCount }

        val computed = tasksDone * 10 + logs.size * 8 + workoutDays.size * 30 + workouts.size * 5 + (studyMin * 0.8).toInt() + topicsDone * 10 + Flash.totalReviews(app)
        val last = p.getInt("gam_last", 0)
        val total = p.getInt("gam_total", 0) + maxOf(0, computed - last)
        p.edit().putInt("gam_total", total).putInt("gam_last", maxOf(last, computed)).apply()

        var best = 0
        for (h in habits) {
            val days = logs.filter { it.habitId == h.id }.map { it.day }.toSet()
            best = maxOf(best, currentStreakScheduled(days, today, h.scheduleMask))
        }
        val workoutsThisWeek = workoutDays.count { it in (today - 6)..today }
        val waterTarget = (computeTargets(UserProfile.load(app)).waterL * 1000).toInt()

        val stored = p.getStringSet("gam_badges", emptySet()) ?: emptySet()
        fun b(id: String, emoji: String, title: String, hint: String, cond: Boolean) = Badge(id, emoji, title, hint, cond || id in stored)
        val badges = listOf(
            b("first", "\uD83C\uDF31", "First step", "Complete a task", tasksDone >= 1),
            b("streak7", "\uD83D\uDD25", "Week streak", "Keep a habit going for 7 days", best >= 7),
            b("streak30", "\uD83C\uDF0B", "Month streak", "Keep a habit going for 30 days", best >= 30),
            b("ironweek", "\uD83C\uDFCB", "Iron week", "Train on 3 days in one week", workoutsThisWeek >= 3),
            b("regular", "\uD83D\uDCAA", "Gym regular", "Log 10 workout entries", workouts.size >= 10),
            b("hydrated", "\uD83D\uDCA7", "Hydrated", "Reach your water goal", IntakeLog.water(app) >= waterTarget && waterTarget > 0),
            b("focus10", "\u23F1", "Deep focus", "Finish 10 focus sessions", study.size >= 10),
            b("scholar", "\uD83C\uDF93", "Scholar", "Study for 10 hours in total", studyMin >= 600),
            b("examready", "\uD83D\uDCDD", "Exam ready", "Finish every topic of an exam", exams.any { it.topics.isNotEmpty() && it.topics.all { t -> t.done } }),
            b("cards100", "\uD83C\uDCCF", "Card shark", "Review 100 flashcards", Flash.totalReviews(app) >= 100),
            b("lvl5", "\uD83C\uDFC6", "Level 5", "Reach level 5", levelFor(total) >= 5)
        )
        val newOnes = badges.filter { it.unlocked && it.id !in stored }
        if (newOnes.isNotEmpty()) p.edit().putStringSet("gam_badges", stored + newOnes.map { it.id }).apply()

        val level = levelFor(total)
        val base = 50 * (level - 1) * level
        val stats = PersonalStats(workoutDays.size, workouts.size, tasksDone, studyMin, logs.size, best, Flash.totalReviews(app))
        val focus = LevelRewards.focus(stats)
        val profile = UserProfile.load(app)
        val celebrated = p.getInt("gam_celebrated", -1)
        val granted = p.getInt("gam_perks", -1)
        if (celebrated < 0 || granted < 0) {
            // first run of this feature: no backlog of celebrations for existing users
            p.edit().putInt("gam_celebrated", level).putInt("gam_perks", level).apply()
        } else {
            if (level > granted) {
                var f = 0
                for (l in (granted + 1)..level) f += LevelRewards.freezeFor(l)
                if (f > 0) UserProfile.addBonusFreezes(app, f)
                p.edit().putInt("gam_perks", level).apply()
            }
            if (level > celebrated) LevelUpBus.pending.value = LevelRewards.build(level, celebrated, profile.name, profile.goal, stats)
        }
        p.edit().putString("gam_focus", focus).apply()
        return XpState(total, level, total - base, 100 * level, LevelRewards.personalTitle(level, focus), badges, newOnes, best)
    }
}
