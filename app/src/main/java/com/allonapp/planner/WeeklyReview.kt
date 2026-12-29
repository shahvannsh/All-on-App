package com.allonapp.planner

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WeekReview(
    val workoutDays: Int,
    val plannedDays: Int,
    val sets: Int,
    val habitRate: Int,
    val habitCount: Int,
    val weightChange: Double?,
    val avgWaterMl: Int?,
    val avgProteinG: Int?,
    val waterTargetMl: Int,
    val proteinTarget: Int,
    val tips: List<String>,
    val canReduce: Boolean,
    val openTasks: Int = 0,
    val overdueTasks: Int = 0,
    val projectLines: List<String> = emptyList(),
    val avgSleepMin: Int? = null,
    val studyMin: Int = 0,
    val cardsDue: Int = 0,
    val tasksDone: Int = 0
)

suspend fun buildWeekReview(context: Context): WeekReview {
    val app = context.applicationContext
    val db = AppDatabase.get(app)
    val pf = UserProfile.load(app)
    val plan = planFromJson(UserProfile.getPlanJson(app))
    val t = computeTargets(pf)
    val now = System.currentTimeMillis()
    val today = todayEpochDay()
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    val week = db.workoutDao().getAll().first().filter { it.createdAt >= now - 7L * 86_400_000L }
    val workoutDays = week.map { fmt.format(Date(it.createdAt)) }.distinct().size
    val planned = plan.size

    val habits = db.habitDao().habits().first()
    val ids = habits.map { it.id }.toSet()
    val logs = db.habitDao().logs().first().count { it.habitId in ids && it.day in (today - 6)..today }
    val habitRate = if (habits.isEmpty()) 0 else (logs * 100) / (habits.size * 7)

    val weights = WeightLog.all(app).filter { it.first >= today - 6 }
    val weightChange = if (weights.size >= 2) weights.last().second - weights.first().second else null

    val waterDays = (0..6).map { IntakeLog.water(app, today - it) }.filter { it > 0 }
    val proteinDays = (0..6).map { IntakeLog.protein(app, today - it) }.filter { it > 0 }
    val avgWater = if (waterDays.isEmpty()) null else waterDays.average().toInt()
    val avgProtein = if (proteinDays.isEmpty()) null else proteinDays.average().toInt()
    val waterTarget = (t.waterL * 1000).toInt()

    val tips = mutableListOf<String>()
    var canReduce = false
    if (planned > 0) {
        when {
            workoutDays >= planned -> tips += "Full house: all $planned sessions done. Keep the weights creeping up."
            workoutDays == 0 -> tips += "No sessions logged this week. Start with one short session and rebuild the habit."
            workoutDays * 10 < planned * 6 -> {
                tips += "You did $workoutDays of $planned sessions. A lighter plan you can keep beats a perfect one you skip."
                canReduce = planned > 2
            }
            else -> tips += "Solid: $workoutDays of $planned sessions."
        }
    }
    if (habits.isNotEmpty()) {
        tips += when {
            habitRate >= 80 -> "Habits are on point at $habitRate%."
            habitRate < 50 -> "Habit rate was $habitRate%. Try keeping only your 3 most important habits for a week."
            else -> "Habit rate $habitRate%. One more tick a day would put you above 80%."
        }
    }
    if (avgWater != null && avgWater * 10 < waterTarget * 7) tips += "Water averaged %.1f L against a %.1f L target. Add a glass with each meal.".format(avgWater / 1000f, t.waterL)
    if (avgProtein != null && avgProtein * 10 < t.proteinG * 7) tips += "Protein averaged $avgProtein g against a ${t.proteinG} g target. Add a protein source to breakfast."
    if (weightChange != null) {
        when {
            pf.goal == "fat_loss" && weightChange > 0.2 -> tips += "Weight is up %.1f kg while cutting. Check portions and daily steps.".format(weightChange)
            pf.goal == "fat_loss" && weightChange < -1.0 -> tips += "Down %.1f kg is fast. Keep protein high and don't cut calories further.".format(-weightChange)
            pf.goal == "muscle" && weightChange < -0.2 -> tips += "Weight is down %.1f kg while building. Eat a little more.".format(-weightChange)
        }
    }
    val studyMin = StudyLog.weekMinutes(StudyLog.all(app))
    val exam = Exams.next(app)
    if (exam != null && exam.daysLeft() <= 14) {
        val left = exam.topics.size - exam.doneCount
        tips += if (exam.topics.isEmpty()) "${exam.subject} exam is in ${exam.daysLeft()} days. Add its topics on the Exams screen to get a daily target."
        else if (left == 0) "All ${exam.subject} topics are covered. Spend the remaining days on past papers and flashcards."
        else "${exam.subject}: $left topics left with ${exam.daysLeft()} days to go. Aim for ${exam.topicsPerDay()} a day."
        if (studyMin < 180) tips += "You studied only $studyMin minutes in focus sessions this week. Two 25-minute sessions a day would put you on track."
    } else if (studyMin > 0) {
        tips += "You logged ${studyMin / 60}h ${studyMin % 60}m of focused study this week."
    }
    val due = Flash.due(app).size
    if (due > 20) tips += "$due flashcards are overdue. Ten a day clears the pile in two days."
    val openTodos = db.todoDao().getAll().first()
        .filter { !it.done && it.parentId == 0 && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) }
    val tasksDone = db.todoDao().getAll().first().count {
        it.done && it.parentId == 0 && !it.title.startsWith(PlanApplier.WORKOUT_PREFIX) && it.doneAt >= now - 7L * 86_400_000L
    }
    val overdue = openTodos.count { (it.reminderAt ?: Long.MAX_VALUE) < now }
    val projectLines = openTodos.filter { it.project.isNotBlank() }.groupBy { it.project }
        .map { (p, l) -> "#$p: ${l.size}" }.sorted().take(6)
    val avgSleep = if (HealthSteps.SLEEP in HealthSteps.grantedSet(app)) HealthSteps.sleepWeekAvgMinutes(app) else null
    if (overdue > 0) tips += "$overdue task${if (overdue == 1) " is" else "s are"} overdue. Finish or reschedule them first thing tomorrow."
    if (avgSleep != null) {
        val goal = Sleep.goalMin(app)
        if (avgSleep + 30 < goal) tips += "You averaged %dh %02dm of sleep against a %dh %02dm goal. Try bedtime 30 minutes earlier.".format(avgSleep / 60, avgSleep % 60, goal / 60, goal % 60)
    }
    if (tips.isEmpty()) tips += "Log a few workouts, habits and meals this week and your review will fill in."
    return WeekReview(workoutDays, planned, week.sumOf { it.sets }, habitRate, habits.size, weightChange, avgWater, avgProtein, waterTarget, t.proteinG, tips, canReduce,
        openTasks = openTodos.size, overdueTasks = overdue, projectLines = projectLines, avgSleepMin = avgSleep, studyMin = studyMin, cardsDue = due, tasksDone = tasksDone)
}

/** Drops the last training day of the week, rebuilds the plan and reschedules reminders. Returns the new day count. */
suspend fun lowerPlanByOneDay(context: Context): Int {
    val app = context.applicationContext
    val pf = UserProfile.load(app)
    if (pf.days.size <= 2) return pf.days.size
    val dropped = pf.days.maxByOrNull { (it + 5) % 7 } ?: return pf.days.size
    val next = pf.copy(days = pf.days - dropped)
    val plan = generatePlan(next)
    UserProfile.save(app, next)
    UserProfile.setPlanJson(app, planToJson(plan))
    PlanApplier.apply(app, next, plan)
    return next.days.size
}

@Composable
fun WeeklyReviewScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var review by remember { mutableStateOf<WeekReview?>(null) }
    var status by remember { mutableStateOf("") }
    LaunchedEffect(status) { review = buildWeekReview(context) }

    val r = review
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(L.t("Last 7 days"), style = MaterialTheme.typography.headlineSmall)
        if (r == null) { Text(L.t("Loading...")); return@Column }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                DailyProgressRing(done = r.workoutDays.coerceAtMost(r.plannedDays.coerceAtLeast(1)), total = r.plannedDays.coerceAtLeast(1), ringSize = 88.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(L.t("Workouts"), fontWeight = FontWeight.SemiBold)
                    Text("${r.workoutDays} of ${r.plannedDays} sessions \u00b7 ${r.sets} sets", style = MaterialTheme.typography.bodySmall)
                    if (r.habitCount > 0) Text("Habits: ${r.habitRate}% of check-ins", style = MaterialTheme.typography.bodySmall)
                    if (r.weightChange != null) Text("Weight: %+.1f kg".format(r.weightChange), style = MaterialTheme.typography.bodySmall)
                    if (r.avgWaterMl != null) Text("Water avg: %.1f L/day".format(r.avgWaterMl / 1000f), style = MaterialTheme.typography.bodySmall)
                    if (r.avgProteinG != null) Text("Protein avg: ${r.avgProteinG} g/day", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(L.t("At a glance"), fontWeight = FontWeight.SemiBold)
                Text("Tasks completed: ${r.tasksDone}", style = MaterialTheme.typography.bodySmall)
                Text("Open tasks: ${r.openTasks}" + if (r.overdueTasks > 0) " (${r.overdueTasks} overdue)" else "", style = MaterialTheme.typography.bodySmall)
                if (r.projectLines.isNotEmpty()) Text(r.projectLines.joinToString("   "), style = MaterialTheme.typography.bodySmall)
                if (r.avgSleepMin != null) Text("Sleep avg: %dh %02dm per night".format(r.avgSleepMin / 60, r.avgSleepMin % 60), style = MaterialTheme.typography.bodySmall)
                if (r.studyMin > 0) Text("Focused study: ${r.studyMin / 60}h ${r.studyMin % 60}m", style = MaterialTheme.typography.bodySmall)
                if (r.cardsDue > 0) Text("Flashcards due: ${r.cardsDue}", style = MaterialTheme.typography.bodySmall)
            }
        }

        Text(L.t("Next week"), style = MaterialTheme.typography.titleMedium)
        r.tips.forEach { tip ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(tip, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (r.canReduce) {
            Button(onClick = { scope.launch { val n = lowerPlanByOneDay(context); status = "Plan lowered to $n days" } }, modifier = Modifier.fillMaxWidth()) {
                Text(L.t("Lower my plan by one day"))
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    }
}
